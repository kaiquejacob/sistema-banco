package br.com.sistemabanco.infrastructure.persistence;

import br.com.sistemabanco.domain.exception.*;
import br.com.sistemabanco.domain.model.*;
import br.com.sistemabanco.domain.repository.ContaDAO;
import br.com.sistemabanco.domain.util.HorarioBancario;
import br.com.sistemabanco.infrastructure.persistence.entity.ContaEntity;
import br.com.sistemabanco.infrastructure.persistence.entity.EnderecoEntity;
import br.com.sistemabanco.infrastructure.persistence.entity.TransacaoEntity;
import br.com.sistemabanco.infrastructure.persistence.mapper.ContaPersistenceMapper;
import br.com.sistemabanco.infrastructure.persistence.mapper.EnderecoPersistenceMapper;
import br.com.sistemabanco.infrastructure.persistence.mapper.TransacaoPersistenceMapper;
import br.com.sistemabanco.infrastructure.persistence.repository.ContaJpaRepository;
import br.com.sistemabanco.infrastructure.persistence.repository.EnderecoJpaRepository;
import br.com.sistemabanco.infrastructure.persistence.repository.TransacaoJpaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;


import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class ContaDAOJpa implements ContaDAO {

    private final ContaJpaRepository contaRepository;
    private final EnderecoJpaRepository enderecoRepository;
    private final TransacaoJpaRepository transacaoRepository;
    private final TransactionTemplate consultaEmNovaTransacao;
    private final Clock relogioBancario;

    @PersistenceContext
    private EntityManager entityManager;

    public ContaDAOJpa(
            ContaJpaRepository contaRepository,
            EnderecoJpaRepository enderecoRepository,
            TransacaoJpaRepository transacaoRepository,
            PlatformTransactionManager transactionManager,
            @Qualifier("relogioBancario") Clock relogioBancario
    ) {
        this.contaRepository = contaRepository;
        this.enderecoRepository = enderecoRepository;
        this.transacaoRepository = transacaoRepository;
        this.relogioBancario = relogioBancario;

        this.consultaEmNovaTransacao = new TransactionTemplate(transactionManager);
        this.consultaEmNovaTransacao.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );
        this.consultaEmNovaTransacao.setReadOnly(true);
    }

    @Override
    @Transactional
    public void salvar(ContaBancaria conta) {
        if (contaRepository.existsById(conta.getCpf())) {
            throw cpfJaCadastrado(conta.getCpf());
        }

        ContaEntity entity = new ContaEntity();
        ContaPersistenceMapper.atualizarEntity(conta, entity);

        try {
            entity = contaRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            if (existeEmNovaTransacao(conta.getCpf())) {
                throw cpfJaCadastrado(conta.getCpf());
            }
            throw exception;
        }

        sincronizarEndereco(conta.getEndereco(), entity);

        for (Transacao transacao : conta.getHistorico()) {
            transacaoRepository.save(
                    TransacaoPersistenceMapper.toEntity(transacao, entity)
            );
        }
    }

    @Override
    public boolean existePorCpf(String cpf) {
        return contaRepository.existsById(cpf);
    }

    @Override
    @Transactional
    public void atualizarCadastro(String cpf, String titular, String email, Endereco endereco) {
        ContaEntity conta = buscarEntity(cpf);
        if (titular != null) {
            conta.setTitular(titular);
        }
        if (email != null) {
            conta.setEmail(email);
        }
        if (endereco != null) {
            // Um patch só de endereço também precisa disputar a versão da conta.
            entityManager.lock(conta, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
            sincronizarEndereco(endereco, conta);
        }
        enviarAlteracoesTraduzindoConflito();
    }

    @Override
    @Transactional
    public void encerrarSeSaldoZero(String cpf) {
        ContaEntity conta = buscarEntity(cpf);
        if (conta.getSaldo().signum() != 0) {
            throw new ContaComSaldoException("O saldo precisa ser zero para encerrar a conta.");
        }
        conta.encerrar(HorarioBancario.agora(relogioBancario));
        enviarAlteracoesTraduzindoConflito();
    }

    @Override
    @Transactional
    public void movimentarComTransacao(
            ContaBancaria conta,
            List<Transacao> novasTransacoes
    ) {
        ContaEntity entity = buscarEntity(conta.getCpf());

        atualizarEstadoFinanceiro(conta, entity);

        for (Transacao transacao : novasTransacoes) {
            transacaoRepository.save(
                    TransacaoPersistenceMapper.toEntity(transacao, entity)
            );
        }

        enviarAlteracoesTraduzindoConflito();
    }

    @Override
    @Transactional
    public void transferirComTransacao(
            ContaBancaria origem,
            ContaBancaria destino,
            BigDecimal valor
    ) {
        ContaEntity entityOrigem = buscarEntity(origem.getCpf());
        ContaEntity entityDestino = buscarEntity(destino.getCpf());

        atualizarEstadoFinanceiro(origem, entityOrigem);
        atualizarEstadoFinanceiro(destino, entityDestino);

        Transacao transacaoOrigem = ultimaTransacao(
                origem,
                TipoTransacao.TRANSFERENCIA_ENVIADA,
                valor
        );

        Transacao transacaoDestino = ultimaTransacao(
                destino,
                TipoTransacao.TRANSFERENCIA_RECEBIDA,
                valor
        );

        transacaoRepository.save(
                TransacaoPersistenceMapper.toEntity(
                        transacaoOrigem,
                        entityOrigem
                )
        );

        transacaoRepository.save(
                TransacaoPersistenceMapper.toEntity(
                        transacaoDestino,
                        entityDestino
                )
        );

        enviarAlteracoesTraduzindoConflito();
    }

    @Override
    @Transactional
    public void deletar(String cpf) {
        Optional<ContaEntity> contaAtiva = buscarEntityAtiva(cpf);
        if (contaAtiva.isEmpty()) {
            return;
        }
        if (transacaoRepository.existsByConta_Cpf(cpf)) {
            throw new ContaComHistoricoException(
                    "Não é possível excluir uma conta que possui transações."
            );
        }

        enderecoRepository.findByConta_Cpf(cpf).ifPresent(enderecoRepository::delete);
        contaRepository.delete(contaAtiva.orElseThrow());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResumoConta> listarResumosPorSaldo(int pagina, int tamanho) {
        return contaRepository.listarResumosPorSaldo(
                PageRequest.of(pagina, tamanho)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public long contarContas() {
        return contaRepository.countByEncerradaEmIsNull();
    }

    private boolean existeEmNovaTransacao(String cpf) {
        return Boolean.TRUE.equals(
                consultaEmNovaTransacao.execute(
                        status -> contaRepository.existsById(cpf)
                )
        );
    }

    private CpfJaCadastradoException cpfJaCadastrado(String cpf) {
        return new CpfJaCadastradoException(
                "Já existe uma conta cadastrada para o CPF: " + cpf
        );
    }

    private void enviarAlteracoesTraduzindoConflito() {
        try {
            contaRepository.flush();
        } catch (OptimisticLockingFailureException exception) {
            throw conflitoConcorrencia(exception);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ResumoConta> buscarResumoPorCpf(String cpf) {
        return contaRepository.buscarResumoPorCpf(cpf);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ContaBancaria> buscarPorCpf(String cpf) {
        return buscarPorCpf(cpf, null);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ContaBancaria> buscarPorCpfComTransacoesRecentes(String cpf, int limite) {
        return buscarPorCpf(cpf, PageRequest.of(0, limite));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PaginaDeExtrato> buscarExtratoPaginado(String cpf, int pagina, int tamanho) {
        return buscarEntityAtiva(cpf).map(entity -> {
            PageRequest recorte = PageRequest.of(pagina, tamanho);
            long total = transacaoRepository.countByConta_Cpf(cpf);
            List<TransacaoEntity> transacoes = recorte.getOffset() < total
                    ? transacaoRepository.findByConta_CpfOrderByDataHoraDescIdDesc(cpf, recorte)
                    : List.of();
            return new PaginaDeExtrato(contaComHistorico(entity, transacoes), total, pagina, tamanho);
        });
    }

    private Optional<ContaBancaria> buscarPorCpf(String cpf, PageRequest recorte) {
        return buscarEntityAtiva(cpf).map(entity -> {
            List<TransacaoEntity> transacoes = recorte == null
                    ? transacaoRepository.findByConta_CpfOrderByDataHoraAscIdAsc(cpf)
                    : transacaoRepository.findByConta_CpfOrderByDataHoraDescIdDesc(cpf, recorte).reversed();
            return contaComHistorico(entity, transacoes);
        });
    }

    private ContaBancaria contaComHistorico(ContaEntity entity, List<TransacaoEntity> transacoes) {
        ContaBancaria conta = converterParaDominio(entity);
        for (TransacaoEntity transacao : transacoes) {
            conta.adicionarTransacaoExistente(TransacaoPersistenceMapper.toDomain(transacao));
        }
        return conta;
    }

    private ContaEntity buscarEntity(String cpf) {
        return buscarEntityAtiva(cpf)
                .orElseThrow(() -> new ContaNaoEncontradaException(
                        "Conta não encontrada para o CPF: " + cpf
                ));
    }

    private Optional<ContaEntity> buscarEntityAtiva(String cpf) {
        return contaRepository.findById(cpf).filter(conta -> conta.getEncerradaEm() == null);
    }

    private ContaBancaria converterParaDominio(ContaEntity entity) {
        try {
            return ContaPersistenceMapper.toDomain(entity, relogioBancario);
        } catch (CpfInvalidoException | EmailInvalidoException exception) {
            throw new IllegalStateException(
                    "Os dados da conta armazenados no banco são inválidos.",
                    exception
            );
        }
    }

    private void atualizarEstadoFinanceiro(
            ContaBancaria conta,
            ContaEntity entity
    ) {
        entity.setSaldo(conta.getSaldo());
    }

    private ConflitoConcorrenciaException conflitoConcorrencia(
            OptimisticLockingFailureException exception
    ) {
        return new ConflitoConcorrenciaException(
                "A conta foi alterada por outra operação. "
                        + "Consulte o saldo atualizado e tente novamente.",
                exception
        );
    }

    private void sincronizarEndereco(
            Endereco endereco,
            ContaEntity conta
    ) {
        Optional<EnderecoEntity> enderecoExistente =
                enderecoRepository.findByConta_Cpf(conta.getCpf());

        if (endereco == null) {
            enderecoExistente.ifPresent(enderecoRepository::delete);
            conta.setEndereco(null);
            return;
        }

        EnderecoEntity entity = enderecoExistente.orElseGet(
                () -> EnderecoPersistenceMapper.toEntity(
                        endereco,
                        conta
                )
        );

        entity.setConta(conta);
        entity.setCep(endereco.cep());
        entity.setLogradouro(endereco.logradouro());
        entity.setBairro(endereco.bairro());
        entity.setCidade(endereco.cidade());
        entity.setUf(endereco.estado());

        EnderecoEntity enderecoSalvo = enderecoRepository.save(entity);
        conta.setEndereco(enderecoSalvo);
    }

    private Transacao ultimaTransacao(
            ContaBancaria conta,
            TipoTransacao tipoEsperado,
            BigDecimal valor
    ) {
        List<Transacao> historico = conta.getHistorico();

        if (!historico.isEmpty()) {
            Transacao ultima = historico.get(historico.size() - 1);

            if (ultima.getTipo() == tipoEsperado
                    && ultima.getValor().compareTo(valor) == 0) {
                return ultima;
            }
        }

        return new Transacao(tipoEsperado, valor, HorarioBancario.agora(relogioBancario));
    }
}
