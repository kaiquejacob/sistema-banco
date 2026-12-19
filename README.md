<div align="center">

<img src="https://readme-typing-svg.demolab.com?font=JetBrains+Mono&weight=600&size=17&duration=2500&pause=700&color=FFFFFF&center=true&vCenter=true&width=1000&lines=%5BSYSTEM%5D+BANKING+API+ONLINE;%5BSYSTEM%5D+LOADING+SECURITY+MODULE...;%5BSYSTEM%5D+SPRING+SECURITY+CONNECTED;%5BSYSTEM%5D+POSTGRESQL+%26+PROMETHEUS+CONNECTED;%5BSYSTEM%5D+READY+FOR+TRANSACTIONS..." alt="Typing Animation">

<h1>SISTEMA DE BANCO</h1>

[![CI](https://github.com/kaiquejacob/sistema-banco/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/kaiquejacob/sistema-banco/actions/workflows/ci.yml)
[![Monitoramento da API](https://github.com/kaiquejacob/sistema-banco/actions/workflows/monitoramento-api.yml/badge.svg?branch=main)](https://github.com/kaiquejacob/sistema-banco/actions/workflows/monitoramento-api.yml)

<p>
  <strong>KAIQUE JACOB</strong> · Java 25 · Spring Boot 4 · Spring Security · PostgreSQL · Docker
</p>

<p>API REST bancária em Java com deploy no Render e PostgreSQL no Supabase.</p>

[**Testar a API no Swagger**](https://sistema-banco-api.onrender.com/) · [Verificar o health](https://sistema-banco-api.onrender.com/actuator/health)

</div>

---

<div align="center">

![Java](https://img.shields.io/badge/Java%2025-0B0F14?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot%204-0B0F14?style=for-the-badge)
![Spring Security](https://img.shields.io/badge/Spring%20Security-0B0F14?style=for-the-badge)
![Spring Data JPA](https://img.shields.io/badge/Spring%20Data%20JPA-0B0F14?style=for-the-badge)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-0B0F14?style=for-the-badge)
![Docker](https://img.shields.io/badge/Docker-0B0F14?style=for-the-badge)
![Flyway](https://img.shields.io/badge/Flyway-0B0F14?style=for-the-badge&logo=flyway&logoColor=white)
![GitHub Actions](https://img.shields.io/badge/GitHub%20Actions-0B0F14?style=for-the-badge&logo=githubactions&logoColor=white)
![Render](https://img.shields.io/badge/Render-0B0F14?style=for-the-badge&logo=render&logoColor=white)
![Supabase](https://img.shields.io/badge/Supabase-0B0F14?style=for-the-badge&logo=supabase&logoColor=white)
![Swagger](https://img.shields.io/badge/Swagger-0B0F14?style=for-the-badge&logo=swagger&logoColor=white)
![Prometheus](https://img.shields.io/badge/Prometheus-0B0F14?style=for-the-badge)
![Grafana](https://img.shields.io/badge/Grafana-0B0F14?style=for-the-badge)

</div>

## `SOBRE`

API REST de sistema bancário desenvolvida em **Java 25** com **Spring Boot 4**, **Spring Security**, **Spring Data JPA** e **PostgreSQL**.

O sistema oferece cadastro de contas corrente, poupança e investimento, consulta de saldo e extrato, saques e transferências. A interface web atende clientes e administradores. A demo pública e o perfil local `dev` permitem depósitos simulados.

**Primeiro acesso à demo:** a API roda no plano gratuito do Render. Após 15 minutos sem tráfego, a instância entra em repouso. A primeira chamada pode exibir a tela de carregamento do Render por cerca de 1 minuto enquanto o serviço inicia. Aguarde o Swagger abrir. [Documentação do Render](https://render.com/docs/free#spinning-down-on-idle)

---

## `FLUXO DA APLICAÇÃO`

```text
                 ┌──────────────────────────────────────────┐
                 │           CLIENTE / ADMINISTRADOR         │
                 │        Interface Web + HTTP Basic         │
                 └────────────────────┬─────────────────────┘
                                      │
                                      ▼
                 ┌──────────────────────────────────────────┐
                 │              PRESENTATION                │
                 │  Controllers · DTOs · Validation · Errors │
                 └────────────────────┬─────────────────────┘
                                      │
                                      ▼
                 ┌──────────────────────────────────────────┐
                 │              APPLICATION                 │
                 │      ContaService · RegistroDeConta      │
                 └────────────────────┬─────────────────────┘
                                      │
                                      ▼
                 ┌──────────────────────────────────────────┐
                 │                 DOMAIN                   │
                 │  ContaBancaria · Transacao · Regras      │
                 └────────────────────┬─────────────────────┘
                                      │
                                      ▼
                 ┌──────────────────────────────────────────┐
                 │             INFRASTRUCTURE               │
                 │  JPA/PostgreSQL · ViaCEP · Security · Docs    │
                 └──────────────────────────────────────────┘
```

---

## `CONCEITOS APLICADOS`

- Domínio bancário separado dos adaptadores HTTP, JPA e ViaCEP.
- Criação de contas com Factory e persistência por portas de repositório.
- Transferências transacionais e controle de concorrência com lock otimista (`@Version`).
- Validação de entrada com Bean Validation e erros no formato `ProblemDetail`.

---

## `ENDPOINTS DA API`

[Abrir o Swagger público](https://sistema-banco-api.onrender.com/)

[Testar a API publicada com o cliente Java no IntelliJ IDEA](https://github.com/kaiquejacob/Evolucao-em-Java/tree/main/02-java-avan%C3%A7ado/cliente-http-sistema-banco)

| Operação | Método / Endpoint | Acesso | Descrição |
|---|---|---|---|
| 🏦 **Criar conta** | `POST /contas` | Público | Cadastra conta, endereço e credencial de acesso |
| 👤 **Minha conta** | `GET /contas/me` | `CLIENTE` | Retorna os dados da conta autenticada |
| ✏️ **Atualizar cadastro** | `PATCH /contas/me` | `CLIENTE` | Atualiza titular, e-mail ou CEP |
| 🔑 **Alterar senha** | `PATCH /contas/me/senha` | `CLIENTE` | Recebe `senhaAtual` e `novaSenha` |
| 🔒 **Encerrar conta** | `DELETE /contas/me` | `CLIENTE` | Recebe `senhaAtual` e exige saldo zero |
| 📝 **Meu extrato** | `GET /contas/me/extrato` | `CLIENTE` | Retorna o histórico de transações, com limite opcional |
| 💰 **Depositar** | `POST /contas/me/depositos` | `CLIENTE` | Credita saldo fictício na própria conta na demo pública e no perfil local `dev` |
| 🏧 **Sacar** | `POST /contas/me/saques` | `CLIENTE` | Realiza saque após confirmar a senha atual |
| 🔁 **Transferir** | `POST /transferencias` | `CLIENTE` | Transfere da conta autenticada após confirmar a senha atual |
| 📊 **Listar contas** | `GET /contas` | `ADMIN` | Lista contas paginadas e ordenadas por saldo |
| 🔍 **Buscar conta** | `GET /contas/admin/{cpf}` | `ADMIN` | Consulta uma conta pelo CPF |
| 🧾 **Extrato por CPF** | `GET /contas/admin/{cpf}/extrato` | `ADMIN` | Consulta o extrato de qualquer conta |
| ❌ **Remover conta** | `DELETE /contas/admin/{cpf}` | `ADMIN` | Remove uma conta sem histórico |
| ❤️ **Health check** | `GET /actuator/health` | Público | Retorna apenas o estado da aplicação |
| 📈 **Métricas** | `GET /actuator/prometheus` | `ADMIN`, `COLETA_METRICAS` | Expõe métricas no formato Prometheus |

Para testar no Swagger, execute `GET /actuator/health`. Depois, crie uma conta em `POST /contas` com dados fictícios, um CEP válido e `saldoInicial: 0`. A resposta é `201` com `Location: /contas/me`. Use **Authorize** com o CPF e a senha cadastrados e consulte `GET /contas/me` ou `GET /contas/me/extrato`.

Após alterar a senha, atualize as credenciais em **Authorize**. O encerramento preserva o histórico, reserva o CPF e impede login e movimentações, inclusive transferências recebidas.

Os extratos aceitam paginação por `pagina` e `tamanho`. No extrato do cliente, `limite` é uma alternativa à paginação. O limite diário de saque reinicia à meia-noite em `America/Sao_Paulo`.

---

## `INTERFACE WEB`

A aplicação inclui uma interface web servida pelo próprio Spring Boot em `src/main/resources/static`.

<div align="center">

<img src="docs/images/interface-inicio.png" alt="Página inicial do Sistema Banco, com as opções de acesso à esquerda e um notebook com a Visão Geral à direita" width="900">

</div>

A página inicial é pública. **Entrar** abre o formulário de acesso para clientes e administradores. **Criar conta** abre o cadastro. O notebook mostra uma captura estática de uma conta fictícia.

<div align="center">

<img src="docs/images/interface-login.png" alt="Tela de login com painel grafite e campos de usuário e senha vazios" width="720">

<img src="docs/images/interface-dashboard.png" alt="Visão Geral clara com saldo, movimentações e ações rápidas de uma conta fictícia" width="900">

</div>

---

## `SEGURANÇA`

A API utiliza **HTTP Basic** sem sessão e armazena senhas com BCrypt. Clientes acessam a própria conta pelas rotas `/me`. A gestão de contas exige o papel `ADMIN`. Use HTTPS no ambiente publicado.

### Limites de tentativas

| Fluxo | Cota | Janela |
| --- | --- | --- |
| HTTP Basic (cliente e administrador) | 20 falhas por origem e 5 por identificador normalizado, em cotas independentes | 5 minutos |
| Cadastro por `POST /contas` | 5 requisições por origem, inclusive com corpo inválido | 1 minuto |
| Confirmação de movimentação | 5 confirmações incorretas por cliente, somadas entre saque e transferência | 5 minutos |

Ao atingir uma cota, a API retorna `429 Too Many Requests` com `Retry-After` em segundos. As contagens ficam em memória por instância.

O modo de cotas por IP do Render está desativado. A origem é o endereço da conexão. Visitantes que chegam pelo mesmo proxy podem compartilhar a cota por origem. Consulte a [configuração do ingresso no Render](docs/deploy.md#origem-das-cotas-no-render).

---

## `COMO EXECUTAR`

### 1. Pré-requisitos

- **Java 25**
- **Maven 3.9+**
- **Docker** e **Docker Compose**, com contêineres Linux
- **Node.js 24 LTS** para os testes JavaScript

### 2. Configurar os segredos locais

Defina `POSTGRES_PASSWORD`, `GRAFANA_PASSWORD` e `PROMETHEUS_PASSWORD_FILE` no terminal conforme a [configuração local](docs/observabilidade.md#configuração-local). Para criar um administrador, defina também `ADMIN_PASSWORD`.

### 3. Subir o PostgreSQL

```bash
docker compose up -d --wait postgres
```

### 4. Executar a aplicação

```bash
mvn spring-boot:run
```

O Flyway aplica as migrações ao iniciar. Abra a [interface local](http://localhost:8080/).

### 5. Executar com Swagger e saldo simulado

```bash
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Abra o [Swagger UI local](http://localhost:8080/swagger-ui.html). O perfil `dev` habilita saldo inicial positivo e depósitos simulados.

---

## `BUILD DA API PARA DEPLOY`

O perfil Maven `api` gera o JAR de deploy com as migrações Flyway. A imagem Docker ativa `deploy` por padrão, com depósitos simulados desabilitados. Use `deploy,demo` para habilitar o Swagger e os depósitos simulados.

Na demo pública, cadastre a conta com `saldoInicial` igual a zero. No Swagger, clique em **Authorize**, informe o CPF e a senha da conta e execute `POST /contas/me/depositos` com um valor positivo. O depósito é fictício e aparece em `GET /contas/me/extrato`.

```bash
mvn -B -Papi -DskipTests package
```

O GitHub Actions roda os testes Java, PostgreSQL e JavaScript e verifica o JAR de deploy. O Render está configurado para publicar a partir da `main` com **After CI Checks Pass**. A demonstração usa planos gratuitos, e a primeira chamada pode demorar após um período sem uso. Consulte o [guia de deploy](docs/deploy.md).

## `POSTGRESQL NO SUPABASE FREE`

O PostgreSQL da demonstração usa Supabase e Flyway. Consulte a [configuração do Supabase e do TLS](docs/deploy.md#postgresql-no-supabase) para preparar o esquema, configurar a conexão JDBC e instalar a CA no Render.

## `TESTES AUTOMATIZADOS`

O projeto inclui testes unitários, testes de repositório, testes de segurança, testes de concorrência e testes de integração ponta a ponta.

```powershell
mvn -B test
mvn -B "-Duser.timezone=UTC" "-Dtest=PostgresqlIntegracaoIT" test
node --test "src/test/js/*.test.mjs"
```

A suíte PostgreSQL usa Testcontainers e requer Docker. A suíte JavaScript usa Node.js 24. O [workflow de CI](.github/workflows/ci.yml) roda as três suítes em pull requests para a `main` e em pushes nessa branch.

---

## `ESTRUTURA DO PROJETO`

```text
src/main/java/br/com/sistemabanco/
├── application/       # Casos de uso
├── domain/            # Contas, transações e regras de negócio
├── infrastructure/    # Persistência, segurança, ViaCEP e OpenAPI
└── presentation/      # Controllers e DTOs
```

As migrações e a interface ficam em `src/main/resources`. Os testes Java e JavaScript ficam em `src/test`.

---

## `OBSERVABILIDADE`

O Actuator fornece o health público. No ambiente local, o Prometheus coleta métricas com o papel `COLETA_METRICAS`, e o Grafana consulta o Prometheus. Veja o [guia de observabilidade](docs/observabilidade.md) para configurar a coleta e verificar o deploy.

O [monitoramento diário e manual da API](workflows/README.md) verifica o health e as rotas autenticadas com uma conta fictícia de saldo zero.

---

## `TECNOLOGIAS`

<pre align="center">
[SYSTEM STATUS]

Language  : JAVA 25
Framework : SPRING BOOT 4
Security  : SPRING SECURITY + HTTP BASIC + BCRYPT
Database  : POSTGRESQL + FLYWAY + SPRING DATA JPA
Frontend  : HTML + CSS + JAVASCRIPT
Docs      : SPRINGDOC OPENAPI + SWAGGER UI
Metrics   : ACTUATOR + MICROMETER + PROMETHEUS
Dashboard : GRAFANA
Runtime   : DOCKER + DOCKER COMPOSE
Testing   : JUNIT 5 + MOCKITO + H2
Build     : MAVEN

STATUS    : READY_TO_BUILD

&gt; keep_learning();
&gt; keep_building();
</pre>

---

<div align="center">

### `SYSTEM // END`

**Java • Spring Boot • Spring Security • PostgreSQL • Docker • Prometheus • Grafana**

</div>
