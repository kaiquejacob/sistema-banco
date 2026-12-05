import { apiFetch, definirCredenciais, limparCredenciais, estaAutenticado, obterUsuarioLogado } from "./api.js";
import { mostrarToast, formatarMoeda, formatarData, formatarCpf, formatarCep } from "./ui.js";

// Estado da Aplicação
let dadosContaAtual = null;
let perfilAdmin = false;
let consultaDashboard = null;
let consultaLogin = null;
let consultaExtrato = null;
let paginaExtrato = 0;
let totalPaginasExtrato = 0;
let carteiraAdmin = null;

document.addEventListener("DOMContentLoaded", () => {
    configurarNavegacaoAuth();
    configurarNavegacaoSidebar();
    configurarAtalhosDashboard();
    configurarFormularios();
    configurarConsultaCep();
});

/* ==========================================================================
   1. CONTROLE DE TELAS & AUTENTICAÇÃO
   ========================================================================== */

function configurarNavegacaoAuth() {
    const tabLogin = document.getElementById("tab-login");
    const tabCadastro = document.getElementById("tab-cadastro");
    const inicio = document.getElementById("tela-inicio");
    const acesso = document.getElementById("tela-auth");
    const entrar = document.getElementById("inicio-login");
    const criar = document.getElementById("inicio-cadastro");
    let acionador = entrar;

    const selecionar = cadastro => {
        tabLogin.setAttribute("aria-selected", String(!cadastro));
        tabCadastro.setAttribute("aria-selected", String(cadastro));
        tabLogin.tabIndex = cadastro ? -1 : 0;
        tabCadastro.tabIndex = cadastro ? 0 : -1;
        document.getElementById("painel-login").hidden = cadastro;
        document.getElementById("painel-cadastro").hidden = !cadastro;
    };

    const abrir = (cadastro, botao) => {
        acionador = botao;
        selecionar(cadastro);
        inicio.hidden = true;
        acesso.hidden = false;
        (cadastro ? tabCadastro : tabLogin).focus();
    };

    entrar.addEventListener("click", () => abrir(false, entrar));
    criar.addEventListener("click", () => abrir(true, criar));
    document.getElementById("voltar-inicio").addEventListener("click", evento => {
        evento.preventDefault();
        consultaLogin?.abort();
        limparCredenciais();
        document.getElementById("login-senha").value = "";
        document.getElementById("cad-senha").value = "";
        acesso.hidden = true;
        inicio.hidden = false;
        acionador.focus();
    });
    tabLogin.addEventListener("click", () => selecionar(false));
    tabCadastro.addEventListener("click", () => selecionar(true));
    for (const tab of [tabLogin, tabCadastro]) {
        tab.addEventListener("keydown", evento => {
            const { key } = evento;
            if (!["ArrowLeft", "ArrowRight", "Home", "End"].includes(key)) return;
            evento.preventDefault();
            const cadastro = key === "End" || (key !== "Home" && tab === tabLogin);
            selecionar(cadastro);
            (cadastro ? tabCadastro : tabLogin).focus();
        });
    }

    document.getElementById("btn-logout").addEventListener("click", () => {
        limparCredenciais();
        const dialogo = document.getElementById("confirmacao-operacao");
        document.getElementById("confirmacao-senha").value = "";
        if (dialogo.open) dialogo.close("cancelar");
        consultaDashboard?.abort();
        consultaDashboard = null;
        fecharExtrato();
        fecharCarteiraAdmin();
        dadosContaAtual = null;
        perfilAdmin = false;
        document.getElementById("tela-app").style.display = "none";
        atualizarCardsDashboard(null);
        renderizarTabelaUltimasMovimentacoes([]);
        document.getElementById("extrato-saldo-atual").textContent = "—";
        document.getElementById("tabela-extrato-completo").innerHTML = "";
        document.getElementById("extrato-status").textContent = "";
        atualizarControlesExtrato();
        document.getElementById("toast-container")?.replaceChildren();
        abrir(false, entrar);
        document.getElementById("form-login").reset();
        mostrarToast("Sessão finalizada com segurança.", "info");
    });
}

