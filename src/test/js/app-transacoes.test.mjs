import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { test } from "node:test";

const appUrl = new URL("../../main/resources/static/js/app.js", import.meta.url);
const codigoApp = await readFile(appUrl, "utf8");
// Carrega o módulo de produção e expõe os pontos de entrada das telas ao teste.
const moduloApp = codigoApp.replace(/from "(\.\/[^"]+)"/g,
    (_, caminho) => `from "${new URL(caminho, appUrl).href}"`)
    + "\nexport { alternarParaApp, ativarSecao, configurarNavegacaoSidebar, carregarDadosContaCliente, carregarExtratoCompleto, configurarNavegacaoAuth, configurarFormularios, dadosContaAtual, estaAutenticado };";

async function prepararApp(t, requisitar, aoMostrarToast) {
    const elementos = new Map();
    t.mock.method(globalThis, "fetch", requisitar);
    function criarElemento() {
        const atributos = new Map();
        const eventos = new Map();
        return {
            style: {},
            dataset: {},
            children: [],
            className: "",
            classList: { add() {}, remove() {} },
            append(...filhos) { this.children.push(...filhos); },
            replaceChildren(...filhos) { this.children = filhos; },
            insertCell() {
                const celula = criarElemento();
                this.append(celula);
                return celula;
            },
            closest(seletor) { return this.className.split(" ").includes(seletor.slice(1)) ? this : null; },
            querySelectorAll() { return []; },
            addEventListener: (evento, callback) => eventos.set(evento, callback),
            disparar: (evento, dados = {}) => eventos.get(evento)({ preventDefault() {}, ...dados }),
            reset() {},
            focus() { this.recebeuFoco = true; },
            showModal() { this.open = true; },
            close(valor = this.returnValue) {
                this.open = false;
                this.returnValue = valor;
                this.disparar("close");
            },
            querySelector() { return criarElemento(); },
            setAttribute: (nome, valor) => atributos.set(nome, valor),
            getAttribute: nome => atributos.get(nome)
        };
    }
    const documento = {
        createElement: criarElemento,
        addEventListener() {},
        querySelectorAll() { return []; },
        querySelector() { return this.getElementById("sidebar"); },
        getElementById(id) {
            if (id === "toast-container") {
                assert.ok(aoMostrarToast, "Erro inesperado ao carregar a tela");
                const container = aoMostrarToast();
                return container?.appendChild ? container : null;
            }
            if (!elementos.has(id)) {
                elementos.set(id, criarElemento());
            }
            return elementos.get(id);
        }
    };
    const documentOriginal = Object.getOwnPropertyDescriptor(globalThis, "document");
    Object.defineProperty(globalThis, "document", { configurable: true, value: documento });
    t.after(() => {
        if (documentOriginal) Object.defineProperty(globalThis, "document", documentOriginal);
        else delete globalThis.document;
    });
    const app = await import(`data:text/javascript;base64,${Buffer.from(moduloApp).toString("base64")}`);
    return { app, elementos, elemento: id => documento.getElementById(id) };
}

async function prepararTelas(t, transacoes) {
    const conta = { cpf: "12345678909", titular: "Cliente Teste", tipo: "CORRENTE", saldo: 100 };
    const extrato = { ...conta, endereco: null, detalhes: null, transacoes };
    const extratoPaginado = () => ({
        ...extrato,
        transacoes: [...extrato.transacoes].reverse(),
        pagina: 0,
        totalDePaginas: extrato.transacoes.length ? 1 : 0
    });
    const respostas = new Map([
        ["/contas/me", conta],
        ["/contas/me/extrato?limite=3", { ...extrato, transacoes: transacoes.slice(-3) }]
    ]);
    const requisicoes = [];
    const { app, elementos } = await prepararApp(t, async caminho => {
        requisicoes.push(caminho);
        if (caminho === "/contas/me/extrato?pagina=0&tamanho=20") return Response.json(extratoPaginado());
        assert.ok(respostas.has(caminho), `Rota inesperada: ${caminho}`);
        return Response.json(respostas.get(caminho));
    });
    await app.carregarDadosContaCliente();
    return { app, extrato, elementos, requisicoes };
}

function lancamento(tipo, descricao, dia = 1) {
    return { tipo, descricao, valor: 100, dataHora: `2026-12-0${dia}T10:00:00` };
}

