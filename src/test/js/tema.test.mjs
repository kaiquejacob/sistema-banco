import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { test } from "node:test";
import { runInNewContext } from "node:vm";

const codigo = await readFile(new URL("../../main/resources/static/js/tema.js", import.meta.url), "utf8");

function abrirPagina({ localStorage = new Map() } = {}) {
    const raiz = { dataset: {} };
    const eventos = new Map();
    const botoes = Array.from({ length: 2 }, () => ({
        setAttribute(nome, valor) { this[nome] = valor; },
        addEventListener(nome, callback) { this[nome] = callback; }
    }));
    runInNewContext(codigo, {
        localStorage: {
            getItem: chave => localStorage.get(chave),
            setItem: (chave, valor) => localStorage.set(chave, valor)
        },
        document: {
            documentElement: raiz,
            querySelectorAll: () => botoes,
            addEventListener: (nome, callback) => eventos.set(nome, callback)
        }
    });
    const temaAntesDosControles = raiz.dataset.tema;
    eventos.get("DOMContentLoaded")();
    return {
        botoes, temaAntesDosControles,
        tema: () => raiz.dataset.tema
    };
}

test("Aplica o tema claro por padrão antes de inicializar os controles", () => {
    const armazenamento = new Map();
    const pagina = abrirPagina({ localStorage: armazenamento });
    assert.equal(pagina.temaAntesDosControles, "claro");
    for (const botao of pagina.botoes) assert.equal(botao["aria-label"], "Ativar tema escuro");
    assert.equal(armazenamento.size, 0);
});

test("Escolha manual sincroniza os dois controles e prevalece ao reabrir a página", () => {
    const armazenamento = new Map();
    const pagina = abrirPagina({ localStorage: armazenamento });
    pagina.botoes[0].click();
    assert.equal(pagina.tema(), "escuro");
    assert.deepEqual([...armazenamento.values()], ["escuro"]);
    for (const botao of pagina.botoes) assert.equal(botao["aria-label"], "Ativar tema claro");
    const outraPagina = abrirPagina({ localStorage: armazenamento });
    assert.equal(outraPagina.temaAntesDosControles, "escuro");
    outraPagina.botoes[1].click();
    assert.equal(outraPagina.tema(), "claro");
    assert.equal(abrirPagina({ localStorage: armazenamento }).tema(), "claro");
});

test("Sem acesso ao armazenamento, alterna o tema durante a sessão da página", () => {
    const indisponivel = () => { throw new Error("Armazenamento bloqueado"); };
    const localStorage = { get: indisponivel, set: indisponivel };
    const pagina = abrirPagina({ localStorage });
    assert.equal(pagina.temaAntesDosControles, "claro");
    pagina.botoes[1].click();
    assert.equal(pagina.tema(), "escuro");
    pagina.botoes[0].click();
    assert.equal(pagina.tema(), "claro");
});