function alternarParaApp(ehAdmin) {
    perfilAdmin = ehAdmin;
    document.getElementById("tela-auth").hidden = true;
    document.getElementById("tela-inicio").hidden = true;
    document.getElementById("tela-app").style.display = "flex";

    const adminGroup = document.getElementById("admin-nav-group");
    const userBadge = document.getElementById("user-badge");

    document.getElementById("user-avatar").textContent = ehAdmin ? "A" : "C";

    if (ehAdmin) {
        adminGroup.style.display = "block";
        userBadge.textContent = "ADMINISTRADOR";
        userBadge.classList.add("admin");
        document.getElementById("user-nome").textContent = "Administrador";
        document.getElementById("user-detalhe").textContent = "Módulo de Gestão";

        ativarSecao("secao-admin-contas", "Gestão de Contas");
    } else {
        adminGroup.style.display = "none";
        userBadge.textContent = "CLIENTE";
        userBadge.classList.remove("admin");

        ativarSecao("secao-dashboard", "Visão Geral");
        carregarDadosContaCliente();
    }
}

/* ==========================================================================
   2. NAVEGAÇÃO DA SIDEBAR & ATALHOS RÁPIDOS
   ========================================================================== */

function configurarNavegacaoSidebar() {
    const botaoMenu = document.getElementById("btn-menu");
    const menu = document.getElementById("menu-bancario");
    const definirMenuAberto = aberto => {
        botaoMenu.setAttribute("aria-expanded", String(aberto));
        menu.classList.toggle("aberto", aberto);
    };
    botaoMenu.addEventListener("click", () => {
        definirMenuAberto(botaoMenu.getAttribute("aria-expanded") !== "true");
    });
    document.querySelector(".sidebar").addEventListener("keydown", evento => {
        if (evento.key === "Escape" && botaoMenu.offsetWidth && menu.classList.contains("aberto")) {
            definirMenuAberto(false);
            botaoMenu.focus();
        }
    });
    document.getElementById("btn-logout").addEventListener("click", () => definirMenuAberto(false));

    const navItems = document.querySelectorAll(".sidebar-nav .nav-item");

    navItems.forEach(item => {
        item.addEventListener("click", () => {
            const secaoId = item.getAttribute("data-secao");
            const titulo = item.querySelector(".nav-icon + span")?.textContent || item.textContent.trim();
            definirMenuAberto(false);
            ativarSecao(secaoId, titulo, true);
        });
    });

    document.getElementById("btn-ir-extrato")?.addEventListener("click", () => {
        ativarSecao("secao-extrato", "Extrato", true);
    });

    document.getElementById("btn-atualizar-extrato")?.addEventListener("click", () => {
        carregarExtratoCompleto();
    });
    document.getElementById("btn-extrato-anterior").addEventListener("click", () => {
        if (paginaExtrato > 0) carregarExtratoCompleto({ pagina: paginaExtrato - 1 });
    });
    document.getElementById("btn-extrato-proxima").addEventListener("click", () => {
        if (paginaExtrato + 1 < totalPaginasExtrato) carregarExtratoCompleto({ pagina: paginaExtrato + 1 });
    });

    document.getElementById("btn-atualizar-admin").addEventListener("click", () => {
        carregarContasAdmin();
    });
    document.getElementById("btn-admin-anterior").addEventListener("click", () => {
        if (carteiraAdmin?.pagina > 0) carregarContasAdmin(carteiraAdmin.pagina - 1);
    });
    document.getElementById("btn-admin-proxima").addEventListener("click", () => {
        if (carteiraAdmin && carteiraAdmin.pagina + 1 < carteiraAdmin.totalDePaginas) {
            carregarContasAdmin(carteiraAdmin.pagina + 1);
        }
    });
    document.getElementById("tabela-admin-contas").addEventListener("click", evento => {
        const botao = evento.target.closest(".btn-remover");
        if (!botao || !carteiraAdmin || carteiraAdmin.ocupada) return;

        const { cpf } = botao.dataset;
        if (confirm(`Confirma o encerramento da conta do CPF ${formatarCpf(cpf)}?`)) {
            carregarContasAdmin(carteiraAdmin.pagina, cpf);
        }
    });
}