const casos = [
    ["ABERTURA_CONTA", "Saldo Inicial", "+", "valor-positivo"],
    ["DEPOSITO", "Depósito", "+", "valor-positivo"],
    ["TRANSFERENCIA_RECEBIDA", "Transf. Recebida", "+", "valor-positivo"],
    ["SAQUE", "Saque", "-", "valor-negativo"],
    ["TRANSFERENCIA_ENVIADA", "Transf. Enviada", "-", "valor-negativo"],
    ["TAXA_SAQUE", "Taxa de saque", "-", "valor-negativo"],
    ["TAXA_MANUTENCAO", "Taxa de manutenção", "-", "valor-negativo"]
];

for (const [tipo, descricao, sinal, classe] of casos) {
    for (const tabela of ["tabela-ultimas-movimentacoes", "tabela-extrato-completo"]) {
        test(`${tipo} de R$ 100 em ${tabela}`, async t => {
            const { app, elementos } = await prepararTelas(t, [lancamento(tipo, descricao)]);
            await app.carregarExtratoCompleto();
            const html = elementos.get(tabela).innerHTML;
            const valor = html.match(/class="(valor-[^"]+)">\s*([^<]+)<\/td>/);
            assert.deepEqual(
                [valor?.[1], valor?.[2].trim().replace(/\s+/g, " ")],
                [classe, `${sinal} R$ 100,00`]
            );
            const rotulo = html.match(/class="movimentacao-direcao">([^<]+)</);
            assert.equal(rotulo?.[1], sinal === "+" ? "Entrada" : "Saída");
        });
    }
}

