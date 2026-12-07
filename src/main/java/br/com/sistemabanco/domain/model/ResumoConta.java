package br.com.sistemabanco.domain.model;

import java.math.BigDecimal;

public record ResumoConta(String cpf, String titular, TipoConta tipo, BigDecimal saldo) {
    public static ResumoConta de(ContaBancaria conta) {
        return new ResumoConta(conta.getCpf(), conta.getTitular(), conta.getTipoConta(), conta.getSaldo());
    }
}