function configurarAtalhosDashboard() {
    document.getElementById("atalho-pix")?.addEventListener("click", () => {
        ativarSecao("secao-transferir", "Transferência Pix", true);
    });
    document.getElementById("atalho-saque")?.addEventListener("click", () => {
        ativarSecao("secao-saque", "Saque em Conta", true);
    });
    document.getElementById("atalho-deposito")?.addEventListener("click", () => {
        ativarSecao("secao-deposito", "Depósito em Conta", true);
    });
}

function ativarSecao(secaoId, titulo, moverFoco = false) {
    document.querySelectorAll(".sidebar-nav .nav-item").forEach(btn => {
        const ativo = btn.getAttribute("data-secao") === secaoId;
        btn.classList.toggle("ativo", ativo);
        if (ativo) btn.setAttribute("aria-current", "page");
        else btn.removeAttribute("aria-current");
    });

    document.querySelectorAll(".secao-conteudo").forEach(secao => {
        secao.classList.remove("ativo");
    });

    const alvo = document.getElementById(secaoId);
    if (alvo) {
        alvo.classList.add("ativo");
    }

    if (titulo) {
        const tituloPagina = document.getElementById("topbar-titulo");
        tituloPagina.textContent = titulo;
        if (moverFoco) tituloPagina.focus();
    }

    if (secaoId !== "secao-admin-contas") fecharCarteiraAdmin();
    if (secaoId !== "secao-extrato") fecharExtrato();

    if (secaoId === "secao-extrato" && !perfilAdmin) {
        carregarExtratoCompleto({ pagina: 0, manterHistorico: false });
    } else if (secaoId === "secao-admin-contas" && perfilAdmin) {
        carteiraAdmin ??= {
            controller: new AbortController(),
            pagina: 0,
            totalDePaginas: 0,
            carregada: false,
            ocupada: false
        };
        carregarContasAdmin(0);
    }
}

/* ==========================================================================
   3. CONSULTA AUTOMÁTICA DE CEP (VIACEP)
   ========================================================================== */

function configurarConsultaCep() {
    const inputCep = document.getElementById("cad-cep");
    const preview = document.getElementById("preview-cep");

    inputCep.addEventListener("blur", async () => {
        const cepLimpo = inputCep.value.replace(/\D/g, "");
        if (cepLimpo.length !== 8) {
            preview.textContent = "";
            return;
        }

        preview.textContent = "Consultando base de endereços...";
        try {
            const resp = await fetch(`https://viacep.com.br/ws/${cepLimpo}/json/`);
            const dados = await resp.json();
            if (dados.erro) {
                preview.textContent = "CEP não localizado.";
                preview.style.color = "var(--danger)";
            } else {
                preview.textContent = `${dados.logradouro || "Logradouro"}, ${dados.bairro || ""} - ${dados.localidade}/${dados.uf}`;
                preview.style.color = "var(--text-secondary)";
            }
        } catch {
            preview.textContent = "";
        }
    });
}

/* ==========================================================================
   4. FORMULÁRIOS & REQUISIÇÕES
   ========================================================================== */

function confirmarOperacao(titulo, resumo) {
    const dialogo = document.getElementById("confirmacao-operacao");
    const campo = document.getElementById("confirmacao-senha");
    if (dialogo.open) return Promise.resolve(null);

    document.getElementById("confirmacao-titulo").textContent = titulo;
    document.getElementById("confirmacao-resumo").textContent = resumo;
    dialogo.returnValue = "cancelar";
    campo.value = "";

    return new Promise(resolve => {
        dialogo.addEventListener("close", () => {
            const senha = dialogo.returnValue === "confirmar" ? campo.value : null;
            campo.value = "";
            resolve(senha);
        }, { once: true });
        dialogo.showModal();
    });
}

