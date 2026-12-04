(() => {
    const chave = "sistema-banco.tema";
    const raiz = document.documentElement;
    let escolha;
    let botoes = [];

    try {
        const salva = localStorage.getItem(chave);
        if (salva === "claro" || salva === "escuro") escolha = salva;
    } catch {
        // O tema continua disponível nesta página sem armazenamento.
    }

    function aplicar() {
        const tema = escolha ?? "claro";
        raiz.dataset.tema = tema;
        const escuro = tema === "escuro";
        const acao = escuro ? "Ativar tema claro" : "Ativar tema escuro";
        for (const botao of botoes) {
            botao.setAttribute("aria-label", acao);
            botao.title = acao;
        }
    }

    aplicar();
    document.addEventListener("DOMContentLoaded", () => {
        botoes = document.querySelectorAll("[data-alternar-tema]");
        for (const botao of botoes) {
            botao.addEventListener("click", () => {
                escolha = raiz.dataset.tema === "escuro" ? "claro" : "escuro";
                aplicar();
                try {
                    localStorage.setItem(chave, escolha);
                } catch {
                    // A escolha em memória permanece ativa.
                }
            });
        }
        aplicar();
    });
})();
