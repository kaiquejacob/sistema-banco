package br.com.sistemabanco.infrastructure.persistence.mapper;

import br.com.sistemabanco.domain.exception.CpfInvalidoException;
import br.com.sistemabanco.domain.exception.EmailInvalidoException;
import br.com.sistemabanco.domain.factory.ContaFactory;
import br.com.sistemabanco.domain.model.ContaBancaria;
import br.com.sistemabanco.domain.model.Endereco;
import br.com.sistemabanco.infrastructure.persistence.entity.ContaEntity;

import java.time.Clock;

public final class ContaPersistenceMapper {

    private ContaPersistenceMapper() {

    }

    public static void atualizarEntity(
            ContaBancaria conta,
            ContaEntity entity
    ) {
        entity.setCpf(conta.getCpf());
        entity.setTitular(conta.getTitular());
        entity.setEmail(conta.getEmail());
        entity.setSaldo(conta.getSaldo());
        entity.setTipo(conta.getTipoConta());
        entity.setDataAbertura(conta.getDataAbertura());
    }

    public static ContaBancaria toDomain(ContaEntity entity, Clock relogio)
            throws CpfInvalidoException, EmailInvalidoException {

        Endereco endereco =
                EnderecoPersistenceMapper.toDomain(
                        entity.getEndereco()
                );

        return ContaFactory.criarContaComData(entity.getTipo(), entity.getTitular(), entity.getSaldo(),
                entity.getCpf(), entity.getEmail(), entity.getDataAbertura(), endereco, relogio);
    }
}
