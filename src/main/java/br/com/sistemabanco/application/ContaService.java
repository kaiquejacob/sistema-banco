package br.com.sistemabanco.application;

import br.com.sistemabanco.domain.exception.ContaComSaldoException;
import br.com.sistemabanco.domain.exception.ContaNaoEncontradaException;
import br.com.sistemabanco.domain.exception.CpfInvalidoException;
import br.com.sistemabanco.domain.exception.CpfJaCadastradoException;
import br.com.sistemabanco.domain.exception.EmailInvalidoException;
import br.com.sistemabanco.domain.exception.SaldoSimuladoDesabilitadoException;
import br.com.sistemabanco.domain.factory.ContaFactory;
import br.com.sistemabanco.domain.model.*;
import br.com.sistemabanco.domain.repository.ContaDAO;
import br.com.sistemabanco.domain.repository.CredencialDAO;
import br.com.sistemabanco.domain.service.CepService;
import br.com.sistemabanco.domain.util.LimiteSenhaBcrypt;
import br.com.sistemabanco.domain.util.Validador;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;

@Service
public class ContaService {

    private final ContaDAO contaDAO;
    private final CepService cepService;
    private final RegistroDeConta registroDeConta;
    private final CredencialDAO credencialDAO;
    private final boolean saldoInicialPositivoHabilitado;
    private final boolean depositoSimuladoHabilitado;
    private final Clock relogioBancario;

    public ContaService(
            ContaDAO contaDAO,
            CepService cepService,
            RegistroDeConta registroDeConta,
            CredencialDAO credencialDAO,
            @Value("${banco.saldo-simulado.habilitado:false}") boolean saldoInicialPositivoHabilitado,
            @Value("${banco.deposito-simulado.habilitado:false}") boolean depositoSimuladoHabilitado,
            @Qualifier("relogioBancario") Clock relogioBancario
    ) {
        if (contaDAO == null || cepService == null || registroDeConta == null || credencialDAO == null) {
            throw new IllegalArgumentException("As dependências do serviço não podem ser nulas.");
        }
        this.contaDAO = contaDAO;
        this.cepService = cepService;
        this.registroDeConta = registroDeConta;
        this.credencialDAO = credencialDAO;
        this.saldoInicialPositivoHabilitado = saldoInicialPositivoHabilitado;
        this.depositoSimuladoHabilitado = depositoSimuladoHabilitado;
        this.relogioBancario = relogioBancario;
    }

    public ContaBancaria criarConta(TipoConta tipo, String titular, BigDecimal saldo, String cpf, String email, String cep, String senha) {
        LimiteSenhaBcrypt.validar(senha);
        if (!saldoInicialPositivoHabilitado && saldo != null && saldo.signum() > 0) {
            throw new SaldoSimuladoDesabilitadoException("Informe saldo inicial zero para cadastrar a conta.");
        }
        String cpfNormalizado = validarCpf(cpf);
        if (contaDAO.existePorCpf(cpfNormalizado)) {
            throw new CpfJaCadastradoException("Já existe uma conta cadastrada para o CPF: " + cpfNormalizado);
        }
        Endereco endereco = cepService.buscarEnderecoPorCep(cep);
        ContaBancaria conta = ContaFactory.criarContaComData(
                tipo, titular, saldo, cpfNormalizado, email, null, endereco, relogioBancario);
        conta.registrarAbertura();
        registroDeConta.registrar(conta, senha);
        return conta;
    }

    @Transactional
    public void depositar(String cpf, BigDecimal valor) {
        if (!depositoSimuladoHabilitado) {
            throw new SaldoSimuladoDesabilitadoException("Depósitos simulados estão desabilitados neste ambiente.");
        }
        ContaBancaria conta = buscarConta(cpf);
        int tamanhoAntes = conta.getHistorico().size();

        conta.depositar(valor);

        persistirNovasTransacoes(conta, tamanhoAntes);
    }

    @Transactional
    public ResumoConta sacar(String cpf, BigDecimal valor) {
        ContaBancaria conta = buscarConta(cpf);
        int tamanhoAntes = conta.getHistorico().size();

        conta.sacar(valor);

        persistirNovasTransacoes(conta, tamanhoAntes);
        return ResumoConta.de(conta);
    }

    @Transactional
    public ResumoConta transferir(String cpfOrigem, String cpfDestino, BigDecimal valor) {
        ContaBancaria origem = buscarConta(cpfOrigem);
        ContaBancaria destino = buscarConta(cpfDestino);

        if (origem.getCpf().equals(destino.getCpf())) {
            throw new IllegalArgumentException("A conta de origem e destino devem ser diferentes.");
        }

        origem.debitarTransferencia(valor);
        destino.depositar(valor, TipoTransacao.TRANSFERENCIA_RECEBIDA);

        contaDAO.transferirComTransacao(origem, destino, valor);
        return ResumoConta.de(origem);
    }

