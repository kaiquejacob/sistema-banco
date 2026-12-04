<div align="center">

<img src="https://readme-typing-svg.demolab.com?font=JetBrains+Mono&weight=600&size=17&duration=2500&pause=700&color=FFFFFF&center=true&vCenter=true&width=1000&lines=%5BSYSTEM%5D+BANKING+API+ONLINE;%5BSYSTEM%5D+LOADING+SECURITY+MODULE...;%5BSYSTEM%5D+SPRING+SECURITY+CONNECTED;%5BSYSTEM%5D+MYSQL+%26+PROMETHEUS+CONNECTED;%5BSYSTEM%5D+READY+FOR+TRANSACTIONS..." alt="Typing Animation">

<h1>SISTEMA DE BANCO</h1>

<p>
  <strong>KAIQUE JACOB</strong> · Java 25 · Spring Boot 4 · Spring Security · MySQL · Docker
</p>

</div>

---

<div align="center">

![Java](https://img.shields.io/badge/Java%2025-0B0F14?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot%204-0B0F14?style=for-the-badge)
![Spring Security](https://img.shields.io/badge/Spring%20Security-0B0F14?style=for-the-badge)
![Spring Data JPA](https://img.shields.io/badge/Spring%20Data%20JPA-0B0F14?style=for-the-badge)
![MySQL](https://img.shields.io/badge/MySQL-0B0F14?style=for-the-badge)
![Docker](https://img.shields.io/badge/Docker-0B0F14?style=for-the-badge)
![Prometheus](https://img.shields.io/badge/Prometheus-0B0F14?style=for-the-badge)
![Grafana](https://img.shields.io/badge/Grafana-0B0F14?style=for-the-badge)

</div>

## `SOBRE`

API REST de sistema bancário desenvolvida em **Java 25** com **Spring Boot 4**, **Spring Security**, **Spring Data JPA** e **MySQL**.

O sistema oferece:

- 🏦 **Cadastro de contas** corrente, poupança e investimento.
- 💰 **Saques** com limite diário e histórico de transações, além de depósitos simulados no perfil local.
- 🔁 **Transferências** entre contas com débito e crédito em uma única transação.
- 🧾 **Extrato** e consulta da própria conta por meio de rotas `/me`.
- 🔐 **Autenticação HTTP Basic** com usuários `CLIENTE` e `ADMIN`.
- 🛡️ **Controle de acesso por papel**, impedindo que um cliente opere a conta de outro usuário.
- 🖥️ **Interface web integrada** para login, cadastro, operações bancárias e área administrativa.
- 📈 **Observabilidade** com Actuator, Prometheus e Grafana.
- 📘 **Documentação interativa** com OpenAPI e Swagger UI.

Os dados são persistidos em **MySQL**, estruturados sob princípios de **Domain-Driven Design (DDD)**, **Clean Architecture** e **Ports & Adapters**.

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
                 │  JPA/MySQL · ViaCEP · Security · Docs    │
                 └──────────────────────────────────────────┘
```

---

## `CONCEITOS APLICADOS`

```text
SISTEMA DE BANCO (SPRING BOOT 4 + JAVA 25)

[✓] Arquitetura em camadas com Domain-Driven Design (DDD)
[✓] Separação entre application, domain, infrastructure e presentation
[✓] Domínio rico com ContaBancaria, ContaCorrente, Poupança e Investimento
[✓] Padrão Factory para criação de contas
[✓] Ports & Adapters com ContaDAO e CredencialDAO
[✓] Persistência com Spring Data JPA, Hibernate e MySQL
[✓] Controle de concorrência com lock otimista (@Version)
[✓] Transações com Spring @Transactional
[✓] Autenticação e autorização com Spring Security
[✓] HTTP Basic stateless com papéis CLIENTE e ADMIN
[✓] Senhas armazenadas com BCrypt
[✓] Validação de entrada com Bean Validation
[✓] Tratamento de erros com ProblemDetail (RFC 9457)
[✓] Integração externa com ViaCEP
[✓] Interface web com HTML, CSS e JavaScript
[✓] Documentação OpenAPI e Swagger UI
[✓] Observabilidade com Actuator, Micrometer, Prometheus e Grafana
[✓] Testes unitários, de integração e de concorrência com JUnit 5
```

---

## `ENDPOINTS DA API`

| Operação | Método / Endpoint | Acesso | Descrição |
|---|---|---|---|
| 🏦 **Criar conta** | `POST /contas` | Público | Cadastra conta, endereço e credencial de acesso |
| 👤 **Minha conta** | `GET /contas/me` | `CLIENTE` | Retorna os dados da conta autenticada |
| 📝 **Meu extrato** | `GET /contas/me/extrato` | `CLIENTE` | Retorna o histórico de transações, com limite opcional |
| 💰 **Depositar** | `POST /contas/me/depositos` | `CLIENTE` | Credita um depósito quando o saldo simulado está habilitado |
| 🏧 **Sacar** | `POST /contas/me/saques` | `CLIENTE` | Realiza saque após confirmar a senha atual |
| 🔁 **Transferir** | `POST /transferencias` | `CLIENTE` | Transfere da conta autenticada após confirmar a senha atual |
| 📊 **Listar contas** | `GET /contas` | `ADMIN` | Lista contas paginadas e ordenadas por saldo |
| 🔍 **Buscar conta** | `GET /contas/admin/{cpf}` | `ADMIN` | Consulta uma conta pelo CPF |
| 🧾 **Extrato por CPF** | `GET /contas/admin/{cpf}/extrato` | `ADMIN` | Consulta o extrato de qualquer conta |
| ❌ **Remover conta** | `DELETE /contas/admin/{cpf}` | `ADMIN` | Remove uma conta sem histórico |
| ❤️ **Health check** | `GET /actuator/health` | Público | Verifica o estado da aplicação |
| 📈 **Métricas** | `GET /actuator/prometheus` | `ADMIN` | Expõe métricas para o Prometheus |

O limite diário é calculado pela soma dos saques do dia. A conta corrente tem limite de R$ 2.000, a poupança de R$ 1.000 e a conta investimento de R$ 5.000. Transferências ficam fora dessa soma. A franquia mensal e a tarifa automática de saque da conta corrente foram removidas.

Em `GET /contas/me/extrato`, o parâmetro opcional `limite` aceita inteiros de 1 a 100. A API seleciona no banco os lançamentos mais recentes por data e hora, com desempate pelo identificador, e os devolve do mais antigo ao mais recente dentro do recorte. Sem o parâmetro, retorna todo o histórico. A Visão Geral usa `?limite=3`.

Os dois endpoints de extrato aceitam paginação opcional. Enviar `pagina` ou `tamanho` ativa a paginação. A numeração começa em zero e o tamanho aceita de 1 a 100 lançamentos. Os valores padrão são `pagina=0` e `tamanho=20`. Combinar `limite` com qualquer um desses parâmetros retorna HTTP 400.

Na resposta paginada, `transacoes` vem em ordem decrescente de data e hora, com desempate pelo identificador decrescente. Os campos `pagina`, `tamanho`, `total` e `totalDePaginas` aparecem ao lado dos dados do extrato. Uma página sem lançamentos retorna `transacoes: []` e, se o histórico estiver vazio, `totalDePaginas: 0`. Chamadas antigas sem paginação mantêm a ordem e o JSON originais.

Os extratos do cliente (`GET /contas/me/extrato`) e do administrador (`GET /contas/admin/{cpf}/extrato`) deixaram de retornar `saquesRealizadosNoMes` e `saquesGratuitosRestantes`. O objeto `detalhes` da conta corrente passa a ser vazio. Lançamentos históricos `TAXA_SAQUE` e `TAXA_MANUTENCAO` continuam visíveis no extrato.

---

## `INTERFACE WEB`

A aplicação inclui uma interface web servida pelo próprio Spring Boot em `src/main/resources/static`.

### Autenticação

O usuário pode entrar com CPF e senha ou criar uma nova conta.

<div align="center">

<img src="docs/images/interface-login.png" alt="Tela de login do MeuBanco" width="720">

<p><sub>Tela de login e acesso à conta.</sub></p>

</div>

<div align="center">

<img src="docs/images/interface-dashboard.png" alt="Tela inicial do MeuBanco" width="720">

<p><sub>Tela inicial com saldo, operações e dados da conta.</sub></p>

</div>

---

## `SEGURANÇA`

A API utiliza **HTTP Basic** com sessão stateless.

```text
[✓] Cadastro público apenas para criação de conta
[✓] CLIENTE acessa somente a própria conta por /contas/me
[✓] ADMIN acessa listagem, consulta, extrato e exclusão
[✓] Rotas não mapeadas são negadas por padrão
[✓] Senhas armazenadas com BCrypt
[✓] Mensagem idêntica para usuário inexistente e senha incorreta
[✓] Seed de administrador controlado por variável de ambiente
[✓] Respostas 401 em JSON, sem popup nativo de autenticação
[✓] CSRF desativado por ser uma API stateless sem cookies
```

> **Limitação:** HTTP Basic envia credenciais em todas as requisições. Em produção, a aplicação deve ser exposta exclusivamente por HTTPS.

### Limites de tentativas

| Fluxo | Cota | Janela |
| --- | --- | --- |
| HTTP Basic (cliente e administrador) | 20 falhas por origem e 5 por identificador normalizado, em cotas independentes | 5 minutos |
| Cadastro por `POST /contas` | 5 requisições por origem, inclusive com corpo inválido | 1 minuto |
| Confirmação de movimentação | 5 confirmações incorretas por cliente, somadas entre saque e transferência | 5 minutos |

A janela fixa começa no primeiro evento contabilizado. Autenticações válidas e confirmações corretas não consomem cota nem zeram falhas anteriores. A partir do limite, as requisições cobertas recebem `429 Too Many Requests` com `Retry-After` em segundos. Uma tentativa bloqueada não prolonga a janela. Antes do bloqueio, senha Basic incorreta e usuário inexistente recebem o mesmo `401`.

A origem é o endereço remoto da conexão. Por padrão, a API ignora `Forwarded` e `X-Forwarded-For`. Atrás de um proxy nessa configuração, os usuários compartilham a cota do endereço do proxy.

As cotas ficam em memória na instância, com até 10.000 chaves por cota e remoção de entradas expiradas ao consultar ou atualizar a cota. Se ela atingir a capacidade, novas chaves aguardam a próxima expiração. Reiniciar a aplicação limpa as contagens. Réplicas têm contagens independentes. Uma implantação com várias instâncias precisa de um limitador compartilhado para impor a mesma cota em todas elas.

---

## `COMO EXECUTAR`

### 1. Pré-requisitos

- **Java 25**
- **Maven 3.9+**
- **Docker** e **Docker Compose**

### 2. Subir a infraestrutura

```bash
docker compose up -d db prometheus grafana
```

O MySQL será iniciado na porta `3307`, o Prometheus em `9090` e o Grafana em `3000`.

### 3. Configurar a senha do administrador

```bash
# Linux/macOS
export ADMIN_PASSWORD="<senha inicial do administrador>"

# Windows PowerShell
$env:ADMIN_PASSWORD="<senha inicial do administrador>"
```

O administrador será criado automaticamente no primeiro start, caso ainda não exista.

### 4. Executar a aplicação

```bash
mvn spring-boot:run
```

A interface e a API estarão disponíveis em:

```text
http://localhost:8080
```

### 5. Executar com Swagger e saldo simulado

A configuração `banco.saldo-simulado.habilitado` é `false` por padrão em `application.yml`. Nesse modo, `POST /contas` aceita `saldoInicial: 0` e recusa saldo inicial positivo antes de consultar o ViaCEP ou salvar a conta e a credencial. `POST /contas/me/depositos` recusa o depósito antes de alterar o saldo ou o extrato. As duas recusas retornam `422` em `application/problem+json`, com `codigo: SALDO_SIMULADO_DESABILITADO` e uma mensagem específica para a operação.

O perfil local `dev` habilita o saldo simulado em `application-dev.yml`. Use este perfil para testar cadastro com saldo inicial positivo e depósitos manuais. Saques, transferências e extratos funcionam nos dois modos.

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

Acesse:

```text
http://localhost:8080/swagger-ui.html
```

<details>
<summary><strong>💡 Exemplos práticos de requisição (cURL)</strong></summary>

<br>

#### 1. Criar conta

```bash
curl -X POST http://localhost:8080/contas \
  -H "Content-Type: application/json" \
  -d '{
    "titular": "Kaíque Jacob",
    "cpf": "52998224725",
    "email": "kaique@example.com",
    "cep": "01001000",
    "tipo": "CORRENTE",
    "saldoInicial": 0,
    "senha": "<senha escolhida no cadastro>"
  }'
```

#### 2. Consultar a própria conta

```bash
curl -u 52998224725 \
  http://localhost:8080/contas/me
```

#### 3. Realizar depósito simulado com o perfil local `dev`

```bash
curl -X POST http://localhost:8080/contas/me/depositos \
  -u 52998224725 \
  -H "Content-Type: application/json" \
  -d '{"valor": 250.00}'
```

#### 4. Confirmar saque ou transferência

Na interface, revise o valor e, na transferência, o CPF de destino. Digite a senha atual do Sistema Banco para confirmar a operação.

Na API, envie as credenciais HTTP Basic e um corpo JSON com estes campos obrigatórios:

| Rota | Campos |
| --- | --- |
| `POST /contas/me/saques` | `valor` (número positivo) e `senha` (senha atual, texto de até 64 caracteres) |
| `POST /transferencias` | `cpfDestino` (texto), `valor` (número positivo) e `senha` (senha atual, texto de até 64 caracteres) |

A API retorna `400` se a senha estiver ausente ou em branco e `401` se a autenticação HTTP Basic falhar. Uma confirmação incorreta retorna `422` em `application/problem+json`, com `codigo: SENHA_CONFIRMACAO_INVALIDA`. O usuário pode corrigir a senha na interface sem entrar novamente.

#### 5. Listar contas como administrador

```bash
curl -u admin \
  http://localhost:8080/contas
```

</details>

---

## `TESTES AUTOMATIZADOS`

O projeto inclui testes unitários, testes de repositório, testes de segurança, testes de concorrência e testes de integração ponta a ponta.

```bash
mvn test
```

Cenários cobertos:

```text
[✓] Regras de depósito, saque, transferência e taxas
[✓] Criação de contas por tipo
[✓] Persistência e consulta com JPA
[✓] Rollback em falhas de transação
[✓] Conflito de concorrência com lock otimista
[✓] Autenticação HTTP Basic
[✓] Autorização por CLIENTE e ADMIN
[✓] Proteção contra acesso à conta de outro usuário
[✓] Cadastro público e criação de credencial
[✓] Tratamento global de erros
[✓] Integração com ViaCEP
```

---

## `ESTRUTURA DO PROJETO`

A estrutura segue os princípios de **Domain-Driven Design**, **Clean Architecture** e **Ports & Adapters**:

```text
src/main/java/br/com/sistemabanco/
├── application/              # Casos de uso e orquestração do negócio
│   ├── ContaService.java
│   └── RegistroDeConta.java
│
├── domain/                   # Núcleo do negócio, sem dependência de framework
│   ├── exception/            # Exceções de negócio
│   ├── factory/              # Criação de contas
│   ├── model/                # ContaBancaria, Transacao, Endereco e tipos
│   ├── repository/           # Portas: ContaDAO e CredencialDAO
│   ├── service/              # Contrato do serviço de CEP
│   └── validation/           # Validação de CPF
│
├── infrastructure/           # Detalhes técnicos e adaptadores externos
│   ├── client/               # Integração com ViaCEP
│   ├── config/               # Configurações de cliente e propriedades
│   ├── openapi/              # Configuração do Swagger/OpenAPI
│   ├── persistence/          # JPA, entidades, mappers e repositórios
│   └── security/             # Usuários, papéis, BCrypt e Spring Security
│
└── presentation/             # Camada de entrada HTTP
    ├── controller/           # Controllers REST
    ├── handler/              # Tratamento global de erros
    ├── mapper/               # Conversão domínio -> DTO
    ├── request/              # DTOs de entrada
    ├── response/             # DTOs de saída
    └── validation/           # Validações de payload
```

<details>
<summary><strong>Visualizar árvore completa de arquivos</strong></summary>

```text
sistema-de-banco/
├── src/
│   ├── main/
│   │   ├── java/br/com/sistemabanco/
│   │   │   ├── application/
│   │   │   ├── domain/
│   │   │   ├── infrastructure/
│   │   │   └── presentation/
│   │   └── resources/
│   │       ├── static/
│   │       │   ├── index.html
│   │       │   ├── style.css
│   │       │   └── js/
│   │       ├── application.yml
│   │       └── application-dev.yml
│   └── test/
│       └── java/br/com/sistemabanco/
│           ├── application/
│           ├── domain/
│           ├── infrastructure/
│           ├── integration/
│           └── presentation/
├── docker-compose.yml
├── prometheus.yml
├── pom.xml
├── schema.sql
└── README.md
```

</details>

---

## `OBSERVABILIDADE`

A aplicação expõe métricas no formato Prometheus por meio do Actuator:

```text
http://localhost:8080/actuator/prometheus
```

O Prometheus coleta as métricas periodicamente e o Grafana permite visualizá-las em dashboards.

| Serviço | URL |
|---|---|
| Interface web e API | `http://localhost:8080` |
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| Prometheus | `http://localhost:9090` |
| Grafana | `http://localhost:3000` |

---

## `TECNOLOGIAS`

<pre align="center">
[SYSTEM STATUS]

Language  : JAVA 25
Framework : SPRING BOOT 4
Security  : SPRING SECURITY + HTTP BASIC + BCRYPT
Database  : MYSQL + SPRING DATA JPA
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

**Java • Spring Boot • Spring Security • MySQL • Docker • Prometheus • Grafana**

</div>