function configurarFormularios() {
    document.getElementById("confirmacao-cancelar").addEventListener("click", () => {
        document.getElementById("confirmacao-operacao").close("cancelar");
    });

    // 4.1 Login
    document.getElementById("form-login").addEventListener("submit", async (e) => {
        e.preventDefault();
        const usuario = document.getElementById("login-usuario").value.trim();
        const senha = document.getElementById("login-senha").value;

        consultaLogin?.abort();
        const consulta = new AbortController();
        consultaLogin = consulta;

        try {
            definirCredenciais(usuario, senha);

            if (usuario.toLowerCase() === "admin") {
                await apiFetch("/contas?pagina=0&tamanho=1", { signal: consulta.signal });
                mostrarToast("Autenticação de administrador realizada com sucesso.", "sucesso", "Acesso Autorizado");
                alternarParaApp(true);
            } else {
                const conta = await apiFetch("/contas/me", { signal: consulta.signal });
                dadosContaAtual = conta;
                mostrarToast(`Bem-vindo, ${conta.titular}.`, "sucesso", "Acesso Concedido");
                alternarParaApp(false);
            }
        } catch (erro) {
            if (!consulta.signal.aborted) mostrarToast(erro.message, "erro", "Falha de Autenticação");
        } finally {
            if (consultaLogin === consulta) consultaLogin = null;
        }
    });

    // 4.2 Cadastro de Conta
    document.getElementById("form-cadastro").addEventListener("submit", async (e) => {
        e.preventDefault();

        const titular = document.getElementById("cad-titular").value.trim();
        const cpf = document.getElementById("cad-cpf").value.replace(/\D/g, "");
        const email = document.getElementById("cad-email").value.trim();
        const cep = document.getElementById("cad-cep").value.replace(/\D/g, "");
        const tipo = document.getElementById("cad-tipo").value;
        const saldoInicial = parseFloat(document.getElementById("cad-saldo").value);
        const senha = document.getElementById("cad-senha").value;

        try {
            const payload = {
                titular,
                cpf,
                email,
                cep,
                tipo,
                saldoInicial,
                senha
            };

            await apiFetch("/contas", {
                method: "POST",
                body: JSON.stringify(payload)
            });

            mostrarToast("Conta criada com sucesso. Efetue o acesso.", "sucesso", "Abertura Concluída");
            document.getElementById("form-cadastro").reset();
            document.getElementById("preview-cep").textContent = "";

            document.getElementById("tab-login").click();
            document.getElementById("login-usuario").value = cpf;
            document.getElementById("login-senha").focus();
        } catch (erro) {
            mostrarToast(erro.message, "erro", "Não foi possível abrir a conta");
        }
    });

    // 4.3 Transferência
    document.getElementById("form-transferir").addEventListener("submit", async (e) => {
        e.preventDefault();
        const cpfDestino = document.getElementById("transf-cpf-destino").value.replace(/\D/g, "");
        const valor = parseFloat(document.getElementById("transf-valor").value);
        const senha = await confirmarOperacao(
            "Confirmar transferência", `${formatarMoeda(valor)} para o CPF ${formatarCpf(cpfDestino)}`);
        if (senha === null) return;

        try {
            const contaAtualizada = await apiFetch("/transferencias", {
                method: "POST",
                body: JSON.stringify({ cpfDestino, valor, senha })
            });

            mostrarToast(`Transferência de ${formatarMoeda(valor)} efetuada.`, "sucesso", "Ordem Processada");
            document.getElementById("form-transferir").reset();
            dadosContaAtual = { ...dadosContaAtual, ...contaAtualizada };
            atualizarCardsDashboard(dadosContaAtual);
            ativarSecao("secao-dashboard", "Visão Geral");
        } catch (erro) {
            mostrarToast(erro.message, "erro", "Erro na Transferência");
        }
    });

    // 4.4 Depósito
    document.getElementById("form-deposito").addEventListener("submit", async (e) => {
        e.preventDefault();
        const valor = parseFloat(document.getElementById("deposito-valor").value);

        try {
            const contaAtualizada = await apiFetch("/contas/me/depositos", {
                method: "POST",
                body: JSON.stringify({ valor })
            });

            mostrarToast(`Depósito de ${formatarMoeda(valor)} creditado em conta.`, "sucesso", "Crédito Efetuado");
            document.getElementById("form-deposito").reset();
            dadosContaAtual = { ...dadosContaAtual, ...contaAtualizada };
            atualizarCardsDashboard(dadosContaAtual);
            ativarSecao("secao-dashboard", "Visão Geral");
        } catch (erro) {
            mostrarToast(erro.message, "erro", "Falha no Depósito");
        }
    });

    // 4.5 Saque
    document.getElementById("form-saque").addEventListener("submit", async (e) => {
        e.preventDefault();
        const valor = parseFloat(document.getElementById("saque-valor").value);
        const senha = await confirmarOperacao("Confirmar saque", formatarMoeda(valor));
        if (senha === null) return;

        try {
            const contaAtualizada = await apiFetch("/contas/me/saques", {
                method: "POST",
                body: JSON.stringify({ valor, senha })
            });

            mostrarToast(`Saque de ${formatarMoeda(valor)} liquidado.`, "sucesso", "Saque Concluído");
            document.getElementById("form-saque").reset();
            dadosContaAtual = { ...dadosContaAtual, ...contaAtualizada };
            atualizarCardsDashboard(dadosContaAtual);
            ativarSecao("secao-dashboard", "Visão Geral");
        } catch (erro) {
            mostrarToast(erro.message, "erro", "Falha no Saque");
        }
    });
}

