# Roteiro de apresentação

Guia para a demonstração do back-end e para a arguição individual. A explicação completa das escolhas está em [decisoes.md](decisoes.md).

## Antes de começar

1. Abra dois terminais e suba os serviços (veja o [README](README.md)):
   - `cd api/eleicoes-app` e `./mvnw spring-boot:run` (porta 8080);
   - `cd api/votacao` e `./mvnw spring-boot:run` (porta 8081).
2. Importe no Postman ou no Insomnia o arquivo `api/postman/eleicao.postman_collection.json`.
3. Abra as duas páginas do Swagger: http://localhost:8080/swagger-ui.html e http://localhost:8081/swagger-ui.html.

A coleção cria dados novos a cada execução, então pode ser rodada várias vezes. Rode as pastas em ordem, uma por vez durante a fala, ou todas pelo Runner. Cada requisição tem testes embutidos e o resultado aparece na aba *Test Results*.

## Demonstração, na ordem pedida no enunciado

| O que mostrar | Onde na coleção | O que dizer |
|---|---|---|
| Execução com ferramenta de teste de serviços | toda a coleção | Postman com variáveis e testes automáticos |
| Funcionamento dos perfis | 1 e 3 | Chefe, eleitor e candidato fazem login; eleitor no endpoint do chefe recebe 403; sem token, 401 |
| Cadastro de eleitores e candidatos | 2.2 a 2.10 | Candidato é ligado a cargo e eleição; número é único por cargo (2.5 mostra o 409) |
| Cadastro, abertura e encerramento da eleição | 2.1, 5 e 9.2 | Nasce AGENDADA; só o chefe abre e encerra; transição inválida dá 409 |
| Realização da votação | 4 e 6 | Registrar e depois confirmar; antes da abertura a urna recusa (4) |
| Regras de negócio | 4, 6.4, 6.8, 6.9, 6.11, 8, 9.3 | Votar fechada, votar duas vezes, não-eleitor, confirmar candidato diferente, excluir candidato com voto, votar depois de encerrada |
| Acompanhamento da votação | 7 | Eleitor vê todos os cargos; candidato vê só o dele |
| Resultado final | 9.4 e 9.5 | Votos por candidato e o mais votado por cargo |
| Organização dos testes | seção abaixo | Unitários e de integração |
| Estrutura do projeto | seção abaixo | Módulos e camadas |
| Documentação da API | Swagger e pasta 10 | Gerada a partir do código |

## Estrutura do projeto