for (const saldo of [200, 0]) {
    test(`Extrato atualiza o saldo de R$ 100 para R$ ${saldo}`, async t => {
        const { app, extrato, elementos } = await prepararTelas(t, []);
        await app.carregarExtratoCompleto();
        const saldoExibido = elementos.get("extrato-saldo-atual");
        assert.equal(saldoExibido.textContent.replace(/\s+/g, " "), "R$ 100,00");
        extrato.saldo = saldo;
        if (saldo === 200) {
            extrato.transacoes.push(lancamento("TRANSFERENCIA_RECEBIDA", "Transf. Recebida"));
        }
        await app.carregarExtratoCompleto();
        assert.equal(saldoExibido.textContent.replace(/\s+/g, " "), `R$ ${saldo},00`);
        if (saldo === 200) {
            assert.match(elementos.get("tabela-extrato-completo").innerHTML,
                /TRANSFERENCIA_RECEBIDA[\s\S]*valor-positivo">\s*\+ R\$\s100,00/);
        }
    });
}

test("tabelas mantêm a ordem mais recente primeiro e a Visão Geral mostra três lançamentos", async t => {
    const transacoes = casos.slice(0, 4).map(([tipo, descricao], indice) =>
        lancamento(tipo, descricao, indice + 1));
    const { app, elementos, requisicoes } = await prepararTelas(t, transacoes);
    await app.carregarExtratoCompleto();
    assert.deepEqual(requisicoes, ["/contas/me", "/contas/me/extrato?limite=3", "/contas/me/extrato?pagina=0&tamanho=20"]);
    const tiposExibidos = id => Array.from(
        elementos.get(id).innerHTML.matchAll(/data-tipo="([^"]+)"/g), resultado => resultado[1]);
    const esperados = ["SAQUE", "TRANSFERENCIA_RECEBIDA", "DEPOSITO", "ABERTURA_CONTA"];
    assert.deepEqual(tiposExibidos("tabela-extrato-completo"), esperados);
    assert.deepEqual(tiposExibidos("tabela-ultimas-movimentacoes"), esperados.slice(0, 3));
});

async function prepararTrocaDeConta(t) {
    const a = { cpf: "00000000001", titular: "Conta A", tipo: "CORRENTE", saldo: 100 };
    const b = { cpf: "00000000002", titular: "Conta B", tipo: "POUPANCA", saldo: 200 };
    const extrato = conta => ({
        ...conta,
        endereco: { logradouro: `Rua ${conta.titular}`, bairro: "Centro" },
        transacoes: [lancamento("DEPOSITO", `Depósito ${conta.titular}`)]
    });
    const pendencias = new Map();
    let toasts = 0;
    const { app, elemento } = await prepararApp(t, async (caminho, opcoes) => {
        const cpf = atob(opcoes.headers.Authorization.slice(6)).split(":")[0];
        const chave = `${cpf} ${caminho}`;
        const pendencia = pendencias.get(chave);
        if (pendencia) {
            pendencias.delete(chave);
            pendencia.iniciar();
            return pendencia.resposta;
        }
        const conta = cpf === a.cpf ? a : b;
        if (caminho === "/contas/me") return Response.json(conta);
        const dadosExtrato = extrato(conta);
        return Response.json(caminho.includes("?pagina=")
            ? { ...dadosExtrato, pagina: 0, totalDePaginas: 1 }
            : dadosExtrato);
    }, () => toasts++);
    app.configurarNavegacaoAuth();
    app.configurarFormularios();
    return {
        a, b, extrato, app, elemento, totalToasts: () => toasts,
        sair: () => elemento("btn-logout").disparar("click"),
        entrar(conta) {
            elemento("login-usuario").value = conta.cpf;
            elemento("login-senha").value = "teste";
            return elemento("form-login").disparar("submit");
        },
        adiar(conta, caminho) {
            const inicio = Promise.withResolvers();
            const resposta = Promise.withResolvers();
            pendencias.set(`${conta.cpf} ${caminho}`, {
                iniciar: inicio.resolve, resposta: resposta.promise
            });
            return { iniciou: inicio.promise, responder: resposta.resolve };
        }
    };
}

const concluirAtualizacoes = () => new Promise(resolve => setImmediate(resolve));

for (const caminho of ["/contas/me", "/contas/me/extrato?limite=3"]) {
    test(`Visão Geral ignora resposta antiga de ${caminho} após logout e login de B`, async t => {
        const { a, b, app, extrato, elemento, entrar, sair, adiar } = await prepararTrocaDeConta(t);
        if (caminho === "/contas/me") await entrar(a);
        const antiga = adiar(a, caminho);
        const carregarA = caminho === "/contas/me" ? app.carregarDadosContaCliente() : entrar(a);
        await antiga.iniciou;
        sair();
        await entrar(b);
        await concluirAtualizacoes();
        assert.match(elemento("tabela-ultimas-movimentacoes").innerHTML, /Depósito Conta B/);
        antiga.responder(Response.json(caminho === "/contas/me" ? a : extrato(a)));
        await carregarA;
        await concluirAtualizacoes();
        assert.equal(elemento("user-nome").textContent, b.titular);
        assert.equal(elemento("card-saldo").textContent.replace(/\s+/g, " "), "R$ 200,00");
        assert.match(elemento("card-endereco-rua").textContent, /Rua Conta B/);
        assert.match(elemento("tabela-ultimas-movimentacoes").innerHTML, /Depósito Conta B/);
        assert.equal(app.dadosContaAtual.cpf, b.cpf);
    });
}

test("Visão Geral limpa dados de A enquanto o extrato de B demora ou falha", async t => {
    const { a, b, elemento, entrar, sair, adiar } = await prepararTrocaDeConta(t);
    await entrar(a);
    await concluirAtualizacoes();
    assert.match(elemento("tabela-ultimas-movimentacoes").innerHTML, /Depósito Conta A/);
    sair();
    const pendente = adiar(b, "/contas/me/extrato?limite=3");
    await entrar(b);
    await pendente.iniciou;
    const verificar = () => {
        assert.doesNotMatch(elemento("card-endereco-rua").textContent, /Conta A/);
        assert.doesNotMatch(elemento("tabela-ultimas-movimentacoes").innerHTML, /Conta A/);
    };
    try {
        verificar();
    } finally {
        pendente.responder(Response.json({ detail: "Falha simulada" }, { status: 503 }));
        await concluirAtualizacoes();
    }
    verificar();
});

test("Visão Geral descarta erro de carregamento substituído sem mostrar toast", async t => {
    const { a, app, entrar, adiar, totalToasts } = await prepararTrocaDeConta(t);
    await entrar(a);
    await concluirAtualizacoes();
    const antiga = adiar(a, "/contas/me");
    const carregarA = app.carregarDadosContaCliente();
    await antiga.iniciou;
    await app.carregarDadosContaCliente();
    const antes = totalToasts();
    antiga.responder(Response.json({ detail: "Falha simulada" }, { status: 503 }));
    await carregarA;
    assert.equal(totalToasts(), antes);
});

test("Uma resposta 401 da Visão Geral de A não encerra a sessão de B", async t => {
    const { a, b, app, entrar, sair, adiar, totalToasts } = await prepararTrocaDeConta(t);
    const antiga = adiar(a, "/contas/me/extrato?limite=3");
    await entrar(a);
    await antiga.iniciou;
    sair();
    await entrar(b);
    await concluirAtualizacoes();
    const antes = totalToasts();
    antiga.responder(new Response(null, { status: 401 }));
    await concluirAtualizacoes();
    assert.equal(app.estaAutenticado(), true);
    assert.equal(totalToasts(), antes);
});

test("Extrato mantém a mensagem quando não há lançamentos", async t => {
    const { app, elementos } = await prepararTelas(t, []);
    await app.carregarExtratoCompleto();
    assert.match(elementos.get("tabela-extrato-completo").innerHTML,
        /Nenhum lançamento encontrado para esta conta\./);
});

test("Extrato anuncia a atualização e ignora novo acionamento até receber a resposta", async t => {
    const { app, extrato, elementos } = await prepararTelas(t, []);
    let responder;
    const resposta = new Promise(resolve => { responder = resolve; });
    const requisitar = t.mock.method(globalThis, "fetch", () => resposta);
    const primeiraConsulta = app.carregarExtratoCompleto();
    const botao = elementos.get("btn-atualizar-extrato");
    const status = elementos.get("extrato-status");
    try {
        assert.equal(botao?.getAttribute("aria-disabled"), "true");
        assert.equal(status?.textContent, "Atualizando extrato…");
        await app.carregarExtratoCompleto();
        assert.equal(requisitar.mock.callCount(), 1);
    } finally {
        responder(Response.json({ ...extrato, pagina: 0, totalDePaginas: 0 }));
        await primeiraConsulta;
    }
    assert.equal(botao.getAttribute("aria-disabled"), "false");
    assert.equal(status.textContent, "Extrato atualizado.");
});


test("Extrato navega, atualiza a página atual e preserva a lista quando a troca falha", async t => {
    const requisicoes = [];
    const rota = pagina => "/contas/me/extrato?pagina=" + pagina + "&tamanho=20";
    let falhar = false;
    const { app, elemento } = await prepararApp(t, async caminho => {
        requisicoes.push(caminho);
        if (falhar) return Response.json({ detail: "Falha simulada" }, { status: 503 });
        const pagina = caminho === rota(0) ? 0 : 1;
        assert.equal(caminho, rota(pagina));
        return Response.json({
            saldo: 0,
            pagina,
            totalDePaginas: 2,
            transacoes: pagina === 0
                ? [lancamento("DEPOSITO", "Mais recente"), lancamento("DEPOSITO", "Segundo")]
                : [lancamento("DEPOSITO", "Mais antigo")]
        });
    });
    app.configurarNavegacaoSidebar();
    await app.carregarExtratoCompleto();
    const anterior = elemento("btn-extrato-anterior");
    const proxima = elemento("btn-extrato-proxima");
    const indicador = elemento("extrato-pagina");
    const tabela = elemento("tabela-extrato-completo");

    assert.equal(anterior.disabled, true);
    assert.equal(proxima.disabled, false);
    assert.match(tabela.innerHTML, /Mais recente[\s\S]*Segundo/);
    proxima.disparar("click");
    proxima.disparar("click");
    await concluirAtualizacoes();
    assert.deepEqual(requisicoes, [rota(0), rota(1)]);
    assert.match(indicador.textContent, /2 de 2/);
    assert.equal(anterior.disabled, false);
    assert.equal(proxima.disabled, true);

    elemento("btn-atualizar-extrato").disparar("click");
    await concluirAtualizacoes();
    assert.equal(requisicoes.at(-1), rota(1));
    assert.match(tabela.innerHTML, /Mais antigo/);

    falhar = true;
    anterior.disparar("click");
    await concluirAtualizacoes();
    assert.match(indicador.textContent, /2 de 2/);
    assert.match(tabela.innerHTML, /Mais antigo/);
    assert.equal(elemento("extrato-status").textContent, "Falha simulada");
    falhar = false;

    anterior.disparar("click");
    await concluirAtualizacoes();
    assert.match(indicador.textContent, /1 de 2/);
    proxima.disparar("click");
    await concluirAtualizacoes();
    app.ativarSecao("secao-dashboard");
    app.ativarSecao("secao-extrato");
    await concluirAtualizacoes();
    assert.equal(requisicoes.at(-1), rota(0));
    assert.match(indicador.textContent, /1 de 2/);
});

test("Extrato ignora a página da sessão anterior após o logout", async t => {
    const { a, b, app, extrato, elemento, entrar, sair, adiar } = await prepararTrocaDeConta(t);
    await entrar(a);
    const antiga = adiar(a, "/contas/me/extrato?pagina=0&tamanho=20");
    app.ativarSecao("secao-extrato");
    await antiga.iniciou;

    sair();
    await entrar(b);
    app.ativarSecao("secao-extrato");
    await concluirAtualizacoes();
    antiga.responder(Response.json({ ...extrato(a), pagina: 0, totalDePaginas: 4 }));
    await concluirAtualizacoes();

    assert.match(elemento("tabela-extrato-completo").innerHTML, /Conta B/);
    assert.doesNotMatch(elemento("tabela-extrato-completo").innerHTML, /Conta A/);
    assert.match(elemento("extrato-pagina").textContent, /1 de 1/);
});

function respostaCarteira(contas, pagina) {
    return Response.json({
        itens: contas.slice(pagina * 50, (pagina + 1) * 50),
        pagina,
        tamanho: 50,
        total: contas.length,
        totalDePaginas: Math.ceil(contas.length / 50)
    });
}

function contasDaCarteira() {
    return Array.from({ length: 51 }, (_, indice) => ({
        cpf: String(indice + 1).padStart(11, "0"),
        titular: "Titular " + (indice + 1),
        tipo: "CORRENTE",
        saldo: 1000 - indice
    }));
}

test("Carteira navega entre duas páginas, bloqueia cliques duplicados e reabre na primeira", async t => {
    const contas = contasDaCarteira();
    const requisicoes = [];
    const segundaPagina = Promise.withResolvers();
    const rota = pagina => "/contas?pagina=" + pagina + "&tamanho=50";
    const { app, elemento } = await prepararApp(t, caminho => {
        requisicoes.push(caminho);
        if (caminho === rota(1)) return segundaPagina.promise.then(() => respostaCarteira(contas, 1));
        assert.equal(caminho, rota(0));
        return Promise.resolve(respostaCarteira(contas, 0));
    });
    app.configurarNavegacaoSidebar();
    app.alternarParaApp(true);
    await concluirAtualizacoes();

    const anterior = elemento("btn-admin-anterior");
    const proxima = elemento("btn-admin-proxima");
    const indicador = elemento("admin-pagina");
    const tbody = elemento("tabela-admin-contas");
    assert.deepEqual(requisicoes, [rota(0)]);
    assert.equal(indicador.textContent, "Página 1 de 2");
    assert.equal(anterior.disabled, true);
    assert.equal(proxima.disabled, false);
    assert.equal(tbody.children.length, 50);

    proxima.disparar("click");
    proxima.disparar("click");
    elemento("btn-atualizar-admin").disparar("click");
    assert.equal(anterior.disabled, true);
    assert.equal(proxima.disabled, true);
    assert.equal(titularDaLinha(tbody.children.at(-1)), "Titular 50");
    assert.deepEqual(requisicoes, [rota(0), rota(1)]);

    segundaPagina.resolve();
    await concluirAtualizacoes();
    assert.equal(indicador.textContent, "Página 2 de 2");
    assert.equal(anterior.disabled, false);
    assert.equal(proxima.disabled, true);
    assert.equal(titularDaLinha(tbody.children[0]), "Titular 51");
    assert.equal(tbody.children.length, 1);

    anterior.disparar("click");
    await concluirAtualizacoes();
    assert.equal(indicador.textContent, "Página 1 de 2");
    assert.deepEqual(requisicoes, [rota(0), rota(1), rota(0)]);

    proxima.disparar("click");
    await concluirAtualizacoes();
    app.ativarSecao("secao-dashboard");
    app.ativarSecao("secao-admin-contas");
    await concluirAtualizacoes();
    assert.equal(indicador.textContent, "Página 1 de 2");
    assert.deepEqual(requisicoes.slice(-2), [rota(1), rota(0)]);
});

test("Carteira mantém a página exibida quando a troca falha", async t => {
    const contas = contasDaCarteira();
    let erros = 0;
    const { app, elemento } = await prepararApp(t, async caminho => {
        if (caminho.includes("pagina=1")) {
            return Response.json({ detail: "Falha ao carregar a página" }, { status: 500 });
        }
        return respostaCarteira(contas, 0);
    }, () => erros++);
    app.ativarSecao("secao-dashboard");
    app.configurarNavegacaoSidebar();
    app.alternarParaApp(true);
    await concluirAtualizacoes();

    const tbody = elemento("tabela-admin-contas");
    const paginaAnterior = tbody.children;
    elemento("btn-admin-proxima").disparar("click");
    await concluirAtualizacoes();

    assert.equal(elemento("admin-pagina").textContent, "Página 1 de 2");
    assert.equal(tbody.children, paginaAnterior);
    assert.equal(elemento("btn-admin-anterior").disabled, true);
    assert.equal(elemento("btn-admin-proxima").disabled, false);
    assert.equal(erros, 1);
});

test("Carteira retorna à página anterior ao excluir o último item da última página", async t => {
    const contas = contasDaCarteira();
    const ultimoCpf = contas.at(-1).cpf;
    const requisicoes = [];
    const confirmOriginal = Object.getOwnPropertyDescriptor(globalThis, "confirm");
    Object.defineProperty(globalThis, "confirm", { configurable: true, value: () => true });
    t.after(() => {
        if (confirmOriginal) Object.defineProperty(globalThis, "confirm", confirmOriginal);
        else delete globalThis.confirm;
    });
    const { app, elemento } = await prepararApp(t, async (caminho, opcoes) => {
        requisicoes.push(caminho);
        if (opcoes.method === "DELETE") {
            assert.equal(caminho, "/contas/admin/" + ultimoCpf);
            contas.pop();
            return new Response(null, { status: 204 });
        }
        const pagina = Number(new URLSearchParams(caminho.split("?")[1]).get("pagina"));
        return respostaCarteira(contas, pagina);
    }, () => {});
    app.ativarSecao("secao-dashboard");
    app.configurarNavegacaoSidebar();
    app.alternarParaApp(true);
    await concluirAtualizacoes();
    elemento("btn-admin-proxima").disparar("click");
    await concluirAtualizacoes();

    const tbody = elemento("tabela-admin-contas");
    assert.equal(titularDaLinha(tbody.children[0]), "Titular 51");
    const botao = tbody.children[0].children[4].children[0];
    assert.equal(botao.dataset.cpf, ultimoCpf);
    tbody.disparar("click", { target: botao });
    await concluirAtualizacoes();

    assert.deepEqual(requisicoes.slice(-3), [
        "/contas/admin/" + ultimoCpf,
        "/contas?pagina=1&tamanho=50",
        "/contas?pagina=0&tamanho=50"
    ]);
    assert.equal(elemento("admin-pagina").textContent, "Página 1 de 1");
    assert.equal(elemento("btn-admin-anterior").disabled, true);
    assert.equal(elemento("btn-admin-proxima").disabled, true);
    assert.equal(titularDaLinha(tbody.children.at(-1)), "Titular 50");
    assert.ok(tbody.children.every(linha => titularDaLinha(linha) !== "Titular 51"));
});


function titularDaLinha(linha) {
    return linha.children[0].children[0].textContent;
}

test("Carteira insere o nome do titular literalmente como texto", async t => {
    const titular = "Ana <Silva> & Reis";
    const [conta] = contasDaCarteira();
    const { app, elemento } = await prepararApp(t, async () =>
        respostaCarteira([{ ...conta, titular }], 0), () => {});
    app.ativarSecao("secao-dashboard");
    app.alternarParaApp(true);
    await concluirAtualizacoes();

    const tbody = elemento("tabela-admin-contas");
    assert.equal(tbody.children.length, 1);
    const nome = tbody.children[0].children[0].children[0];
    assert.equal(nome.textContent, titular);
    assert.equal(nome.children.length, 0);
});

for (const [formulario, campoValor, rota] of [
    ["form-saque", "saque-valor", "/contas/me/saques"],
    ["form-transferir", "transf-valor", "/transferencias"]
]) {
    test(`Confirmação de ${formulario} mostra o resumo, limpa a senha e preserva o login após 422`, async t => {
        const { definirCredenciais, limparCredenciais } = await import(
            "../../main/resources/static/js/api.js"
        );
        definirCredenciais("52998224725", "credencial-de-teste");
        t.after(limparCredenciais);
        t.mock.method(globalThis, "setTimeout", () => {});
        const toasts = [];
        const requisicoes = [];
        const { app, elemento } = await prepararApp(t, async (caminho, opcoes) => {
            requisicoes.push({ caminho, opcoes });
            return Response.json({ detail: "Senha de confirmação incorreta." }, { status: 422 });
        }, () => ({ appendChild: toast => toasts.push(toast) }));
        app.configurarFormularios();
        elemento(campoValor).value = "25.50";
        elemento("transf-cpf-destino").value = "111.444.777-35";
        const dialogo = elemento("confirmacao-operacao");
        const senha = elemento("confirmacao-senha");

        const cancelamento = elemento(formulario).disparar("submit");
        assert.equal(dialogo.open, true);
        const resumo = elemento("confirmacao-resumo").textContent;
        assert.match(resumo, /25,50/);
        if (rota === "/transferencias") assert.match(resumo, /111\.444\.777-35/);
        senha.value = "digitada-antes-do-cancelamento";
        elemento("confirmacao-cancelar").disparar("click");
        await cancelamento;
        assert.equal(senha.value, "");
        assert.equal(requisicoes.length, 0);

        const envio = elemento(formulario).disparar("submit");
        senha.value = "confirmacao-incorreta";
        dialogo.close("confirmar");
        await envio;
        assert.equal(senha.value, "");
        assert.equal(requisicoes.length, 1);
        assert.equal(requisicoes[0].caminho, rota);
        assert.ok(requisicoes[0].opcoes.headers.Authorization.startsWith("Basic "));
        assert.equal(JSON.parse(requisicoes[0].opcoes.body).senha, "confirmacao-incorreta");
        assert.equal(app.estaAutenticado(), true);
        assert.match(toasts[0].innerHTML, /Senha de confirmação incorreta/);
    });
}

test("Um 429 informa o tempo de espera e mantém a credencial HTTP Basic", async t => {
    const { apiFetch, definirCredenciais, estaAutenticado, limparCredenciais } = await import(
        "../../main/resources/static/js/api.js"
    );
    definirCredenciais("52998224725", "credencial-de-teste");
    t.after(limparCredenciais);
    t.mock.method(globalThis, "fetch", async () => Response.json(
        { detail: "Limite de tentativas atingido." },
        { status: 429, headers: { "Retry-After": "42" } }
    ));

    await assert.rejects(apiFetch("/contas/me"), { status: 429, message: /42 segundos/ });
    assert.equal(estaAutenticado(), true);
});

test("HTTP Basic codifica a senha multibyte em UTF-8", async t => {
    const { apiFetch, definirCredenciais, limparCredenciais } = await import(
        "../../main/resources/static/js/api.js"
    );
    const senha = "é".repeat(36);
    definirCredenciais("52998224725", senha);
    t.after(limparCredenciais);
    const fetch = t.mock.method(globalThis, "fetch", async () => Response.json({}));
    await apiFetch("/contas/me");

    const [, opcoes] = fetch.mock.calls[0].arguments;
    const token = opcoes.headers.Authorization.slice("Basic ".length);
    assert.equal(Buffer.from(token, "base64").toString("utf8"), `52998224725:${senha}`);
});

test("a abertura seleciona o formulário solicitado e devolve o foco ao retornar", async t => {
    const requisitar = t.mock.fn();
    const { app, elemento } = await prepararApp(t, requisitar);
    app.configurarNavegacaoAuth();

    elemento("inicio-cadastro").disparar("click");
    assert.equal(elemento("tela-inicio").hidden, true);
    assert.equal(elemento("tela-auth").hidden, false);
    assert.equal(elemento("painel-login").hidden, true);
    assert.equal(elemento("painel-cadastro").hidden, false);
    assert.equal(elemento("tab-cadastro").getAttribute("aria-selected"), "true");

    elemento("tab-cadastro").disparar("keydown", { key: "ArrowLeft" });
    assert.equal(elemento("tab-login").recebeuFoco, true);
    assert.equal(elemento("tab-login").tabIndex, 0);
    assert.equal(elemento("tab-cadastro").tabIndex, -1);
    assert.equal(elemento("painel-login").hidden, false);

    elemento("cad-senha").value = "SenhaFicticia";
    elemento("voltar-inicio").disparar("click");
    assert.equal(elemento("tela-inicio").hidden, false);
    assert.equal(elemento("tela-auth").hidden, true);
    assert.equal(elemento("cad-senha").value, "");
    assert.equal(elemento("inicio-cadastro").recebeuFoco, true);

    elemento("inicio-login").disparar("click");
    assert.equal(elemento("painel-login").hidden, false);
    assert.equal(requisitar.mock.callCount(), 0);
});