/* ==========================================================================
   5. CARREGAMENTO DE DADOS: CLIENTE
   ========================================================================== */

async function carregarDadosContaCliente() {
    consultaDashboard?.abort();
    const consulta = new AbortController();
    consultaDashboard = consulta;
    const { signal } = consulta;

    try {
        const conta = await apiFetch("/contas/me", { signal });
        if (signal.aborted) return;
        dadosContaAtual = conta;
        atualizarCardsDashboard(conta);

        const extrato = await apiFetch("/contas/me/extrato?limite=3", { signal });
        if (signal.aborted) return;
        if (extrato.endereco) {
            dadosContaAtual.endereco = extrato.endereco;
            atualizarEnderecoDashboard(extrato.endereco);
        }
        renderizarTabelaUltimasMovimentacoes(extrato.transacoes || []);
    } catch (erro) {
        if (!signal.aborted) {
            mostrarToast(erro.message, "erro", "Erro ao carregar dados da conta");
        }
    } finally {
        if (consultaDashboard === consulta) {
            consultaDashboard = null;
        }
    }
}

function nomeLegivelTipoConta(tipo) {
    if (tipo === "INVESTIMENTO") return "Conta Investimento";
    if (tipo === "POUPANCA") return "Conta Poupança";
    return "Conta Corrente";
}

function atualizarCardsDashboard(conta) {
    const cpf = formatarCpf(conta?.cpf);
    document.getElementById("user-nome").textContent = conta?.titular ?? "Carregando…";
    document.getElementById("user-detalhe").textContent = cpf ? `CPF: ${cpf}` : "";
    document.getElementById("card-saldo").textContent = conta ? formatarMoeda(conta.saldo) : "—";
    document.getElementById("card-tipo-conta").textContent = conta ? nomeLegivelTipoConta(conta.tipo) : "—";
    document.getElementById("card-cpf-titular").textContent = cpf || "—";

    atualizarEnderecoDashboard(conta?.endereco);
}

function atualizarEnderecoDashboard(endereco) {
    const elRua = document.getElementById("card-endereco-rua");
    const elCidade = document.getElementById("card-endereco-cidade");

    if (endereco && (endereco.logradouro || endereco.cidade || endereco.cep)) {
        elRua.textContent = `${endereco.logradouro || "Logradouro"}, ${endereco.bairro || ""}`;
        elCidade.textContent = `${endereco.cidade || ""} / ${endereco.estado || ""} • CEP ${formatarCep(endereco.cep)}`;
    } else {
        elRua.textContent = "Endereço não cadastrado";
        elCidade.textContent = "";
    }
}

function ehLancamentoDeEntrada(tipo) {
    return tipo === "ABERTURA_CONTA" || tipo === "DEPOSITO" || tipo === "TRANSFERENCIA_RECEBIDA";
}

