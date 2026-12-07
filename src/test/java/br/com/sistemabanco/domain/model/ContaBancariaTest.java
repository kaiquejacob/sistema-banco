package br.com.sistemabanco.domain.model;

import br.com.sistemabanco.domain.exception.SaldoInsuficienteException;
import br.com.sistemabanco.domain.factory.ContaFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ContaBancariaTest {

    private Endereco endereco;

    @BeforeEach
    void setUp() {
        endereco = new Endereco("01001-000", "Rua Teste", "Apto 1", "Centro", "SP");
    }

    @Test
    void deveIncrementarSaldoAoDepositar() throws Exception {
        ContaCorrente conta = new ContaCorrente("Cliente Teste", new BigDecimal("100.00"), "12345678909", "teste@email.com", endereco);
        conta.depositar(new BigDecimal("50.00"));

        assertEquals(0, new BigDecimal("150.00").compareTo(conta.getSaldo()));
    }

    @Test
    void deveDecrementarSaldoAoSacar() throws Exception {
        ContaCorrente conta = new ContaCorrente("Cliente Teste", new BigDecimal("100.00"), "12345678909", "teste@email.com", endereco);
        conta.sacar(new BigDecimal("40.00"));

        assertEquals(0, new BigDecimal("60.00").compareTo(conta.getSaldo()));
    }

    @ParameterizedTest
    @CsvSource({"CORRENTE, 2000.00", "POUPANCA, 1000.00", "INVESTIMENTO, 5000.00"})
    void deveRespeitarLimiteDiarioAcumuladoDaModalidade(TipoConta tipo, BigDecimal limite) {
        ContaBancaria conta = ContaFactory.criarConta(tipo, "Cliente Teste", new BigDecimal("7000.00"),
                "12345678909", "teste@email.com", endereco);
        conta.debitarTransferencia(new BigDecimal("500.00"));
        conta.depositar(new BigDecimal("100.00"), TipoTransacao.TRANSFERENCIA_RECEBIDA);

        BigDecimal metade = limite.divide(new BigDecimal("2"));
        conta.sacar(metade);
        conta.sacar(metade);

        assertEquals(limite, conta.getValorSaquesHoje());
        BigDecimal saldoAposOSaque = new BigDecimal("6600.00").subtract(limite);
        assertEquals(saldoAposOSaque, conta.getSaldo());
        List<Transacao> extratoAposOSaque = List.copyOf(conta.getHistorico());
        assertEquals(4, extratoAposOSaque.size());

        assertThrows(SaldoInsuficienteException.class, () -> conta.sacar(new BigDecimal("0.01")));
        assertEquals(saldoAposOSaque, conta.getSaldo());
        assertEquals(extratoAposOSaque, conta.getHistorico());
    }

    @Test
    void deveLiberarLimiteNaViradaDoDiaSemApagarExtrato() {
        Clock relogio = mock(Clock.class);
        var antesDaVirada = Instant.parse("2026-05-03T02:59:59Z");
        when(relogio.instant()).thenReturn(antesDaVirada);
        ContaCorrente conta = new ContaCorrente("Cliente Teste", new BigDecimal("5000.00"),
                "12345678909", "teste@email.com", null, endereco, relogio);
        BigDecimal limite = new BigDecimal("2000.00");
        conta.sacar(limite);

        when(relogio.instant()).thenReturn(antesDaVirada.plusSeconds(1));
        assertEquals(BigDecimal.ZERO, conta.getValorSaquesHoje());
        conta.sacar(limite);
        assertEquals(limite, conta.getValorSaquesHoje());
        assertEquals(new BigDecimal("1000.00"), conta.getSaldo());
        assertEquals(2, conta.getHistorico().size());
    }

    @Test
    void deveRestaurarSaquesDeHojeAoCarregarOHistorico() {
        Clock relogio = Clock.fixed(Instant.parse("2026-05-02T15:00:00Z"), ZoneOffset.UTC);
        ContaCorrente conta = new ContaCorrente("Cliente Teste", new BigDecimal("3000.00"),
                "12345678909", "teste@email.com", null, endereco, relogio);

        conta.adicionarTransacaoExistente(
                new Transacao(TipoTransacao.SAQUE, new BigDecimal("2000.00"), LocalDateTime.of(2026, 5, 2, 9, 0)));

        assertEquals(0, new BigDecimal("2000.00").compareTo(conta.getValorSaquesHoje()));
        assertThrows(SaldoInsuficienteException.class,
                () -> conta.sacar(new BigDecimal("1.00")));
    }

    @Test
    void naoDeveContarSaquesDeOntemNemOutrosTipos() {
        Clock relogio = Clock.fixed(Instant.parse("2026-05-02T15:00:00Z"), ZoneOffset.UTC);
        var hoje = LocalDateTime.of(2026, 5, 2, 9, 0);
        ContaCorrente conta = new ContaCorrente("Cliente Teste", new BigDecimal("3000.00"),
                "12345678909", "teste@email.com", null, endereco, relogio);

        conta.adicionarTransacaoExistente(
                new Transacao(TipoTransacao.SAQUE, new BigDecimal("2000.00"), hoje.minusDays(1)));
        conta.adicionarTransacaoExistente(
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("500.00"), hoje));
        conta.adicionarTransacaoExistente(
                new Transacao(TipoTransacao.TRANSFERENCIA_ENVIADA, new BigDecimal("700.00"), hoje));

        assertEquals(0, BigDecimal.ZERO.compareTo(conta.getValorSaquesHoje()));
        conta.sacar(new BigDecimal("2000.00"));
    }

    @Test
    void deveRegistrarAberturaQuandoHaSaldoInicial() {
        ContaCorrente conta = new ContaCorrente("Cliente Teste", new BigDecimal("250.00"),
                "12345678909", "teste@email.com", endereco);

        conta.registrarAbertura();

        assertEquals(1, conta.getHistorico().size());
        assertEquals(TipoTransacao.ABERTURA_CONTA, conta.getHistorico().get(0).getTipo());
        assertEquals(0, new BigDecimal("250.00").compareTo(conta.getHistorico().get(0).getValor()));
    }

    @Test
    void naoDeveRegistrarAberturaSemSaldoNemDuplicar() {
        ContaCorrente semSaldo = new ContaCorrente("Cliente Teste", BigDecimal.ZERO,
                "12345678909", "teste@email.com", endereco);
        semSaldo.registrarAbertura();
        assertTrue(semSaldo.getHistorico().isEmpty());

        ContaCorrente comSaldo = new ContaCorrente("Cliente Teste", new BigDecimal("250.00"),
                "12345678909", "teste@email.com", endereco);
        comSaldo.registrarAbertura();
        comSaldo.registrarAbertura();
        assertEquals(1, comSaldo.getHistorico().size());
    }
}
