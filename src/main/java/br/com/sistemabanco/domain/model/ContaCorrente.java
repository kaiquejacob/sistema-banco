package br.com.sistemabanco.domain.model;

import br.com.sistemabanco.domain.exception.CpfInvalidoException;
import br.com.sistemabanco.domain.exception.EmailInvalidoException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

public class ContaCorrente extends ContaBancaria {
    public ContaCorrente(String titular, BigDecimal saldo, String cpf, String email, Endereco endereco)
            throws CpfInvalidoException, EmailInvalidoException {
        this(titular, saldo, cpf, email, null, endereco);
    }

    public ContaCorrente(String titular, BigDecimal saldo, String cpf, String email, LocalDate dataAbertura,
                         Endereco endereco) throws CpfInvalidoException, EmailInvalidoException {
        this(titular, saldo, cpf, email, dataAbertura, endereco, Clock.systemUTC());
    }

    public ContaCorrente(String titular, BigDecimal saldo, String cpf, String email, LocalDate dataAbertura,
                         Endereco endereco, Clock relogio) {
        super(titular, saldo, TipoConta.CORRENTE, cpf, email, dataAbertura, endereco, relogio);
    }
}
