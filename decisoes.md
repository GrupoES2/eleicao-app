# Decisões de arquitetura

Registro do que foi decidido ao separar a votação do monólito, e o motivo de cada escolha.

## A urna é um processo próprio

O cadastro, a eleição e a apuração ficam no monólito (`api/eleicoes-app`, porta 8080). A votação fica em outro processo (`api/votacao`, porta 8081), com banco H2 próprio (`jdbc:h2:mem:votacao`).

Motivo: se o processo único cair, a votação cai junto. O dia da eleição precisa continuar mesmo quando o cadastro ou a apuração falham. Separar só a urna resolve esse risco. Cinco serviços que se chamam a cada voto recriariam o mesmo problema: a queda de um serviço no caminho do voto pararia a urna.

A urna não chama nenhum outro serviço na hora de votar. Ela confere o token localmente e grava com a cópia que já tem.

## O token vale sem o serviço de login

`POST /auth/login`, no monólito, confere a senha (BCrypt) e devolve um token HMAC (HS256) com o id do usuário (`sub`) e o perfil (`cargo`), válido por 2 horas. A urna valida a assinatura com o mesmo segredo. Os endpoints do chefe aceitam o token ou HTTP Basic.

O claim `cargo` carrega o perfil do usuário (`CHEFE`, `ELEITOR` ou `CANDIDATO`), não o cargo eletivo. O cargo em que um candidato concorre vem do cadastro, não do token.

O token é montado e conferido à mão com `javax.crypto` (cerca de 60 linhas), sem biblioteca de JWT. A conferência recusa assinatura inválida, token expirado e `alg` diferente de HS256, e compara a assinatura em tempo constante.

Motivo: autenticação só acontece no login. Quem já tem token segue votando se o monólito parar. Chamar um serviço de identidade a cada voto faria a queda do login derrubar a eleição. Uma biblioteca a menos também deixa a urna com menos superfície para manter.

## A urna guarda uma cópia, não o cadastro

A urna tem réplicas com o mesmo id do monólito, sem gerar id novo:

- eleição local, com status;
- eleitor apto;
- candidato, com nome, número, partido, cargo e eleição.

Um evento só atualiza a cópia quando `ocorridoEm` é posterior a `atualizadoEm`. Evento atrasado ou repetido é ignorado.

Remover eleitor ou candidato marca a cópia como removida em vez de apagar a linha. Assim um evento velho de atualização não ressuscita o registro.

Motivo: a urna precisa decidir sozinha se a eleição está aberta, se o eleitor pode votar e qual candidato existe. Consultar o monólito no voto acoplaria os dois processos de novo. O id é o do cadastro para os dois lados falarem do mesmo registro. Ignorar evento velho evita que uma atualização atrasada apague uma abertura mais nova.

O monólito gera `ocorridoEm` com um relógio monotônico (microssegundos, sempre crescente). Como a urna exige "estritamente posterior", dois eventos no mesmo instante fariam o segundo ser descartado.

## O voto confirmado não aponta para o eleitor

O fluxo tem dois passos. Registrar grava uma intenção (eleitor, eleição, candidato, cargo). Registrar de novo para o mesmo cargo troca o candidato. Confirmar, se a intenção bater com o candidato informado, grava:

- o voto, só com eleição e candidato;
- a participação, com eleitor, eleição e cargo, sem candidato;

e apaga a intenção. A participação é única por eleitor, eleição e cargo, por restrição do banco.

Voto e participação usam UUID aleatório como id, sem data e sem sequência.

Motivo: o sigilo do minimundo exige impedir voto duplo e, ao mesmo tempo, impedir descobrir depois em quem o eleitor votou. Juntar as duas informações na mesma linha tornaria o voto rastreável. Ids sequenciais ou datas permitiriam casar a linha do voto com a da participação pela ordem de inserção, então foram evitados. A intenção existe só até a confirmação, porque o voto ainda pode ser trocado antes de confirmar. A restrição única, e não só a checagem no código, é o que barra duas confirmações simultâneas do mesmo eleitor.

A resposta da confirmação diz o cargo votado e nunca o candidato. `GET /eleicoes/{id}/participacao` devolve só os cargos em que o eleitor já votou.

## O cadastro publica fatos; a exclusão pergunta

Salvar ou alterar candidato, eleitor ou eleição grava um evento na mesma transação do cadastro (padrão outbox): `CANDIDATO_ATUALIZADO`, `ELEITOR_ATUALIZADO`, `ELEICAO_ATUALIZADA`, e as remoções `CANDIDATO_REMOVIDO` e `ELEITOR_REMOVIDO`. Um publicador, a cada 2 segundos, envia até 20 eventos pendentes, em ordem, para `PUT` ou `DELETE /interno/...`, com timeout de 500 ms. Resposta 2xx ou 409 marca o evento como publicado. Qualquer outra falha interrompe o lote e o evento continua na fila, e nenhum evento passa na frente de um que falhou.

