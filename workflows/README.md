# Monitoramento da API pelo GitHub Actions

O workflow [`monitoramento-api.yml`](../.github/workflows/monitoramento-api.yml) executa diariamente às 12h17 UTC e também pode ser iniciado manualmente. Cada execução cria um contêiner descartável com `docker.n8n.io/n8nio/n8n:3.5.8`, importa o fluxo inativo [monitoramento-api-publica.json](monitoramento-api-publica.json), executa-o pela CLI e remove o contêiner. Não há servidor n8n permanente nem armazenamento persistente.

Antes de configurar o proprietário temporário e importar a credencial, o script aguarda até 90 segundos pelo endpoint local `/healthz/readiness` do n8n. Esse endpoint confirma que as migrações do banco descartável terminaram e que o n8n está pronto para receber chamadas.

O fluxo faz somente estas consultas GET, nessa ordem:

1. `/actuator/health`, sem autenticação. Espera HTTP 200 com JSON `status: UP`. Timeout, erro transitório de rede, 502/503/504 e a tela HTML de inicialização do Render retornada com 200 permitem até dez tentativas no total, com 30 segundos entre elas. Outros status, JSON inválido e estado diferente de `UP` encerram a checagem.
2. `/contas/me`, com HTTP Basic.
3. `/contas/me/extrato?limite=1`, com a mesma credencial. A consulta é omitida se a conta falhar. Extrato vazio é válido; quando há resposta, o CPF precisa corresponder ao da conta e `transacoes` precisa ser uma lista.

As chamadas têm timeout de 20 segundos e não seguem redirecionamentos. Falhas nas rotas autenticadas não repetem tentativas de login. O orçamento do health é de até 470 segundos, somando dez chamadas de até 20 segundos e nove esperas de 30 segundos. O job inteiro tem limite de 12 minutos.

## Preparar a conta fictícia

Cadastre uma conta de teste **uma única vez** pela rota pública `POST /contas`, disponível no [Swagger da API](https://sistema-banco-api.onrender.com/). Use somente dados fictícios, um CPF ainda não cadastrado e uma senha exclusiva para esta conta. Informe `tipo: "CORRENTE"` e `saldoInicial: 0`; o cadastro público cria a conta com papel `CLIENTE`. Não faça depósitos nem use dados ou credenciais de uma pessoa real.

O corpo do cadastro também exige `titular`, `email` e um CEP válido. Mantenha o CPF sem pontuação e guarde o CPF e a senha usados; eles serão os valores dos dois secrets abaixo. A conta deve permanecer com saldo zero.

## Configurar GitHub Actions Secrets

No repositório, abra **Settings → Secrets and variables → Actions → New repository secret** e crie:

| Secret | Valor |
| --- | --- |
| `BANCO_MONITOR_CPF` | CPF da conta fictícia, somente dígitos |
| `BANCO_MONITOR_SENHA` | Senha exclusiva cadastrada para essa conta |

Use **Actions secrets**, não variables. O job verifica os dois valores antes de iniciar qualquer consulta. Não os inclua em arquivos, argumentos de comandos, logs ou no JSON exportado do workflow.

Após configurar os secrets e disponibilizar esta branch no GitHub, valide uma execução em **Actions → Monitoramento da API → Run workflow**. O resumo do job informa estado, etapa, categoria, códigos HTTP, tentativas de health e duração. Fases não executadas aparecem como `skipped`. Não são publicados CPF, senha, corpo de resposta, dados de cadastro ou saída bruta dos nós. O n8n também não persiste histórico nem dados por nó.

## Executar localmente

Requer Docker Desktop com suporte a contêineres Linux. No PowerShell, carregue os valores no ambiente da sessão a partir de um gerenciador seguro ou de prompts; não os escreva no comando nem em arquivos. Em seguida, execute na raiz do repositório:

```powershell
docker run --rm `
  --mount "type=bind,source=$($PWD.Path)\workflows,target=/workflows,readonly" `
  --env BANCO_MONITOR_CPF `
  --env BANCO_MONITOR_SENHA `
  --env N8N_MONITOR_WORKFLOW=/workflows/monitoramento-api-publica.json `
  --entrypoint node `
  docker.n8n.io/n8nio/n8n:3.5.8 `
  /workflows/executar-monitoramento.mjs
```

O comando imprime somente o resumo validado em JSON e retorna código diferente de zero se a configuração, a importação, a execução ou a checagem falhar. Para remover os valores da sessão depois da execução:

```powershell
Remove-Item Env:BANCO_MONITOR_CPF, Env:BANCO_MONITOR_SENHA
```

Os testes locais verificam a espera configurada e os limites do relatório. Os testes de integração usam o mesmo contêiner, uma API HTTP simulada e esperas reduzidas para um segundo. Eles cobrem a recuperação na décima tentativa e o encerramento quando todas as tentativas falham. Execute a suíte com:

```powershell
node --test workflows/monitoramento-api.test.mjs
```

## Agenda e custos

O serviço no Render Free entra em repouso após 15 minutos sem tráfego. A checagem diária acorda a API, e a primeira resposta pode ser a tela de inicialização. A janela de novas tentativas cobre o caso observado em que o Spring Boot levou 140,5 segundos para iniciar. O plano Free oferece 750 horas por workspace por mês. O runner padrão do GitHub Actions é gratuito para repositórios públicos.

Agendamentos do GitHub usam UTC, rodam a partir da branch padrão e podem atrasar sob carga. Em repositórios públicos, o GitHub pode desativar workflows agendados após 60 dias sem atividade no repositório. Use **Run workflow** para uma checagem imediata ou diagnóstico.

- [Render Free](https://render.com/docs/free)
- [Evento schedule do GitHub Actions](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#schedule)
- [Cobrança do GitHub Actions](https://docs.github.com/en/billing/concepts/product-billing/github-actions)