function renderizarLinhaMovimentacao(transacao) {
    const entrada = ehLancamentoDeEntrada(transacao.tipo);
    const data = formatarData(transacao.dataHora || transacao.momento);
    return `
        <tr data-tipo="${transacao.tipo}">
            <td>
                <span class="movimentacao-descricao">${transacao.descricao || transacao.detalhes || "Lançamento em conta"}</span>
                <span class="movimentacao-direcao">${entrada ? "Entrada" : "Saída"}</span>
                <span class="movimentacao-data-compacta">${data}</span>
            </td>
            <td class="movimentacao-data">${data}</td>
            <td class="${entrada ? 'valor-positivo' : 'valor-negativo'}">
                ${entrada ? "+" : "-"} ${formatarMoeda(Math.abs(transacao.valor))}
            </td>
        </tr>
    `;
}

function renderizarTabelaUltimasMovimentacoes(transacoes) {
    const tbody = document.getElementById("tabela-ultimas-movimentacoes");
    if (!tbody) return;

    if (!transacoes || transacoes.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="3" class="movimentacoes-vazio">Nenhum lançamento recente registrado.</td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = [...transacoes].reverse().slice(0, 3).map(renderizarLinhaMovimentacao).join("");
}

function fecharExtrato() {
    consultaExtrato?.abort();
    consultaExtrato = null;
    paginaExtrato = 0;
    totalPaginasExtrato = 0;
}

function atualizarControlesExtrato() {
    const carregando = consultaExtrato !== null;
    const indicador = document.getElementById("extrato-pagina");
    const rotulo = totalPaginasExtrato > 0 ? `Página ${paginaExtrato + 1} de ${totalPaginasExtrato}` : "";
    if (indicador.textContent !== rotulo) indicador.textContent = rotulo;
    document.getElementById("btn-extrato-anterior").disabled = carregando || paginaExtrato === 0;
    document.getElementById("btn-extrato-proxima").disabled = carregando || paginaExtrato + 1 >= totalPaginasExtrato;
    document.getElementById("btn-atualizar-extrato").setAttribute("aria-disabled", String(carregando));
}

async function carregarExtratoCompleto({ pagina = paginaExtrato, manterHistorico = true } = {}) {
    if (consultaExtrato) return;

    const tbody = document.getElementById("tabela-extrato-completo");
    const saldo = document.getElementById("extrato-saldo-atual");
    const status = document.getElementById("extrato-status");
    const consulta = new AbortController();
    consultaExtrato = consulta;
    status.setAttribute("data-estado", "carregando");
    status.textContent = "Atualizando extrato…";
    if (!manterHistorico) {
        paginaExtrato = 0;
        totalPaginasExtrato = 0;
        saldo.textContent = "—";
        tbody.innerHTML = "";
    }

    atualizarControlesExtrato();
    try {
        const extrato = await apiFetch(`/contas/me/extrato?pagina=${pagina}&tamanho=20`, { signal: consulta.signal });
        if (consulta.signal.aborted) return;
        saldo.textContent = formatarMoeda(extrato.saldo);

        if (extrato.endereco && (!dadosContaAtual || !dadosContaAtual.endereco)) {
            if (dadosContaAtual) dadosContaAtual.endereco = extrato.endereco;
            atualizarEnderecoDashboard(extrato.endereco);
        }

        const transacoes = extrato.transacoes || [];
        tbody.innerHTML = transacoes.length
            ? transacoes.map(renderizarLinhaMovimentacao).join("")
            : '<tr><td colspan="3" class="movimentacoes-vazio">Nenhum lançamento encontrado para esta conta.</td></tr>';
        paginaExtrato = extrato.pagina;
        totalPaginasExtrato = extrato.totalDePaginas;
        status.textContent = "Extrato atualizado.";
        status.setAttribute("data-estado", "pronto");
    } catch (erro) {
        if (!consulta.signal.aborted) {
            status.textContent = erro.message;
            status.setAttribute("data-estado", "erro");
        }
    } finally {
        if (consultaExtrato === consulta) {
            consultaExtrato = null;
            atualizarControlesExtrato();
        }
    }
}

/* ==========================================================================
   6. CARREGAMENTO DE DADOS: ADMINISTRADOR
   ========================================================================== */

function fecharCarteiraAdmin() {
    carteiraAdmin?.controller.abort();
    carteiraAdmin = null;
}

function atualizarControlesCarteira(carteira, tbody) {
    const { pagina, totalDePaginas, ocupada } = carteira;
    document.getElementById("admin-pagina").textContent = totalDePaginas > 0
        ? `Página ${pagina + 1} de ${totalDePaginas}`
        : "";
    document.getElementById("btn-admin-anterior").disabled = ocupada || pagina <= 0;
    document.getElementById("btn-admin-proxima").disabled = ocupada || pagina + 1 >= totalDePaginas;
    document.getElementById("btn-atualizar-admin").disabled = ocupada;
    tbody.setAttribute("aria-busy", String(ocupada));
    tbody.querySelectorAll(".btn-remover").forEach(botao => {
        botao.disabled = ocupada;
    });
}

function buscarPaginaCarteira(pagina, signal) {
    return apiFetch(`/contas?pagina=${pagina}&tamanho=50`, { signal });
}

function criarLinhaContaAdmin(conta) {
    const linha = document.createElement("tr");
    const titular = document.createElement("strong");
    titular.textContent = conta.titular;
    linha.insertCell().append(titular);
    linha.insertCell().textContent = formatarCpf(conta.cpf);

    const tipo = document.createElement("span");
    tipo.className = "tag-tipo";
    tipo.textContent = conta.tipo;
    linha.insertCell().append(tipo);

    const saldo = linha.insertCell();
    saldo.className = "saldo-admin";
    saldo.textContent = formatarMoeda(conta.saldo);

    const encerrar = document.createElement("button");
    encerrar.type = "button";
    encerrar.className = "btn btn-danger btn-sm btn-remover";
    encerrar.dataset.cpf = conta.cpf;
    encerrar.textContent = "Encerrar";

    const operacoes = linha.insertCell();
    operacoes.style.textAlign = "center";
    operacoes.append(encerrar);
    return linha;
}

async function carregarContasAdmin(pagina = carteiraAdmin?.pagina, cpfParaEncerrar) {
    const carteira = carteiraAdmin;
    if (!carteira || carteira.ocupada) return;

    const tbody = document.getElementById("tabela-admin-contas");
    const { signal } = carteira.controller;
    carteira.ocupada = true;
    if (!carteira.carregada) {
        tbody.innerHTML = '<tr><td colspan="5" class="movimentacoes-vazio">Consultando carteira...</td></tr>';
    }
    atualizarControlesCarteira(carteira, tbody);

    let tituloErro = "Erro no Módulo de Gestão";
    try {
        if (cpfParaEncerrar) {
            tituloErro = "Não foi possível encerrar a conta";
            await apiFetch(`/contas/admin/${cpfParaEncerrar}`, { method: "DELETE", signal });
            if (signal.aborted) return;
            mostrarToast("Conta encerrada com sucesso.", "sucesso");
            tituloErro = "Erro no Módulo de Gestão";
        }

        let resposta = await buscarPaginaCarteira(pagina, signal);
        if (resposta.itens.length === 0 && resposta.pagina > 0 && resposta.pagina >= resposta.totalDePaginas) {
            resposta = await buscarPaginaCarteira(Math.max(0, resposta.totalDePaginas - 1), signal);
        }
        if (signal.aborted) return;

        const contas = resposta.itens;
        if (contas.length) {
            tbody.replaceChildren(...contas.map(criarLinhaContaAdmin));
        } else {
            tbody.innerHTML = '<tr><td colspan="5" class="movimentacoes-vazio">Nenhuma conta localizada na base.</td></tr>';
        }
        carteira.pagina = resposta.pagina;
        carteira.totalDePaginas = resposta.totalDePaginas;
        carteira.carregada = true;
    } catch (erro) {
        if (signal.aborted) return;
        if (!carteira.carregada) {
            tbody.innerHTML = '<tr><td colspan="5" class="movimentacoes-vazio">Não foi possível carregar a carteira.</td></tr>';
        }
        mostrarToast(erro.message, "erro", tituloErro);
    } finally {
        if (!signal.aborted) {
            carteira.ocupada = false;
            atualizarControlesCarteira(carteira, tbody);
        }
    }
}