    @Transactional
    public void encerrarConta(String cpf, String senhaAtual) {
        String cpfNormalizado = validarCpf(cpf);
        credencialDAO.confirmarERemoverCliente(cpfNormalizado, senhaAtual);
        contaDAO.encerrarSeSaldoZero(cpfNormalizado);
    }

    public void alterarSenha(String cpf, String senhaAtual, String novaSenha) {
        LimiteSenhaBcrypt.validar(novaSenha);
        credencialDAO.alterarSenha(validarCpf(cpf), senhaAtual, novaSenha);
    }

    public void atualizarCadastro(String cpf, String titular, String email, String cep) {
        String cpfNormalizado = validarCpf(cpf);
        if (titular != null && !Validador.validarNome(titular)) {
            throw new IllegalArgumentException("Nome do titular inválido.");
        }
        if (email != null && !Validador.validarEmail(email)) {
            throw new EmailInvalidoException("E-mail inválido.");
        }
        Endereco endereco = cep == null ? null : cepService.buscarEnderecoPorCep(cep);
        contaDAO.atualizarCadastro(cpfNormalizado, titular, email, endereco);
    }

    @Transactional
    public void removerConta(String cpf) {
        ContaBancaria conta = buscarConta(cpf);
        if (conta.getSaldo().compareTo(BigDecimal.ZERO) > 0) {
            throw new ContaComSaldoException("Não é possível remover conta com saldo positivo.");
        }
        contaDAO.deletar(conta.getCpf());
    }

    static final int TAMANHO_MAXIMO_PAGINA = 100;   // coloque junto dos campos da classe

    @Transactional(readOnly = true)
    public PaginaDeContas listarPorSaldo(int pagina, int tamanho) {
        validarPaginacao(pagina, tamanho);

        List<ResumoConta> itens = contaDAO.listarResumosPorSaldo(pagina, tamanho);
        long total = contaDAO.contarContas();
        return new PaginaDeContas(itens, total, pagina, tamanho);
    }

    @Transactional(readOnly = true)
    public ContaBancaria buscarConta(String cpf) {
        String cpfNormalizado = validarCpf(cpf);
        return contaDAO.buscarPorCpf(cpfNormalizado)
                .orElseThrow(() -> new ContaNaoEncontradaException("Conta não encontrada para o CPF: " + cpfNormalizado));
    }

    @Transactional(readOnly = true)
    public ResumoConta buscarResumoConta(String cpf) {
        String cpfNormalizado = validarCpf(cpf);
        return contaDAO.buscarResumoPorCpf(cpfNormalizado)
                .orElseThrow(() -> new ContaNaoEncontradaException("Conta não encontrada para o CPF: " + cpfNormalizado));
    }

    @Transactional(readOnly = true)
    public ContaBancaria buscarContaComTransacoesRecentes(String cpf, int limite) {
        if (limite < 1 || limite > 100) {
            throw new IllegalArgumentException("O limite do extrato deve estar entre 1 e 100.");
        }
        String cpfNormalizado = validarCpf(cpf);
        return contaDAO.buscarPorCpfComTransacoesRecentes(cpfNormalizado, limite)
                .orElseThrow(() -> new ContaNaoEncontradaException("Conta não encontrada para o CPF: " + cpfNormalizado));
    }

    @Transactional(readOnly = true)
    public PaginaDeExtrato buscarExtratoPaginado(String cpf, int pagina, int tamanho) {
        validarPaginacao(pagina, tamanho);
        String cpfNormalizado = validarCpf(cpf);
        return contaDAO.buscarExtratoPaginado(cpfNormalizado, pagina, tamanho)
                .orElseThrow(() -> new ContaNaoEncontradaException("Conta não encontrada para o CPF: " + cpfNormalizado));
    }

    private void validarPaginacao(int pagina, int tamanho) {
        if (pagina < 0) {
            throw new IllegalArgumentException("A página não pode ser negativa.");
        }
        if (tamanho < 1 || tamanho > TAMANHO_MAXIMO_PAGINA) {
            throw new IllegalArgumentException(
                    "O tamanho da página deve estar entre 1 e " + TAMANHO_MAXIMO_PAGINA + ".");
        }
    }

    private void persistirNovasTransacoes(ContaBancaria conta, int tamanhoAntes) {
        List<Transacao> historico = conta.getHistorico();
        List<Transacao> novas = List.copyOf(historico.subList(tamanhoAntes, historico.size()));
        contaDAO.movimentarComTransacao(conta, novas);
    }

    private String validarCpf(String cpf) {
        String normalizado = Validador.normalizarCpf(cpf);
        if (!Validador.validarCpf(normalizado)) {
            throw new CpfInvalidoException("CPF inválido: " + cpf);
        }
        return normalizado;
    }
}
