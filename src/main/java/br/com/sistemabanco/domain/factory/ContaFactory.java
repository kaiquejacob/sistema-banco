package br.com.sistemabanco.domain.factory;

import br.com.sistemabanco.domain.exception.CpfInvalidoException;
import br.com.sistemabanco.domain.exception.EmailInvalidoException;
import br.com.sistemabanco.domain.model.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

public class ContaFactory {

    private ContaFactory() {
    }

    public static ContaBancaria criarConta(TipoConta tipo, String titular, BigDecimal saldo, String cpf, String email, Endereco endereco)
            throws CpfInvalidoException, EmailInvalidoException {
        return criarContaComData(tipo, titular, saldo, cpf, email, null, endereco, Clock.systemUTC());
    }

    public static ContaBancaria criarContaComData(TipoConta tipo, String titular, BigDecimal saldo, String cpf, String email, LocalDate dataAbertura, Endereco endereco)
            throws CpfInvalidoException, EmailInvalidoException {
        return criarContaComData(tipo, titular, saldo, cpf, email, dataAbertura, endereco, Clock.systemUTC());
    }

    public static ContaBancaria criarContaComData(TipoConta tipo, String titular, BigDecimal saldo,
                                                  String cpf, String email, LocalDate dataAbertura,
                                                  Endereco endereco, Clock relogio) {
        if (tipo == null) {
            throw new IllegalArgumentException("Tipo de conta não pode ser nulo.");
        }
        return switch (tipo) {
            case CORRENTE -> new ContaCorrente(titular, saldo, cpf, email, dataAbertura, endereco, relogio);
            case POUPANCA -> new ContaPoupanca(titular, saldo, cpf, email, dataAbertura, endereco, relogio);
            case INVESTIMENTO -> new ContaInvestimento(titular, saldo, cpf, email, dataAbertura, endereco, relogio);
        };
    }
}
