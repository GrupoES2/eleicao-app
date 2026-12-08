# Sistema de Eleição Eletrônica

Este repositório contém o projeto do Sistema de Eleição Eletrônica.
O sistema permite o gerenciamento de eleições, cadastro de usuários e a realização de votações com apuração de resultados em tempo real.

## Tecnologias Utilizadas
**Front-End:**
- Ionic Framework
- Angular
- TypeScript
- CSS
- HTML

**Back-End:**
- Java 17
- Spring Boot 3.3 (Web, Data JPA, Security, Validation)
- H2 (banco relacional)
- springdoc-openapi (Swagger UI)
- JUnit 5, Mockito e MockMvc (testes)
- Maven (via Maven Wrapper)

> O front-end consome as duas APIs do back-end (endereços em `src/environments/`). A pasta `fake-api/` (json-server) era da fase de protótipo e não é mais usada.

## Pré-requisitos
- [Node.js](https://nodejs.org/) e [Ionic CLI](https://ionicframework.com/docs/cli) (`npm install -g @ionic/cli`) para o front-end
- **JDK 17** (um JRE não serve: falta o compilador). O Maven não precisa estar instalado, o projeto traz o `mvnw`.

## Como Executar o Projeto

### Passo 1: Rodar o Back-End (Spring Boot)
São dois processos. Abra dois terminais.

Cadastro, eleição, login e apuração (porta 8080):
```bash
cd api/eleicoes-app
./mvnw spring-boot:run
```

Urna, a votação (porta 8081):
```bash
cd api/votacao
./mvnw spring-boot:run
```

No Windows use `mvnw.cmd` no lugar de `./mvnw`.

- Swagger do cadastro: http://localhost:8080/swagger-ui.html
- Swagger da urna: http://localhost:8081/swagger-ui.html
- Chefe da seção criado na primeira inicialização: login `chefe`, senha `chefe123` (somente desenvolvimento).
- O banco do cadastro fica em `api/eleicoes-app/data/` e sobrevive a reinícios. O banco da urna é em memória.

### Passo 2: Testar os serviços
1. `POST /auth/login` no cadastro devolve um `token`. Use-o em `Authorization: Bearer <token>` nos dois serviços (no Swagger, botão **Authorize**).
2. O chefe cadastra uma eleição, candidatos e eleitores no cadastro e abre a eleição (`POST /eleicoes/{id}/abertura`).
3. O eleitor consulta a cédula, registra e confirma o voto na urna (`/eleicoes/{id}/candidatos`, `/votos`, `/votos/confirmacao`).
4. Eleitor e candidato acompanham em `GET /eleicoes/{id}/apuracao`. Depois que o chefe encerra, `GET /eleicoes/{id}/resultado` traz o resultado final.

Se a urna for reiniciada, o chefe reenvia o cadastro com `POST /eleicoes/{id}/sincronizacao`.

Para a demonstração há uma coleção pronta em `api/postman/eleicao.postman_collection.json` (Postman ou Insomnia). Ela percorre todo o fluxo, com testes em cada requisição. O roteiro completo está em [apresentacao.md](apresentacao.md).

### Passo 3: Rodar os testes
```bash
cd api/eleicoes-app && ./mvnw verify
cd api/votacao && ./mvnw verify
npm run test:unit
```

### Passo 4: Rodar o Front-End (Ionic)
Com os dois serviços do Passo 1 no ar:
1. Na raiz do projeto, instale as dependências:
   ```bash
   npm install
   ```
2. Inicie o app (porta 8100, a que o back-end libera no CORS):
   ```bash
   ionic serve
   ```
3. Abra http://localhost:8100 e entre como `chefe` / `chefe123`. Pelo app o chefe cadastra a eleição, os eleitores e os candidatos, e abre a votação. Eleitores e candidatos entram com os logins que o chefe cadastrou.

## Arquitetura do Sistema
O sistema tem três partes:
- **Front-End (Ionic/Angular):** interface mobile. Fala com o back-end por HTTP/JSON.
- **Cadastro e apuração (`api/eleicoes-app`, porta 8080):** autenticação, eleição, eleitores, candidatos, apuração e resultado.
- **Urna (`api/votacao`, porta 8081):** cédula e votos, com banco próprio.

A votação ficou em processo separado para que o dia da eleição continue mesmo se o cadastro ou a apuração caírem. Para isso:
- o token HS256 emitido no login é conferido pela urna sozinha, com o mesmo segredo, sem chamar o cadastro;
- a urna guarda uma cópia (eleição, eleitores aptos, candidatos) e decide o voto com ela;
- o cadastro publica as mudanças como eventos (padrão outbox) para a API interna da urna (`/interno/**`, protegida por `X-Chave-Interna`);
- o sigilo vem da modelagem: o voto confirmado não tem eleitor, e a participação não tem candidato.

O motivo de cada escolha, as alternativas descartadas e as limitações conhecidas estão em [decisoes.md](decisoes.md).

## Modularização
**No Front-End:** O projeto está dividido em:
- `pages`: Contém as telas do aplicativo (login, votação, tabs-chefe, etc).
- `services`: Responsável pela comunicação com a API: `auth.service` (login e sessão), `eleicao`, `eleitor`, `candidato`, `resultado` (cadastro, porta 8080) e `voto` (urna, porta 8081).
- `models`: Contém as interfaces TypeScript que definem o formato dos dados, iguais ao JSON das APIs (usuario, eleicao, candidato, eleitor, voto, apuracao).
- `core`: Interceptor que envia o token nas chamadas às duas APIs, guarda de rota por perfil e a tradução dos erros da API em mensagens.
- `app.routes.ts`: Faz a navegação entre as telas e define quais telas cada perfil acessa.

**No Back-End (Spring Boot):** cada processo é dividido em módulos por assunto. Dentro de cada módulo há controller (HTTP e documentação), service (regras de negócio), repository (persistência) e DTOs (contrato JSON). As entidades de domínio guardam as próprias regras de transição.

`api/eleicoes-app` (`com.eleicao.app`):
- `auth`: login, emissão e validação do token, filtro Bearer, carga do usuário para HTTP Basic.
- `usuario`: usuário base (credenciais e perfil), com repositório.
- `eleitor`: cadastro de eleitores.
- `candidato`: cadastro de candidatos, cargos e a regra de exclusão que consulta a urna.
- `eleicao`: ciclo de vida AGENDADA, ABERTA e ENCERRADA.
- `apuracao`: acompanhamento e resultado, com visibilidade por perfil.
- `integracao`: fila de eventos (outbox), publicador, cliente HTTP da urna e sincronização.
- `config`: segurança, CORS, OpenAPI e criação do chefe inicial.
- `erro`: exceção de negócio e tratamento global de erros.

`api/votacao` (`com.eleicao.votacao`):
- `auth`: validação do token e da chave interna.
- `replica`: cópias de eleição, eleitor e candidato, aplicação de eventos e API interna.
- `voto`: intenção, voto, participação, regras de votação e endpoints do eleitor.
- `config`, `erro`: segurança, OpenAPI e tratamento de erros.

**Testes:** unitários (sem Spring, com dependências simuladas) e de integração (Spring, H2 e HTTP, incluindo um teste com o servidor real) em `src/test` de cada processo. No front-end, testes com Vitest (`npm run test:unit`) cobrem os serviços, o interceptor, a guarda de rota e a lógica das telas. A divisão está descrita em [decisoes.md](decisoes.md).

## Modelagem do Banco de Dados
Todos os bancos são H2. A modelagem do cadastro e a da urna são independentes: a urna não tem chave estrangeira para o cadastro.

**Cadastro (`api/eleicoes-app`):**
- `usuario` (id, nome, login único, senha_hash, perfil): tabela base. Herança JOINED, então `eleitor` e `candidato` usam o mesmo id do usuário.
- `eleitor` (id → usuario, titulo_eleitor único).
- `candidato` (id → usuario, numero, partido, cargo, eleicao_id → eleicao). Único por (eleicao_id, cargo, numero).
- `eleicao` (id, data, turno, horario_abertura, horario_encerramento, status).
- `evento_urna` (id, tipo, entidade_id, payload, ocorrido_em, publicado): fila de fatos a entregar à urna. É gravada na mesma transação do cadastro.

**Urna (`api/votacao`):**
- `eleicao_local` (id, status, atualizado_em), `eleitor_apto` (id, removido, atualizado_em) e `candidato_local` (id, nome, numero, partido, cargo, eleicao_id, removido, atualizado_em): cópias com o mesmo id do cadastro.
- `intencao_voto` (id, eleitor_id, eleicao_id, candidato_id, cargo): voto ainda não confirmado. Único por (eleitor_id, eleicao_id, cargo). É apagada ao confirmar.
- `voto` (id UUID, eleicao_id, candidato_id): voto confirmado. **Sem eleitor e sem data.**
- `participacao` (id UUID, eleitor_id, eleicao_id, cargo): registra que o eleitor já votou no cargo, **sem candidato**. Única por (eleitor_id, eleicao_id, cargo), o que impede o voto duplo.
