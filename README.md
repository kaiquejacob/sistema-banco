<div align="center">

<img src="https://readme-typing-svg.demolab.com?font=JetBrains+Mono&weight=600&size=17&duration=2500&pause=700&color=FFFFFF&center=true&vCenter=true&width=1000&lines=%5BSYSTEM%5D+BANKING+API+ONLINE;%5BSYSTEM%5D+LOADING+SECURITY+MODULE...;%5BSYSTEM%5D+SPRING+SECURITY+CONNECTED;%5BSYSTEM%5D+POSTGRESQL+%26+PROMETHEUS+CONNECTED;%5BSYSTEM%5D+READY+FOR+TRANSACTIONS..." alt="Typing Animation">

<h1>SISTEMA DE BANCO</h1>

<p>
  <strong>KAIQUE JACOB</strong> · Java 25 · Spring Boot 4 · Spring Security · PostgreSQL · Docker
</p>

</div>

---

<div align="center">

![Java](https://img.shields.io/badge/Java%2025-0B0F14?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot%204-0B0F14?style=for-the-badge)
![Spring Security](https://img.shields.io/badge/Spring%20Security-0B0F14?style=for-the-badge)
![Spring Data JPA](https://img.shields.io/badge/Spring%20Data%20JPA-0B0F14?style=for-the-badge)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-0B0F14?style=for-the-badge)
![Docker](https://img.shields.io/badge/Docker-0B0F14?style=for-the-badge)
![Prometheus](https://img.shields.io/badge/Prometheus-0B0F14?style=for-the-badge)
![Grafana](https://img.shields.io/badge/Grafana-0B0F14?style=for-the-badge)

</div>

## `SOBRE`

API REST de sistema bancário desenvolvida em **Java 25** com **Spring Boot 4**, **Spring Security**, **Spring Data JPA** e **PostgreSQL**.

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

Os dados são persistidos em **PostgreSQL**, estruturados sob princípios de **Domain-Driven Design (DDD)**, **Clean Architecture** e **Ports & Adapters**.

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

```text
SISTEMA DE BANCO (SPRING BOOT 4 + JAVA 25)

[✓] Arquitetura em camadas com Domain-Driven Design (DDD)
[✓] Separação entre application, domain, infrastructure e presentation
[✓] Domínio rico com ContaBancaria, ContaCorrente, Poupança e Investimento
[✓] Padrão Factory para criação de contas
[✓] Ports & Adapters com ContaDAO e CredencialDAO
[✓] Persistência com Spring Data JPA, Hibernate e PostgreSQL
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
| ❤️ **Health check** | `GET /actuator/health` | Público | Retorna apenas o estado da aplicação |
| 📈 **Métricas** | `GET /actuator/prometheus` | `ADMIN`, `COLETA_METRICAS` | Expõe métricas no formato Prometheus |

O limite diário é calculado pela soma dos saques do dia e reinicia à meia-noite em `America/Sao_Paulo`. A conta corrente tem limite de R$ 2.000, a poupança de R$ 1.000 e a conta investimento de R$ 5.000. Transferências ficam fora dessa soma. A franquia mensal e a tarifa automática de saque da conta corrente foram removidas.

Os novos lançamentos são gravados no horário de São Paulo. O extrato continua devolvendo data e hora sem offset, e os horários já gravados são preservados. No cálculo diário, o histórico é lido pela data local registrada. Registros legados gravados em outro fuso exigem conferência antes de reutilizar esse banco.

Em `GET /contas/me/extrato`, o parâmetro opcional `limite` aceita inteiros de 1 a 100. A API seleciona no banco os lançamentos mais recentes por data e hora, com desempate pelo identificador, e os devolve do mais antigo ao mais recente dentro do recorte. Sem o parâmetro, retorna todo o histórico. A Visão Geral usa `?limite=3`.

Os dois endpoints de extrato aceitam paginação opcional. O recorte por `limite` é aplicado apenas no extrato do cliente. Enviar `pagina` ou `tamanho` ativa a paginação. A numeração começa em zero e o tamanho aceita de 1 a 100 lançamentos. Os valores padrão são `pagina=0` e `tamanho=20`. Combinar `limite` com qualquer um desses parâmetros retorna HTTP 400.

Na resposta paginada, `transacoes` vem em ordem decrescente de data e hora, com desempate pelo identificador decrescente. Os campos `pagina`, `tamanho`, `total` e `totalDePaginas` aparecem ao lado dos dados do extrato. Uma página sem lançamentos retorna `transacoes: []` e, se o histórico estiver vazio, `totalDePaginas: 0`. Chamadas antigas sem paginação mantêm a ordem e o JSON originais.

Os extratos do cliente (`GET /contas/me/extrato`) e do administrador (`GET /contas/admin/{cpf}/extrato`) deixaram de retornar `saquesRealizadosNoMes` e `saquesGratuitosRestantes`. O objeto `detalhes` da conta corrente passa a ser vazio. Lançamentos históricos `TAXA_SAQUE` e `TAXA_MANUTENCAO` continuam visíveis no extrato.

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
- **Docker** e **Docker Compose**, com contêineres Linux
- **Node.js 24 LTS** para os testes JavaScript

### 2. Configurar os segredos locais

Na raiz do projeto, configure as variáveis no terminal conforme a tabela. Execute os comandos do Compose e do Maven no mesmo terminal para reaproveitar o ambiente. Os exemplos são fictícios.

| Variável | Uso | Exemplo fictício |
|---|---|---|
| `POSTGRES_PASSWORD` | Senha do PostgreSQL usada pelo Compose, pela API e pelo IntelliJ | `<senha-local-postgresql>` |
| `POSTGRES_USER` | Usuário local do PostgreSQL, com padrão `banco` | `banco` |
| `GRAFANA_PASSWORD` | Senha inicial do administrador do Grafana | `<senha-local-grafana>` |
| `ADMIN_PASSWORD` | Senha inicial do usuário `admin` do Sistema Banco, com pelo menos 8 caracteres e até 72 bytes em UTF-8 | `<senha-local-admin-banco>` |
| `PROMETHEUS_PASSWORD_FILE` | Caminho de um arquivo fora do repositório, com a senha exclusiva do usuário `prometheus` (até 72 bytes em UTF-8) | `C:/Users/SeuUsuario/.sistema-banco/prometheus-password.txt` |

No PowerShell, configure o caminho e grave a senha em uma única linha, em UTF-8 sem BOM. Os comandos solicitam as senhas sem incluí-las no histórico do shell.

```powershell
function Ler-SegredoLocal($mensagem) {
    $valor = Read-Host $mensagem -AsSecureString
    [System.Net.NetworkCredential]::new('', $valor).Password
}

$env:POSTGRES_PASSWORD = Ler-SegredoLocal 'Senha do PostgreSQL'
$env:GRAFANA_PASSWORD = Ler-SegredoLocal 'Senha inicial do Grafana'
$env:ADMIN_PASSWORD = Ler-SegredoLocal 'Senha inicial do administrador do Sistema Banco'
$pastaSegredos = Join-Path $env:USERPROFILE '.sistema-banco'
New-Item -ItemType Directory -Force -Path $pastaSegredos | Out-Null
$env:PROMETHEUS_PASSWORD_FILE = Join-Path $pastaSegredos 'prometheus-password.txt'
[System.IO.File]::WriteAllText($env:PROMETHEUS_PASSWORD_FILE, (Ler-SegredoLocal 'Senha exclusiva do Prometheus'))
```

O exemplo de gravação serve para a criação inicial ou a rotação do arquivo. Restrinja o acesso ao arquivo ao usuário local e ao Docker Desktop. A aplicação lê o segredo na inicialização e mantém o hash em memória. O Compose monta o mesmo arquivo somente no contêiner do Prometheus. Depois de uma rotação, reinicie a aplicação e recrie o contêiner de coleta para aplicar o novo arquivo.

A senha literal de coleta que constava no histórico de `prometheus.yml` pertencia ao usuário `admin`. Rotacione a senha do administrador do Sistema Banco em todo ambiente que tenha usado essa credencial. Se os antigos valores padrão do MySQL ou Grafana foram usados, rotacione essas senhas também. Senhas já gravadas no banco ou em volumes existentes exigem rotação no respectivo serviço. As variáveis de inicialização valem para a criação inicial.

### 3. Subir o PostgreSQL

Com o Docker em execução, valide o Compose e aguarde o banco ficar saudável.

```powershell
docker compose config --quiet
docker compose config --services
docker compose up -d --wait postgres
```

No IntelliJ, abra **Database → + → Data Source → PostgreSQL**. Preencha o host com `127.0.0.1`, a porta com `5432` e o banco com `banco_db`. Use o valor de `POSTGRES_USER` (padrão `banco`) e a senha de `POSTGRES_PASSWORD`. Baixe o driver se a IDE solicitar e clique em **Test Connection**.

Na configuração de execução da API em **Run → Edit Configurations → Environment variables**, forneça `POSTGRES_PASSWORD` e, se usar um usuário personalizado, `POSTGRES_USER`. Configure também `ADMIN_PASSWORD` e `PROMETHEUS_PASSWORD_FILE` se usar esses recursos. O JDBC padrão é `jdbc:postgresql://127.0.0.1:5432/banco_db`. Remova um `DB_URL` legado que aponte para o MySQL ou atualize-o para essa URL.

O serviço `postgres` usa PostgreSQL 18.3 e persiste os dados no volume `postgres_data`. O arquivo `schema.sql` fica como referência do esquema legado do MySQL. O Flyway aplica a V1 para criar o esquema PostgreSQL.

O Compose lista `postgres`, `prometheus` e `grafana`. Mantenha `GRAFANA_PASSWORD` e `PROMETHEUS_PASSWORD_FILE` definidos mesmo ao iniciar só o PostgreSQL, pois o Compose resolve as variáveis do arquivo inteiro.

Para usar a observabilidade, suba os serviços `prometheus` e `grafana` com `docker compose up -d prometheus grafana`. O Grafana atende em `127.0.0.1:3000` e alcança o Prometheus pela URL interna `http://prometheus:9090`.

### 4. Executar a aplicação

O Spring usa `127.0.0.1:5432/banco_db` por padrão. Use as mesmas credenciais do serviço PostgreSQL. Em um volume existente, informe as credenciais já cadastradas no banco.

```bash
mvn spring-boot:run
```

Na primeira execução contra um banco PostgreSQL vazio, o Flyway aplica `src/main/resources/db/migration/V1__criar_esquema_bancario.sql` e registra a versão em `flyway_schema_history`. O Hibernate valida o esquema com `ddl-auto: validate`. Ao reiniciar com o mesmo volume, o Flyway consulta o histórico e aplica apenas versões pendentes. Para um PostgreSQL existente com tabelas criadas manualmente, compare o esquema com a V1 antes de registrar qualquer baseline.

A interface e a API estarão disponíveis em:

```text
http://localhost:8080
```

### 5. Executar com Swagger e saldo simulado

A configuração `banco.saldo-simulado.habilitado` é `false` por padrão em `application.yml`. Nesse modo, `POST /contas` aceita `saldoInicial: 0` e recusa saldo inicial positivo antes de consultar o ViaCEP ou salvar a conta e a credencial. `POST /contas/me/depositos` recusa o depósito antes de alterar o saldo ou o extrato. As duas recusas retornam `422` em `application/problem+json`, com `codigo: SALDO_SIMULADO_DESABILITADO` e uma mensagem específica para a operação.

O perfil local `dev` habilita o Swagger, o OpenAPI e o saldo simulado em `application-dev.yml`. Use este perfil para testar cadastro com saldo inicial positivo e depósitos manuais. Saques, transferências e extratos funcionam nos dois modos.

```bash
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Acesse:

```text
http://localhost:8080/swagger-ui.html
http://localhost:8080/v3/api-docs
```

A interface Swagger e o documento OpenAPI ficam indisponíveis no perfil padrão. Em `dev`, use **Authorize** no Swagger UI com o CPF e a senha de uma conta de demonstração. Em **Contas**, abra `GET /contas/me`, clique em **Try it out** e depois em **Execute**. O cadastro em `POST /contas` é público. As operações de cliente e administrador mantêm seus requisitos de HTTP Basic e papel.

<details>
<summary><strong>💡 Exemplos práticos de requisição (cURL)</strong></summary>

<br>

#### 1. Criar conta

```bash
curl -X POST http://localhost:8080/contas \
  -H "Content-Type: application/json" \
  -d '{
    "titular": "Marina Exemplo",
    "cpf": "12345678909",
    "email": "marina@example.com",
    "cep": "01001000",
    "tipo": "CORRENTE",
    "saldoInicial": 0,
    "senha": "<senha escolhida no cadastro>"
  }'
```

#### 2. Consultar a própria conta

```bash
curl -u 12345678909 \
  http://localhost:8080/contas/me
```

#### 3. Realizar depósito simulado com o perfil local `dev`

```bash
curl -X POST http://localhost:8080/contas/me/depositos \
  -u 12345678909 \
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

Cadastro e confirmação aceitam senhas com até 64 caracteres e até 72 bytes em UTF-8. Caracteres multibyte ocupam mais de um byte. A API retorna `400` se a senha de confirmação estiver ausente, em branco ou acima do limite. O cadastro também retorna `400` para senha acima do limite. Falhas de autenticação HTTP Basic retornam `401`. Uma confirmação incorreta retorna `422` em `application/problem+json`, com `codigo: SENHA_CONFIRMACAO_INVALIDA`. O usuário pode corrigir a senha na interface sem entrar novamente.

#### 5. Listar contas como administrador

```bash
curl -u admin \
  http://localhost:8080/contas
```

</details>

---

## `BUILD DA API PARA DEPLOY`

O build padrão (`mvn package`) e a execução pelo IntelliJ servem a interface web. O perfil Maven `api` gera `target/api/sistema-de-banco-1.0.0.jar` com a configuração Spring e as migrações Flyway. O JAR da API exclui `BOOT-INF/classes/static/`. O perfil Spring padrão mantém o Swagger e o saldo simulado desativados.

```powershell
mvn -B -Papi -DskipTests package
jar tf target/api/sistema-de-banco-1.0.0.jar | Select-String 'BOOT-INF/classes/(static/|db/migration/|application)'
docker build -t sistema-banco:7.2.1-local .
```

O Dockerfile compila e executa a API com Java 25. O processo usa o UID/GID `10001:10001`. A API escuta em `PORT`, com padrão `8080`. O contexto de build permite apenas o POM, os fontes Java, a configuração Spring e as migrações SQL.

A imagem ativa por padrão o perfil Spring `deploy`. Nesse perfil, o único endpoint do Actuator exposto pela web é `/actuator/health`, que retorna somente o estado. Swagger e OpenAPI ficam desativados em `deploy` e `deploy,dev`. Para uma demonstração pública da documentação, ative explicitamente `deploy,demo`. O perfil `dev` sozinho mantém a página inicial e os recursos de demonstração local.

### Origem das cotas no Render

Por padrão, o cadastro e a autenticação HTTP Basic usam o endereço da conexão para as cotas por origem. O modo Render exige o perfil `deploy`, `BANCO_COTAS_RENDER_HABILITADO=true` e `BANCO_COTAS_RENDER_INGRESSO` com os IPs exatos dos proxies que se conectam à aplicação, separados por vírgula.

Antes de preencher a lista, confirme com o Render quais endereços de conexão pertencem exclusivamente ao ingresso público que sobrescreve `CF-Connecting-IP`. O Render documenta essa sobrescrita no ingresso público e permite, conforme o plano, conexões pela rede privada ao mesmo servidor HTTP. Endereços compartilhados com tráfego privado ou direto não servem para identificar o ingresso. [Sobrescrita do cabeçalho no Render](https://render.com/articles/host-pocketbase-on-render) · [Rede privada do Render](https://render.com/docs/private-network)

Os endereços exclusivos do ingresso deste serviço ainda precisam ser confirmados. Até lá, deixe o modo desligado e a lista vazia. Com lista vazia, conexão fora da lista ou cabeçalho ausente, repetido ou inválido, a aplicação usa o endereço da conexão. A validação aceita um único IPv4 ou IPv6 literal, sem DNS.

### Validar a imagem com um banco vazio

Em um PowerShell novo, execute os comandos abaixo. Use uma rede Docker exclusiva para o teste e uma senha descartável. O único acesso pelo host fica em `127.0.0.1:18080`.

```powershell
$env:POSTGRES_PASSWORD = [guid]::NewGuid().ToString('N')
$env:ADMIN_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Senha descartável do admin' -AsSecureString)).Password
docker network create banco-api-teste
docker run -d --name banco-api-teste-db --network banco-api-teste `
  -e POSTGRES_DB=banco_db -e POSTGRES_USER=banco -e POSTGRES_PASSWORD postgres:18.3

$bancoPronto = $false
for ($tentativa = 0; $tentativa -lt 30; $tentativa++) {
  docker exec banco-api-teste-db pg_isready -h 127.0.0.1 -U banco -d banco_db
  if ($LASTEXITCODE -eq 0) {
    $bancoPronto = $true
    break
  }
  Start-Sleep -Seconds 1
}
if (!$bancoPronto) { throw 'O PostgreSQL descartável não iniciou.' }

docker run -d --name banco-api-teste-app --network banco-api-teste `
  -p 127.0.0.1:18080:8081 -e PORT=8081 `
  -e DB_URL=jdbc:postgresql://banco-api-teste-db:5432/banco_db `
  -e POSTGRES_USER=banco -e POSTGRES_PASSWORD -e ADMIN_PASSWORD sistema-banco:7.2.1-local
```

Após a inicialização da API, confira o health, a migração e o acesso anônimo.

```powershell
curl.exe --noproxy '*' -i http://127.0.0.1:18080/actuator/health
docker exec banco-api-teste-db psql -U banco -d banco_db -c "SELECT version, success FROM flyway_schema_history WHERE version = '1';"
foreach ($rota in '/', '/index.html', '/css/style.css', '/js/app.js', '/assets/banco.svg',
                 '/swagger-ui.html', '/v3/api-docs', '/contas/me') {
  curl.exe --noproxy '*' -sS -o NUL -w "$rota %{http_code}`n" "http://127.0.0.1:18080$rota"
}
```

O health deve retornar `200` com `{"status":"UP"}`, a versão `1` deve aparecer com `success` verdadeiro e `GET /contas/me` deve retornar `401`. As rotas da interface e dos arquivos estáticos devem retornar `404`.

Com HTTP Basic, informe a senha descartável quando o curl solicitar. `GET /contas` deve retornar `200` para o administrador. As rotas do Swagger, do OpenAPI e dos demais endpoints do Actuator devem continuar indisponíveis. Envie também um cadastro com saldo inicial positivo e confirme o `422` com `codigo: SALDO_SIMULADO_DESABILITADO`.

```powershell
$api = 'http://127.0.0.1:18080'
foreach ($rota in '/contas', '/swagger-ui.html', '/swagger-ui/index.html', '/v3/api-docs',
                 '/actuator', '/actuator/info', '/actuator/metrics', '/actuator/prometheus') {
  curl.exe --noproxy '*' -u admin -sS -o NUL -w "$rota %{http_code}`n" "$api$rota"
}
@{
  tipo = 'CORRENTE'; titular = 'Cliente Teste'; cpf = '52998224725'
  email = 'cliente@example.com'; cep = '01001000'; saldoInicial = 1
  senha = 'ClienteFicticioDeployTeste'
} | ConvertTo-Json -Compress | curl.exe --noproxy '*' -i -H 'Content-Type: application/json' --data-binary '@-' "$api/contas"
```

```powershell
docker rm -fv banco-api-teste-app banco-api-teste-db
docker network rm banco-api-teste
Remove-Item Env:POSTGRES_PASSWORD, Env:ADMIN_PASSWORD
```

### Roteiro de demonstração para recrutadores

Para usar o Swagger na validação local da imagem, acrescente `-e SPRING_PROFILES_ACTIVE=deploy,demo` ao comando de inicialização da API, antes do nome da imagem. Abra `http://127.0.0.1:18080/` para chegar ao Swagger UI. A documentação e o health são públicos. As operações protegidas continuam exigindo HTTP Basic e o papel apropriado.

1. Abra `GET /actuator/health` no Swagger, clique em **Try it out** e **Execute**. A resposta esperada é `200` com `{"status":"UP"}`.
2. Em `POST /contas`, use o [exemplo de cadastro](#1-criar-conta) com dados fictícios, um CEP válido e `"saldoInicial": 0`. Guarde o CPF e a senha dessa conta de teste.
3. Clique em **Authorize**, informe o CPF e a senha em `basicAuth` e execute `GET /contas/me` ou `GET /contas/me/extrato`. A conta nova começa com saldo zero e extrato vazio.
4. Para conferir os limites de acesso, tente `GET /contas` com a conta cliente para ver `403`. Depois de sair em **Authorize**, repita `GET /contas/me` para ver `401`. Com a conta cliente autenticada, um depósito simulado devolve `422` com `SALDO_SIMULADO_DESABILITADO`.

Uma conta com saldo zero demonstra consultas, autenticação e validações. Para demonstrar saques e transferências bem-sucedidos, execute a aplicação localmente apenas com `dev` e use contas fictícias financiadas com saldo simulado.

## `POSTGRESQL NO SUPABASE FREE`

Use um projeto novo no plano **Free**, reservado para dados fictícios. O Spring usa `DB_URL`, `POSTGRES_USER` e `POSTGRES_PASSWORD` para montar o datasource que atende à API e ao Flyway. O Flyway aplica a V1 na primeira inicialização, e o Hibernate valida o esquema. O JDBC local continua com `jdbc:postgresql://127.0.0.1:5432/banco_db` como padrão.

No perfil `deploy`, o Hikari abre até **4 conexões por instância**, procura manter **1 conexão ociosa** e espera até **10 segundos** por uma conexão do pool. Esses valores limitam o uso de conexões pela API quando há pouca carga. Some o limite de todas as réplicas e reserve espaço para conexões de administração.

### Preparar o projeto vazio

1. No Dashboard, crie um projeto em uma organização no plano **Free** e guarde a senha do banco no gerenciador de segredos. Use o banco `postgres` desse projeto. [Plano Free do Supabase](https://supabase.com/docs/guides/platform/billing-on-supabase)
2. Antes de iniciar a API ou aplicar a V1, abra **Integrations → Data API** e desligue **Enable Data API**. Em **Database Settings → SSL Configuration**, habilite **Enforce SSL on incoming connections** e baixe o certificado CA. [Data API](https://supabase.com/docs/guides/api/securing-your-api) · [TLS no Supabase](https://supabase.com/docs/guides/platform/ssl-enforcement)
3. No **SQL Editor** desse projeto, crie um esquema vazio para a aplicação com `CREATE SCHEMA sistema_banco AUTHORIZATION postgres;`. Configure `SPRING_DATASOURCE_HIKARI_SCHEMA=sistema_banco` no processo da API. Assim, as tabelas da aplicação e o histórico do Flyway ficam em um esquema próprio.
4. Abra **Connect** e copie o host e o usuário da opção escolhida. Prefira **Direct connection** quando a rede da API tiver IPv6. Se ela tiver apenas IPv4, use **Session pooler** na porta `5432`, com o usuário que inclui a referência do projeto. Use essa mesma conexão para a inicialização com Flyway. [Conexões PostgreSQL no Supabase](https://supabase.com/docs/guides/database/connecting-to-postgres)

### Configurar o JDBC com TLS

Os hosts e usuários abaixo são fictícios. Escolha uma coluna e forneça `POSTGRES_PASSWORD` separadamente como segredo de execução. `sslmode=verify-full` exige TLS e verifica o certificado e o hostname da URL. [TLS no pgJDBC](https://jdbc.postgresql.org/documentation/ssl/)

Na montagem manual local, monte a CA do endpoint escolhido no contêiner em `/run/certs/supabase-ca.crt`, em modo somente leitura e acessível ao UID `10001`.

| Variável | Conexão direta (IPv6) | Pooler compartilhado em modo sessão (IPv4) |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://db.projetoficticio.supabase.co:5432/postgres?sslmode=verify-full&sslrootcert=/run/certs/supabase-ca.crt` | `jdbc:postgresql://aws-0-regiao-ficticia.pooler.supabase.com:5432/postgres?sslmode=verify-full&sslrootcert=/run/certs/supabase-ca.crt` |
| `POSTGRES_USER` | `postgres` | `postgres.projetoficticio` |
| `SPRING_DATASOURCE_HIKARI_SCHEMA` | `sistema_banco` | `sistema_banco` |

No Render, adicione o certificado CA em **Environment → Secret Files** com o nome `supabase-ca.crt`. Use `sslrootcert=/etc/secrets/supabase-ca.crt` no `DB_URL` e mantenha a senha em `POSTGRES_PASSWORD`. [Secret Files no Render](https://render.com/docs/configure-environment-variables#secret-files)

Exemplo fictício de `DB_URL` no Render para o pooler em modo sessão:

```text
jdbc:postgresql://aws-0-regiao-ficticia.pooler.supabase.com:5432/postgres?sslmode=verify-full&sslrootcert=/etc/secrets/supabase-ca.crt
```

Inicie uma instância com `deploy`. Após o health retornar `200` com `{"status":"UP"}`, confira no SQL Editor as tabelas e a migração.

```sql
SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'sistema_banco' AND table_type = 'BASE TABLE'
ORDER BY table_name;

SELECT version, script, success
FROM sistema_banco.flyway_schema_history
ORDER BY installed_rank;
```

Espere encontrar `contas`, `enderecos`, `transacoes`, `usuarios` e `flyway_schema_history`, com a versão `1` marcada como bem-sucedida. Em uma segunda inicialização, a V1 deve continuar registrada uma única vez. Use apenas dados fictícios nesse projeto.

**Validação no Supabase real.** Confirme que o projeto permanece no plano Free e que a Data API está desligada. A partir da rede onde a API vai rodar, teste o DNS e a conectividade IPv6 ou IPv4, a CA e o hostname efetivos, as credenciais e a seleção do esquema. Confira a V1 e o health no ambiente real e compare o uso de conexões com os limites exibidos no Dashboard. O [teste local com PostgreSQL descartável](#validar-a-imagem-com-um-banco-vazio) verifica a inicialização da aplicação e a migração.

## `TESTES AUTOMATIZADOS`

O projeto inclui testes unitários, testes de repositório, testes de segurança, testes de concorrência e testes de integração ponta a ponta.

```powershell
mvn -B test
mvn -B "-Duser.timezone=UTC" "-Dtest=PostgresqlIntegracaoIT" test
node --test "src/test/js/*.test.mjs"
```

A suíte Java padrão inclui testes unitários e testes Spring com H2 em memória, `create-drop` e Flyway desativado. A suíte PostgreSQL exige Docker e usa Testcontainers. Os testes JavaScript rodam com o executor nativo do Node.js.

O [GitHub Actions](.github/workflows/ci.yml) executa as três suítes em jobs Linux independentes em pull requests com destino à `main` e em pushes para a `main`. Os jobs Java usam Java 25, com cache Maven na suíte padrão. O job PostgreSQL usa o Docker do runner, e o job JavaScript usa Node.js 24 LTS. O CI dispensa `.env` e credenciais locais.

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

### Integração com PostgreSQL descartável

O Testcontainers inicia PostgreSQL 18.3 em uma porta aleatória e remove o contêiner no fim. A suíte usa credenciais e dados fictícios, aplica a V1 com Flyway e inicializa o Hibernate com `ddl-auto: validate`. O comando opera no banco descartável e usa a própria conexão de teste, inclusive para o Flyway.

Os testes conferem transferências com centavos e rollback após overflow no destino, saques concorrentes, remoção da credencial por `CASCADE`, proteção do histórico pela chave estrangeira e desempate entre páginas do extrato e da carteira. O teste do limite diário usa um relógio controlável com a JVM em UTC, registra saques dos dois lados da meia-noite de São Paulo e relê a conta no PostgreSQL.

A medição do extrato carrega 500 contas com 200 lançamentos por conta, totalizando 100.000 linhas em `transacoes`. Após `ANALYZE transacoes`, executa `EXPLAIN (ANALYZE, BUFFERS)` para um CPF, com ordenação por data e ID decrescentes, deslocamento de 20 e tamanho de página 20. O plano completo aparece na saída do teste e no relatório do Surefire.

Na execução de referência com PostgreSQL 18.3 local, o plano escolheu `Index Scan Backward using idx_transacoes_cpf_data_id`, sem etapa de ordenação. A leitura percorreu 40 linhas para devolver 20, registrou 43 acertos em buffers compartilhados e teve tempo de execução de 0,107 ms. Esses números descrevem a amostra fictícia e a execução local.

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
│   │       ├── application-deploy.yml
│   │       ├── application-demo.yml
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
├── schema.sql                  # Esquema legado do MySQL
└── README.md
```

</details>

---

## `OBSERVABILIDADE`

A coleta local lê `GET /actuator/prometheus` em `host.docker.internal:8080` com o usuário `prometheus` e a senha montada em `/run/secrets/prometheus_password`. Entre as rotas protegidas, o papel `COLETA_METRICAS` dá acesso apenas a esse GET. O administrador mantém acesso aos endpoints do Actuator e às rotas de gestão. O health público retorna apenas o estado do serviço.

Para conferir a coleta após iniciar a API, consulte os alvos de dentro do contêiner. Após um intervalo de coleta, o alvo `sistema-de-banco` deve aparecer com `health: up`.

```powershell
docker compose exec -T prometheus wget -qO- http://127.0.0.1:9090/api/v1/targets
```

| Serviço | Endereço |
|---|---|
| Interface web e API | `http://localhost:8080` |
| Swagger UI (perfil `dev`) | `http://localhost:8080/swagger-ui.html` |
| Prometheus (rede interna do Compose) | `http://prometheus:9090` |
| Grafana (Windows) | `http://127.0.0.1:3000` |

### Verificações de deploy

- Confirme que a API usa HTTPS com certificado válido no ambiente publicado. A configuração HTTP do Prometheus deste repositório é para o fluxo local.
- Confirme que o health público só expõe `status` e que as demais rotas do Actuator ficam indisponíveis mesmo para o administrador. Mantenha o perfil `deploy` para a API padrão e ative `deploy,demo` apenas quando quiser expor Swagger UI e OpenAPI.
- A validação no proxy real está pendente. Mantenha `server.forward-headers-strategy: none` até confirmar como o provedor identifica o cliente. A cota por origem usa o endereço da conexão e pode agrupar usuários no endereço do proxy. No ingresso real, confira o endereço recebido pelo backend, teste clientes de origens distintas e verifique que cabeçalhos enviados pelo próprio cliente não alteram a origem. Caso o provedor ofereça encaminhamento confiável, restrinja primeiro o acesso direto ao backend e valide quais proxies podem encaminhar esse endereço.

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
