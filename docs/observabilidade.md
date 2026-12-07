# Observabilidade

[Voltar ao README](../README.md)

## Configuração local

Defina `POSTGRES_PASSWORD`, `GRAFANA_PASSWORD` e `PROMETHEUS_PASSWORD_FILE` no mesmo terminal que executará o Compose e o Maven. O Compose resolve essas variáveis mesmo quando você sobe só o PostgreSQL. O usuário padrão do PostgreSQL é `banco` e a URL JDBC local é `jdbc:postgresql://127.0.0.1:5432/banco_db`. Defina `POSTGRES_USER` se usar outro usuário.

No PowerShell, informe as senhas nos prompts. O arquivo de coleta fica fora do repositório, com uma única linha em UTF-8. Restrinja o acesso ao usuário local e ao Docker Desktop.

```powershell
function Ler-SegredoLocal($mensagem) {
    $valor = Read-Host $mensagem -AsSecureString
    [System.Net.NetworkCredential]::new('', $valor).Password
}

$env:POSTGRES_PASSWORD = Ler-SegredoLocal 'Senha do PostgreSQL'
$env:GRAFANA_PASSWORD = Ler-SegredoLocal 'Senha inicial do Grafana'
$pastaSegredos = Join-Path $env:USERPROFILE '.sistema-banco'
New-Item -ItemType Directory -Force -Path $pastaSegredos | Out-Null
$env:PROMETHEUS_PASSWORD_FILE = Join-Path $pastaSegredos 'prometheus-password.txt'
[System.IO.File]::WriteAllText($env:PROMETHEUS_PASSWORD_FILE, (Ler-SegredoLocal 'Senha exclusiva do Prometheus'))
```

Para criar um administrador local na primeira inicialização, defina `$env:ADMIN_PASSWORD = Ler-SegredoLocal 'Senha inicial do administrador'`. As variáveis de inicialização do banco e do Grafana se aplicam à criação inicial. Para rotacionar a senha de coleta, atualize o arquivo, reinicie a aplicação e recrie o contêiner do Prometheus.

## Coleta local

Inicie o PostgreSQL e a aplicação conforme o [README](../README.md#como-executar). Em seguida, suba a coleta e o painel.

```bash
docker compose up -d prometheus grafana
```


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

## Verificações de deploy

- Confirme o HTTPS com certificado válido e a resposta pública `200` com `{"status":"UP"}` no health. A coleta HTTP do Compose se destina ao ambiente local.
- Confira que as demais rotas do Actuator ficam indisponíveis no Render mesmo para o administrador. O Swagger público requer o perfil `deploy,demo`.
- Mantenha `server.forward-headers-strategy: none`. A validação e a configuração da origem confiável estão no [guia de deploy](deploy.md#origem-das-cotas-no-render).