Dois processos, cada um com módulos por assunto (`auth`, `eleitor`, `candidato`, `eleicao`, `apuracao`, `integracao` no cadastro; `replica` e `voto` na urna). Em cada módulo: controller (HTTP), service (regras), repository (banco) e DTOs (JSON). A lista completa está no [README](README.md#modularização).

O que vale destacar:
- A regra de transição da eleição fica na própria entidade (`Eleicao.abrir()`, `encerrar()`), então não depende do controller.
- O `Candidato` e o `Eleitor` herdam de `Usuario` (herança JOINED), então o id do login é o id do candidato ou do eleitor.

## Como os testes estão organizados

No back-end, rodam com `./mvnw verify` em cada projeto (115 testes). No front-end, `npm run test:unit` (72 testes).

**Unitários** (sem Spring, rápidos, com dependências simuladas pelo Mockito):
- `EleicaoTest`: ciclo AGENDADA, ABERTA, ENCERRADA.
- `TokenServiceTest`: emissão, expiração e adulteração do token.
- `ApuracaoServiceTest`: visibilidade por perfil, vencedor e empate.
- `PublicadorEventosTest` e `RelogioMonotonicoTest`: fila de eventos.
- `VotoServiceTest` (urna): as regras do voto.

**De integração** (Spring completo, banco H2 e HTTP):
- `CadastroIntegrationTest` e `ApuracaoIntegrationTest` (cadastro).
- `VotacaoIntegracaoTest` (urna): fluxo de voto, API interna e a prova do sigilo.
- `PerfilComServidorRealTest`: sobe o servidor de verdade, para pegar o que o MockMvc não vê.

## Demonstração pelo aplicativo (opcional)

Com os dois serviços no ar, rode `ionic serve` e abra http://localhost:8100. O roteiro pela tela é o mesmo da coleção:
1. Entre como `chefe` / `chefe123`, crie a eleição (botão **+**) e cadastre eleitores e candidatos na aba **Cadastrar**.
2. Em **Gerenciar**, abra a votação.
3. Saia e entre como um eleitor. Em **Votar**, escolha o candidato: o app registra e pede a confirmação (**Corrigir** permite trocar de candidato). Depois de confirmar, o cargo fica travado.
4. Em **Resultados** a contagem se atualiza sozinha a cada 5 segundos enquanto a eleição está aberta.
5. Entre como candidato: só aparece o cargo dele.
6. Como chefe, encerre a votação: **Resultados** passa a mostrar o vencedor de cada cargo.

## Como a documentação foi gerada

Com springdoc-openapi. Ele lê os controllers, as anotações de validação e a segurança, e publica o contrato em `/v3/api-docs`. O Swagger UI é só a página que consome esse JSON. Não existe documento escrito à mão, então não fica desatualizado. As anotações `@Operation` e `@Schema` só melhoram o texto e os exemplos.

Para testar na UI: `POST /auth/login`, copie o token e clique em **Authorize** nas duas páginas.

## Perguntas prováveis

**Por que dois serviços?**
Para o voto continuar mesmo se o cadastro ou a apuração caírem. Separei só a urna. Mais serviços no caminho do voto recriariam o problema.

**Como a urna sabe se o usuário pode votar sem chamar o cadastro?**
O token é assinado (HS256) com um segredo que os dois conhecem, então a urna confere sozinha. Ela também tem uma cópia de eleição, eleitores e candidatos, mantida por eventos que o cadastro envia.

**Como o sigilo do voto é garantido?**
O voto confirmado só tem eleição e candidato. A participação só tem eleitor, eleição e cargo. Os dois usam id aleatório (UUID) e não têm data, para ninguém casar as linhas pela ordem de inserção. Há um teste que confere as colunas das tabelas.

**Como impede votar duas vezes?**
Pela checagem no código e, principalmente, por uma restrição única no banco em (eleitor, eleição, cargo). Testei 25 confirmações simultâneas do mesmo eleitor: só uma foi aceita.

**Por que registrar e confirmar são dois passos?**
O enunciado diz que o voto só é definitivo depois de confirmado. Enquanto não confirma, o eleitor pode trocar de candidato. A intenção guarda a escolha e é apagada na confirmação.

**O que é o evento e por que gravar no banco?**
Quando o chefe altera algo, o cadastro grava um evento na mesma transação (padrão outbox). Um publicador entrega à urna em ordem. Se a urna estiver fora do ar, o evento espera na fila e nada se perde.

**E se um evento chegar atrasado?**
A urna só aplica evento mais novo que a cópia. Um evento velho de "agendada" não reabre uma eleição já encerrada.

**Por que excluir candidato consulta a urna?**
Apagar um candidato que já recebeu voto perderia o resultado. Se a urna não responder, a exclusão é recusada.

**Qual a diferença entre teste unitário e de integração aqui?**
O unitário testa uma classe isolada com dependências simuladas, sem Spring. O de integração sobe a aplicação, o banco e a segurança, e chama por HTTP.

## Limitações para admitir se perguntarem

- O banco da urna é em memória. Se ela reiniciar, perde a cópia e os votos. Para a demonstração isso é aceitável; `POST /eleicoes/{id}/sincronizacao` refaz a cópia, mas não recupera votos. Um banco em arquivo resolve sem mudar código.
- O horário de abertura e encerramento é informativo. Quem abre e fecha a votação é o chefe, como diz o enunciado.
- Segredos e a senha do chefe estão no `application.properties`, por ser ambiente de desenvolvimento.
- O chefe não pode editar o próprio perfil pelo app (a API não tem esse endpoint), e uma eleição não pode ser excluída (o enunciado não pede).
- As mensagens de erro vêm da API e estão sem acento.
