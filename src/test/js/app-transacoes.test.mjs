import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { test } from "node:test";

const appUrl = new URL("../../main/resources/static/js/app.js", import.meta.url);
const codigoApp = await readFile(appUrl, "utf8");
// Carrega o módulo de produção e expõe os pontos de entrada das telas ao teste.
const moduloApp = codigoApp.replace(/from "(\.\/[^"]+)"/g,
    (_, caminho) => `from "${new URL(caminho, appUrl).href}"`)
    + "\nexport { carregarDadosContaCliente, carregarExtratoCompleto };";

async function prepararTelas(t, transacoes) {
    const elementos = new Map();
    const conta = { cpf: "12345678909", titular: "Cliente Teste", tipo: "CORRENTE", saldo: 100 };
    const extrato = { ...conta, endereco: null, detalhes: null, transacoes };
    const respostas = new Map([
        ["/contas/me", conta],
        ["/contas/me/extrato", extrato]
    ]);
    t.mock.method(globalThis, "fetch", async caminho => {
        assert.ok(respostas.has(caminho), `Rota inesperada: ${caminho}`);
        return Response.json(respostas.get(caminho));
    });
    const documento = {
        addEventListener() {},
        getElementById(id) {
            assert.notEqual(id, "toast-container", "Erro inesperado ao carregar a tela");
            if (!elementos.has(id)) elementos.set(id, {});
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
    await app.carregarDadosContaCliente();
    return { app, extrato, elementos };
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
    const { app, elementos } = await prepararTelas(t, transacoes);
    await app.carregarExtratoCompleto();
    const tiposExibidos = id => Array.from(
        elementos.get(id).innerHTML.matchAll(/class="tag-tipo">([^<]+)</g), resultado => resultado[1]);
    const esperados = ["SAQUE", "TRANSFERENCIA_RECEBIDA", "DEPOSITO", "ABERTURA_CONTA"];
    assert.deepEqual(tiposExibidos("tabela-extrato-completo"), esperados);
    assert.deepEqual(tiposExibidos("tabela-ultimas-movimentacoes"), esperados.slice(0, 3));
});

test("Extrato mantém a mensagem quando não há lançamentos", async t => {
    const { app, elementos } = await prepararTelas(t, []);
    await app.carregarExtratoCompleto();
    assert.match(elementos.get("tabela-extrato-completo").innerHTML,
        /Nenhum lançamento encontrado para esta conta\./);
});
