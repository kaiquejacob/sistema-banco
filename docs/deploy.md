# Deploy no Render e no Supabase

[Voltar ao README](../README.md)

O GitHub Actions já roda as três suítes e verifica o conteúdo do JAR da API. O CD será ativado no Render após o merge na `main`. No serviço vinculado ao repositório pelo GitHub, selecione a branch `main` e configure **Settings → Auto-Deploy → After CI Checks Pass**. [Deploy automático no Render](https://render.com/docs/deploys#configuring-auto-deploys)

## Configurar o serviço no Render

1. Use um **Web Service** com runtime **Docker** e o [Dockerfile](../Dockerfile) da raiz. Configure `/actuator/health` como **Health Check Path**.
2. Prepare o banco e o certificado seguindo a seção [PostgreSQL no Supabase](#postgresql-no-supabase). Em **Environment**, configure `DB_URL`, `POSTGRES_USER`, `POSTGRES_PASSWORD` e `SPRING_DATASOURCE_HIKARI_SCHEMA`. Defina `ADMIN_PASSWORD` como segredo se precisar criar um administrador na primeira inicialização.
3. Use `SPRING_PROFILES_ACTIVE=deploy,demo` para o Swagger público. Use `deploy` para uma implantação com a documentação desabilitada. O Render fornece `PORT` e termina HTTPS no ingresso.
4. Após publicar, confira o [health público](https://sistema-banco-api.onrender.com/actuator/health) e siga o [roteiro do Swagger](../README.md#endpoints-da-api). No perfil da demo, o OpenAPI usa `/` como servidor, portanto o **Try it out** usa o mesmo HTTPS da página. Veja também as [verificações de observabilidade](observabilidade.md#verificações-de-deploy).

## Build da API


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

O modo está desativado na demonstração. Os visitantes podem compartilhar a cota por origem quando chegam pelo mesmo proxy. Os endereços exclusivos do ingresso deste serviço ainda precisam ser confirmados. Até lá, deixe o modo desligado e a lista vazia. Com lista vazia, conexão fora da lista ou cabeçalho ausente, repetido ou inválido, a aplicação usa o endereço da conexão. A validação aceita um único IPv4 ou IPv6 literal, sem DNS.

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
  senha = [System.Net.NetworkCredential]::new('', (Read-Host 'Senha da conta fictícia' -AsSecureString)).Password
} | ConvertTo-Json -Compress | curl.exe --noproxy '*' -i -H 'Content-Type: application/json' --data-binary '@-' "$api/contas"
```

```powershell
docker rm -fv banco-api-teste-app banco-api-teste-db
docker network rm banco-api-teste
Remove-Item Env:POSTGRES_PASSWORD, Env:ADMIN_PASSWORD
```

## PostgreSQL no Supabase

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