Logo depois de cada commit o publicador também tenta entregar, sem esperar o ciclo. Assim a abertura e o encerramento chegam à urna em milissegundos quando ela está no ar.

Excluir candidato chama `GET /interno/candidatos/{id}/possui-votos`. Se a urna não responder, a exclusão é recusada (503) e o candidato permanece. Se já houver voto confirmado, a exclusão também é recusada (409). Só então o monólito apaga e enfileira `CANDIDATO_REMOVIDO`. A consulta acontece fora da transação do banco, para não segurar conexão enquanto espera a rede.

A API interna usa o cabeçalho `X-Chave-Interna`, comparado em tempo constante. O token do eleitor não abre essa API.

Motivo: criar e alterar não podem depender da urna estar no ar; o chefe precisa cadastrar mesmo com a urna desligada, e o fato chega quando ela voltar. Excluir é diferente: apagar um candidato que já recebeu voto perderia o resultado. Por isso a exclusão espera uma resposta. O 409 entra como "publicado" para uma remoção recusada não travar a fila. A chave interna separa tráfego de máquina e tráfego de eleitor.

Limite conhecido: entre a consulta `possui-votos` e a remoção pode entrar um voto. Nesse caso a urna recusa a remoção (409) e o monólito já apagou o candidato. É uma janela de milissegundos e o voto não se perde, mas o cadastro e a cópia divergem até alguém corrigir.

## A cópia da urna é refeita por sincronização

O banco da urna é em memória. Se ela reiniciar, perde a cópia e também os votos confirmados.

`POST /eleicoes/{id}/sincronizacao` (chefe) reenfileira o estado atual da eleição, dos candidatos dela e de todos os eleitores. A urna aplica os eventos novos e volta a funcionar sem editar cada cadastro.

Motivo: o H2 em memória foi a escolha para o projeto de disciplina, e a sincronização evita refazer o cadastro à mão depois de um reinício. Ela não recupera votos. Para uso real, o banco da urna precisa ser persistente: `SPRING_DATASOURCE_URL=jdbc:h2:file:./data/votacao` já resolve sem mudar código, e um banco servidor seria o passo seguinte.

## O que cada processo responde

Na urna, o eleitor precisa do papel `ELEITOR`:

- `GET /eleicoes/{id}/candidatos` (cédula, com filtro opcional por cargo), só com a eleição aberta na réplica;
- `POST /eleicoes/{id}/votos` (registrar);
- `POST /eleicoes/{id}/votos/confirmacao`;
- `GET /eleicoes/{id}/participacao`.

No monólito:

- `/auth/login`;
- eleitores e candidatos (CRUD, só o chefe);
- eleição: cadastrar, alterar enquanto agendada, consultar, abrir, encerrar (abrir e encerrar só o chefe);
- `GET /eleicoes/{id}/apuracao` e `GET /eleicoes/{id}/resultado`.

Regras do cadastro que a urna não repete: candidato só entra em eleição AGENDADA; número é único por cargo e eleição; depois da abertura só nome, partido e credenciais do candidato mudam; candidato de eleição encerrada não é excluído.

A apuração soma a contagem que a urna devolve (`GET /interno/eleicoes/{id}/contagem`) aos dados do cadastro. Candidato só vê o cargo em que concorre, e só na própria eleição. O resultado final exige a eleição ENCERRADA no cadastro e também ENCERRADA na urna. Se o encerramento ainda não chegou à urna, a resposta é 409, porque a contagem ainda poderia mudar. Empate no primeiro lugar não tem vencedor (`empate: true`); sem nenhum voto também não.

Motivo: a cédula é dado da urna, porque é ela que está isolada no dia da votação. A apuração pode atrasar ou cair (503) sem impedir o voto, então ela permanece fora do caminho crítico. O evento de candidato leva o status da eleição naquele instante, em geral `AGENDADA`, e a urna recusa voto enquanto a cópia não estiver `ABERTA`.

## Os dois processos não compartilham código

`StatusEleicao` e `TipoCandidato` existem nos dois projetos. A urna não depende do jar do monólito.

Motivo: um jar compartilhado faria a urna recompilar e republicar junto com o cadastro. O contrato entre eles é o JSON da API interna e o token, não as classes Java.

## Segredo e chave ficam na configuração local

O segredo do token e a chave interna estão em `application.properties` dos dois processos, com o mesmo valor. O chefe inicial (`chefe` / `chefe123`) também vem de lá e só é criado se ainda não existir. Os testes do monólito usam o perfil `test`, desligam o publicador e apontam a urna para um endereço fechado, para a suíte não depender do outro processo.

Motivo: os dois lados precisam da mesma chave para o token ser verificável offline e para a réplica aceitar o evento. Valor fixo no arquivo serve para desenvolvimento. Em ambiente real, o segredo, a chave interna e a senha do chefe entram por configuração externa, fora do repositório.

## `/error` precisa ficar liberado na segurança

