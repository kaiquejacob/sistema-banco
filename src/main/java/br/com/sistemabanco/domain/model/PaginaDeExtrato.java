package br.com.sistemabanco.domain.model;

public record PaginaDeExtrato(ContaBancaria conta, long total, int pagina, int tamanho) {

    public long totalDePaginas() {
        return (total + tamanho - 1) / tamanho;
    }
}