Quando o Spring Security nega uma requisição (403) ou o MVC recusa um método (405), o contêiner reenvia a resposta para a rota `/error`. Se essa rota estiver bloqueada, o reenvio chega como anônimo e o 403 vira 401. O MockMvc não reproduz esse reenvio, então a falha só aparece com o servidor de verdade.

Foi um bug real deste projeto: o teste ponta a ponta mostrou 401 onde os testes de integração mostravam 403. A rota `/error` ficou liberada nos dois processos, e `PerfilComServidorRealTest` sobe o Tomcat para travar a regressão.

## Os testes se dividem em unitários e de integração

Unitários, sem Spring, com repositórios e cliente HTTP simulados: o ciclo de vida da eleição, o token, o relógio monotônico, a fila de eventos (ordem, lote, parada na falha), a apuração (visibilidade por perfil, vencedor, empate) e as regras de votação da urna.

Integração, com Spring, banco H2 e HTTP: login e perfis, CRUD, ciclo da eleição, eventos gravados no cadastro, o fluxo completo de voto na urna, a API interna, o sigilo (as colunas das tabelas de voto e participação) e a documentação publicada. Nos testes de apuração e de exclusão do monólito a urna é simulada; nos demais ela aponta para um endereço fechado.

Além da suíte, o fluxo foi exercitado com os dois processos reais: cadastro, abertura, votos pela urna, apuração, queda do cadastro com a urna seguindo a receber votos, volta do cadastro, encerramento e resultado final.

## O front-end fala direto com as duas APIs

O app Ionic chama o cadastro (8080) e a urna (8081) pelo navegador. Não há camada intermediária. Os endereços ficam em `src/environments/`. O CORS dos dois processos libera `http://localhost:8100` (o `ionic serve`) e `:4200`.

Um interceptor (`core/auth.interceptor.ts`) acrescenta `Authorization: Bearer` às chamadas para essas duas origens, e só a elas, então o token não vaza para outros endereços. Se uma chamada autenticada recebe 401, a sessão acabou: o app a descarta e volta ao login. O 403 não faz isso, porque é falta de permissão, não token vencido.

A sessão (token, validade e usuário) fica no `localStorage`. Recarregar a página não desloga, e uma sessão vencida é descartada ao iniciar. Uma guarda de rota (`core/perfil.guard.ts`) manda para o login quem tenta abrir a área de outro perfil.

Motivo: o token vale nos dois serviços, então a mesma sessão serve para votar na urna e consultar o cadastro. A guarda de rota é só conforto: quem barra de verdade é a API, que confere o perfil em cada chamada. `localStorage` é aceitável no ambiente do trabalho; numa implantação real o token precisaria de cuidado (cookie `HttpOnly`, por exemplo).

A tela de votação segue os dois passos da API. **Votar** registra a intenção e abre uma confirmação com o candidato escolhido; **Corrigir** fecha o diálogo sem confirmar e deixa o eleitor escolher outro. A mensagem depois de confirmar diz só o cargo, nunca o candidato, e o estado "já votou" vem da urna (`/participacao`), não da memória da tela.

A tela de resultados usa os endpoints de apuração. Com a eleição aberta mostra a contagem parcial e se atualiza a cada 5 segundos enquanto a página está à vista. Encerrada, usa o resultado final, com vencedor e empate. Se a urna ainda não confirmou o encerramento (409), mostra a contagem parcial em vez de falhar. O candidato não tem endpoint para descobrir a própria eleição: o app pede a apuração de cada eleição e omite as que respondem 403.

O app não usa zone.js, então a tela só se redesenha sozinha depois de eventos do usuário. Respostas HTTP que chegam depois precisam de `detectChanges()`. A falta disso escondia a mensagem de erro do login e deixava o formulário com o usuário anterior ao voltar da saída. Os dois foram corrigidos e têm teste.

Saíram do app duas coisas que a API não oferece: excluir eleição e o chefe editar o próprio perfil. O `fake-api/` (json-server) do protótipo ficou no repositório, mas nada o usa.

## Swagger por processo

Cada processo publica a própria UI, gerada pelo springdoc a partir dos controllers, das anotações de validação e da segurança. No monólito: `http://localhost:8080/swagger-ui.html`. Na urna: `http://localhost:8081/swagger-ui.html`.

Como a ferramenta funciona:

- OpenAPI é o contrato: caminhos, métodos, corpos, códigos e autenticação, em JSON, publicado em `/v3/api-docs`.
- O Swagger UI é a página que consome esse JSON e monta o formulário para chamar a API.
- O código dos controllers é a fonte. `@Operation` e `@Tag` só melhoram o texto exibido. Não há um segundo documento escrito à mão para ficar desatualizado.

Para testar com a UI: faça `POST /auth/login` no monólito, copie o `token` e use **Authorize** (esquema `bearerAuth`) nas duas UIs. O monólito aceita também HTTP Basic (`basicAuth`) nos endpoints do chefe.

A API interna (`/interno/**`), protegida pela chave de máquina, fica de fora da página pública, por `@Hidden` e por `springdoc.paths-to-exclude`. Um teste confere que o JSON público não menciona `/interno`.
