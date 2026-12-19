package br.com.sistemabanco.integration;

import br.com.sistemabanco.application.ContaService;
import br.com.sistemabanco.domain.exception.ConflitoConcorrenciaException;
import br.com.sistemabanco.domain.exception.ContaComSaldoException;
import br.com.sistemabanco.domain.exception.ContaNaoEncontradaException;
import br.com.sistemabanco.domain.exception.SaldoInsuficienteException;
import br.com.sistemabanco.domain.exception.SenhaConfirmacaoInvalidaException;
import br.com.sistemabanco.domain.model.ContaCorrente;
import br.com.sistemabanco.domain.model.Endereco;
import br.com.sistemabanco.domain.model.TipoTransacao;
import br.com.sistemabanco.domain.model.Transacao;
import br.com.sistemabanco.domain.repository.ContaDAO;
import br.com.sistemabanco.domain.repository.CredencialDAO;
import br.com.sistemabanco.presentation.mapper.ExtratoMapper;
import br.com.sistemabanco.presentation.responses.ExtratoResponse;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.TimeZone;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true",
        "spring.sql.init.mode=never",
        "seguranca.prometheus-password-file="
})
@ActiveProfiles("postgresql-test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PostgresqlIntegracaoIT {

    private static final String CPF_A = "11144477735";
    private static final String CPF_B = "12345678909";
    private static final String CPF_C = "52998224725";
    private static final String SENHA_CLIENTE = "ClienteFicticio53";
    private static final String SENHA_ADMIN = "AdminFicticio53";

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.3");

    @DynamicPropertySource
    static void configurarBancoDescartavel(DynamicPropertyRegistry propriedades) {
        propriedades.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        propriedades.add("spring.datasource.username", POSTGRES::getUsername);
        propriedades.add("spring.datasource.password", POSTGRES::getPassword);
        propriedades.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        propriedades.add("spring.flyway.user", POSTGRES::getUsername);
        propriedades.add("spring.flyway.password", POSTGRES::getPassword);
        propriedades.add("seguranca.admin-password", () -> SENHA_ADMIN);
    }

    @Autowired
    private ContaService contaService;

    @MockitoSpyBean
    private ContaDAO contaDAO;

    @MockitoBean(name = "relogioBancario")
    private Clock relogioBancario;

    @Autowired
    private CredencialDAO credencialDAO;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mvc;

    @BeforeEach
    void prepararCenario() {
        when(relogioBancario.instant()).thenAnswer(invocacao -> Instant.now());
        jdbc.update("DELETE FROM transacoes");
        jdbc.update("DELETE FROM contas");
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @Test
    void flywayAplicaV1EV2NoPostgresqlReal() {
        assertEquals(List.of("1", "2"), jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank", String.class));
        criarConta(CPF_A, "10.00");
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbc.update("UPDATE contas SET encerrada_em = CURRENT_TIMESTAMP WHERE cpf = ?", CPF_A));
    }

    @Test
    void flywayMigraBaseV1PreservandoDadosExistentes() {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .schemas("migracao_v1").target("1").load().migrate();
        jdbc.update("""
                INSERT INTO migracao_v1.contas (cpf, titular, email, tipo, saldo)
                VALUES (?, 'Cliente da V1', 'cliente@example.com', 'CORRENTE', 10.00)
                """, CPF_A);
        jdbc.update("INSERT INTO migracao_v1.enderecos (cpf_titular, cep) VALUES (?, '01001000')", CPF_A);
        jdbc.update("""
                INSERT INTO migracao_v1.usuarios (login, senha_hash, papel, cpf_titular)
                VALUES (?, 'hash de teste', 'CLIENTE', ?)
                """, CPF_A, CPF_A);
        jdbc.update("""
                INSERT INTO migracao_v1.transacoes (cpf_titular, tipo, valor, data_hora)
                VALUES (?, 'DEPOSITO', 10.00, TIMESTAMP '2026-01-01 12:00:00')
                """, CPF_A);
        var lancamentos = jdbc.queryForList("SELECT * FROM migracao_v1.transacoes");

        var flyway = Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .schemas("migracao_v1").load();
        assertEquals(1, flyway.migrate().migrationsExecuted);
        assertEquals(0, flyway.migrate().migrationsExecuted);
        assertTrue(existe("SELECT EXISTS (SELECT FROM migracao_v1.contas WHERE cpf = ? AND encerrada_em IS NULL AND saldo = 10)", CPF_A));
        assertTrue(existe("SELECT EXISTS (SELECT FROM migracao_v1.enderecos WHERE cpf_titular = ? AND cep = '01001000')", CPF_A));
        assertTrue(existe("SELECT EXISTS (SELECT FROM migracao_v1.usuarios WHERE login = ? AND senha_hash = 'hash de teste')", CPF_A));
        assertEquals(lancamentos, jdbc.queryForList("SELECT * FROM migracao_v1.transacoes"));
    }

    @Test
    void encerramentoVenceTransferenciaIniciadaComVersaoAntiga() throws Exception {
        criarConta(CPF_A, "10.00");
        criarConta(CPF_B, "0.00");
        credencialDAO.criarCliente(CPF_B, SENHA_CLIENTE);
        var antes = extrato(CPF_A);
        var transferenciaCalculada = new CountDownLatch(1);
        var contaEncerrada = new CountDownLatch(1);
        doAnswer(invocacao -> {
            transferenciaCalculada.countDown();
            aguardar(contaEncerrada);
            return invocacao.callRealMethod();
        }).when(contaDAO).transferirComTransacao(any(), any(), any());

        try (var executor = Executors.newSingleThreadExecutor()) {
            var transferencia = executor.submit(() -> assertThrows(ConflitoConcorrenciaException.class,
                    () -> contaService.transferir(CPF_A, CPF_B, BigDecimal.ONE)));
            try {
                aguardar(transferenciaCalculada);
                contaService.encerrarConta(CPF_B, SENHA_CLIENTE);
            } finally {
                contaEncerrada.countDown();
            }
            transferencia.get(15, TimeUnit.SECONDS);
        }
        assertEquals(antes, extrato(CPF_A));
        assertTrue(existe("SELECT EXISTS (SELECT FROM contas WHERE cpf = ? AND encerrada_em IS NOT NULL AND saldo = 0)", CPF_B));
        assertFalse(existe("SELECT EXISTS (SELECT FROM transacoes WHERE cpf_titular = ?)", CPF_B));
        assertFalse(existe("SELECT EXISTS (SELECT FROM usuarios WHERE login = ?)", CPF_B));
    }

    @Test
    void creditoConfirmadoPrimeiroPreservaContaECredencial() throws Exception {
        criarConta(CPF_A, "10.00");
        criarConta(CPF_B, "0.00");
        credencialDAO.criarCliente(CPF_B, SENHA_CLIENTE);
        var senhaConfirmada = new CountDownLatch(1);
        var creditoConfirmado = new CountDownLatch(1);
        doAnswer(invocacao -> {
            senhaConfirmada.countDown();
            aguardar(creditoConfirmado);
            return invocacao.callRealMethod();
        }).when(contaDAO).encerrarSeSaldoZero(CPF_B);

        try (var executor = Executors.newSingleThreadExecutor()) {
            var fechamento = executor.submit(() -> assertThrows(ContaComSaldoException.class,
                    () -> contaService.encerrarConta(CPF_B, SENHA_CLIENTE)));
            try {
                aguardar(senhaConfirmada);
                contaService.transferir(CPF_A, CPF_B, BigDecimal.ONE);
            } finally {
                creditoConfirmado.countDown();
            }
            fechamento.get(15, TimeUnit.SECONDS);
        }
        assertEquals(new BigDecimal("9.00"), contaService.buscarResumoConta(CPF_A).saldo());
        assertEquals(new BigDecimal("1.00"), contaService.buscarResumoConta(CPF_B).saldo());
        assertLancamento(contaService.buscarConta(CPF_B).getHistorico(), TipoTransacao.TRANSFERENCIA_RECEBIDA,
                new BigDecimal("1.00"));
        mvc.perform(get("/contas/me").with(httpBasic(CPF_B, SENHA_CLIENTE))).andExpect(status().isOk());
    }

    @Test
    void trocaDeSenhaConcorrenteValidaOHashAtualizado() throws Exception {
        criarConta(CPF_A, "0.00");
        credencialDAO.criarCliente(CPF_A, SENHA_CLIENTE);
        var senhaGravada = new CountDownLatch(1);
        var segundaTrocaIniciada = new CountDownLatch(1);
        var transacao = new TransactionTemplate(transactionManager);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var primeira = executor.submit(() -> transacao.executeWithoutResult(status -> {
                contaService.alterarSenha(CPF_A, SENHA_CLIENTE, "PrimeiraNovaSenha");
                senhaGravada.countDown();
                aguardar(segundaTrocaIniciada);
            }));
            var segunda = executor.submit(() -> {
                aguardar(senhaGravada);
                segundaTrocaIniciada.countDown();
                return assertThrows(SenhaConfirmacaoInvalidaException.class,
                        () -> contaService.alterarSenha(CPF_A, SENHA_CLIENTE, "SegundaNovaSenha"));
            });
            primeira.get(15, TimeUnit.SECONDS);
            segunda.get(15, TimeUnit.SECONDS);
        }
        mvc.perform(get("/contas/me").with(httpBasic(CPF_A, "PrimeiraNovaSenha"))).andExpect(status().isOk());
        mvc.perform(get("/contas/me").with(httpBasic(CPF_A, "SegundaNovaSenha"))).andExpect(status().isUnauthorized());
        assertThrows(SenhaConfirmacaoInvalidaException.class,
                () -> contaService.encerrarConta(CPF_A, SENHA_CLIENTE));
    }

    @Test
    void encerramentoRevogaCredencialMesmoComTrocaJaIniciada() throws Exception {
        criarConta(CPF_A, "0.00");
        credencialDAO.criarCliente(CPF_A, SENHA_CLIENTE);
        var confirmacaoConcluida = new CountDownLatch(1);
        var trocaIniciada = new CountDownLatch(1);
        doAnswer(invocacao -> {
            confirmacaoConcluida.countDown();
            aguardar(trocaIniciada);
            return invocacao.callRealMethod();
        }).when(contaDAO).encerrarSeSaldoZero(CPF_A);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var fechamento = executor.submit(() -> contaService.encerrarConta(CPF_A, SENHA_CLIENTE));
            var troca = executor.submit(() -> {
                aguardar(confirmacaoConcluida);
                trocaIniciada.countDown();
                return assertThrows(ContaNaoEncontradaException.class,
                        () -> contaService.alterarSenha(CPF_A, SENHA_CLIENTE, "PrimeiraNovaSenha"));
            });
            fechamento.get(15, TimeUnit.SECONDS);
            troca.get(15, TimeUnit.SECONDS);
        }
        assertFalse(existe("SELECT EXISTS (SELECT FROM usuarios WHERE login = ?)", CPF_A));
        assertTrue(contaDAO.buscarPorCpf(CPF_A).isEmpty());
        assertTrue(existe("SELECT EXISTS (SELECT FROM enderecos WHERE cpf_titular = ?)", CPF_A));
    }

    @Test
    void patchSoDeEnderecoDisputaVersaoDaConta() throws Exception {
        criarConta(CPF_A, "0.00");
        Endereco enderecoSalvo = new Endereco("20040020", "Rua Um", "Centro", "Rio de Janeiro", "RJ");
        Endereco enderecoObsoleto = new Endereco("30140071", "Rua Dois", "Centro", "Belo Horizonte", "MG");
        var contaCarregada = new CountDownLatch(1);
        var atualizacaoConfirmada = new CountDownLatch(1);
        var transacao = new TransactionTemplate(transactionManager);
        try (var executor = Executors.newSingleThreadExecutor()) {
            var patchObsoleto = executor.submit(() -> assertThrows(OptimisticLockingFailureException.class,
                    () -> transacao.executeWithoutResult(status -> {
                        contaService.buscarConta(CPF_A);
                        contaCarregada.countDown();
                        aguardar(atualizacaoConfirmada);
                        contaDAO.atualizarCadastro(CPF_A, null, null, enderecoObsoleto);
                    })));
            try {
                aguardar(contaCarregada);
                contaDAO.atualizarCadastro(CPF_A, null, null, enderecoSalvo);
            } finally {
                atualizacaoConfirmada.countDown();
            }
            patchObsoleto.get(15, TimeUnit.SECONDS);
        }
        assertEquals(enderecoSalvo, contaService.buscarConta(CPF_A).getEndereco());
    }

    @Test
    void limiteViraAMeiaNoiteDeSaoPauloAposRelerContaComJvmUtc() {
        TimeZone fusoOriginal = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            var antes = Instant.parse("2026-05-03T02:59:59Z");
            var depois = antes.plusSeconds(2);
            var horarioAntes = LocalDateTime.of(2026, 5, 2, 23, 59, 59);
            var horarioDepois = LocalDateTime.of(2026, 5, 3, 0, 0, 1);
            var limite = new BigDecimal("2000.00");
            var centavo = new BigDecimal("0.01");

            when(relogioBancario.instant()).thenReturn(antes);
            criarConta(CPF_A, "5000.00");
            contaService.sacar(CPF_A, limite);
            var antesDaVirada = contaService.buscarConta(CPF_A);
            assertEquals(limite, antesDaVirada.getValorSaquesHoje());
            assertEquals(horarioAntes, antesDaVirada.getHistorico().getLast().getDataHora());
            assertThrows(SaldoInsuficienteException.class, () -> contaService.sacar(CPF_A, centavo));

            when(relogioBancario.instant()).thenReturn(depois);
            assertEquals(0, contaService.buscarConta(CPF_A).getValorSaquesHoje().signum());
            contaService.sacar(CPF_A, limite);
            var depoisDaVirada = contaService.buscarConta(CPF_A);
            assertEquals(limite, depoisDaVirada.getValorSaquesHoje());
            assertEquals(new BigDecimal("1000.00"), depoisDaVirada.getSaldo());
            assertEquals(List.of(horarioAntes, horarioDepois),
                    depoisDaVirada.getHistorico().stream().map(Transacao::getDataHora).toList());
            assertThrows(SaldoInsuficienteException.class, () -> contaService.sacar(CPF_A, centavo));
        } finally {
            TimeZone.setDefault(fusoOriginal);
        }
    }

    @Test
    void transferenciaComCentavosPersisteSaldosELancamentos() {
        criarConta(CPF_A, "100.01");
        criarConta(CPF_B, "30.02");
        BigDecimal valor = new BigDecimal("12.34");

        var resumo = contaService.transferir(CPF_A, CPF_B, valor);

        var origem = contaService.buscarConta(CPF_A);
        var destino = contaService.buscarConta(CPF_B);
        assertEquals(CPF_A, resumo.cpf());
        assertEquals(new BigDecimal("87.67"), resumo.saldo());
        assertEquals(new BigDecimal("87.67"), origem.getSaldo());
        assertEquals(new BigDecimal("42.36"), destino.getSaldo());
        assertLancamento(origem.getHistorico(), TipoTransacao.TRANSFERENCIA_ENVIADA, valor);
        assertLancamento(destino.getHistorico(), TipoTransacao.TRANSFERENCIA_RECEBIDA, valor);
    }

    @Test
    void estouroDePrecisaoReverteTransferenciaNasDuasContas() throws Exception {
        var origem = criarConta(CPF_A, "100.00");
        var destino = criarConta(CPF_B, "9999999999999.99");
        credencialDAO.criarCliente(CPF_A, SENHA_CLIENTE);
        var momento = LocalDateTime.of(2026, 1, 2, 3, 4, 5, 123456000);
        contaDAO.movimentarComTransacao(origem,
                List.of(new Transacao(TipoTransacao.ABERTURA_CONTA, origem.getSaldo(), momento)));
        contaDAO.movimentarComTransacao(destino,
                List.of(new Transacao(TipoTransacao.ABERTURA_CONTA, destino.getSaldo(), momento)));
        ExtratoResponse origemAntes = extrato(CPF_A);
        ExtratoResponse destinoAntes = extrato(CPF_B);

        var resposta = mvc.perform(post("/transferencias")
                        .with(httpBasic(CPF_A, SENHA_CLIENTE))
                        .contentType("application/json")
                        .content("""
                                {"cpfDestino":"%s","valor":0.01,"senha":"%s"}
                                """.formatted(CPF_B, SENHA_CLIENTE)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andReturn();
        var falha = assertInstanceOf(DataIntegrityViolationException.class, resposta.getResolvedException());

        assertEquals("22003", assertInstanceOf(SQLException.class, falha.getMostSpecificCause()).getSQLState());
        assertEquals(origemAntes, extrato(CPF_A));
        assertEquals(destinoAntes, extrato(CPF_B));
    }

    @Test
    void doisSaquesConcorrentesPersistemUmSoERespeitamLimiteNaNovaTentativa() throws Exception {
        criarConta(CPF_A, "5000.00");
        credencialDAO.criarCliente(CPF_A, SENHA_CLIENTE);
        BigDecimal valor = new BigDecimal("1200.00");
        CountDownLatch saquesValidados = new CountDownLatch(2);
        doAnswer(invocacao -> {
            saquesValidados.countDown();
            assertTrue(saquesValidados.await(10, TimeUnit.SECONDS));
            return invocacao.callRealMethod();
        }).when(contaDAO).movimentarComTransacao(any(), anyList());

        try (var executor = Executors.newFixedThreadPool(2)) {
            var tarefas = List.of(executor.submit(() -> tentarSaque(valor)),
                    executor.submit(() -> tentarSaque(valor)));
            int sucessos = 0;
            for (var tarefa : tarefas) {
                var resposta = tarefa.get(15, TimeUnit.SECONDS);
                if (resposta.getResolvedException() == null) {
                    status().isOk().match(resposta);
                    jsonPath("$.saldo").value(3800.00).match(resposta);
                    sucessos++;
                } else {
                    status().isConflict().match(resposta);
                    jsonPath("$.status").value(409).match(resposta);
                    assertInstanceOf(ConflitoConcorrenciaException.class, resposta.getResolvedException());
                }
            }
            assertEquals(1, sucessos);
        }

        var conta = contaService.buscarConta(CPF_A);
        assertEquals(new BigDecimal("3800.00"), conta.getSaldo());
        assertEquals(valor, conta.getValorSaquesHoje());
        assertLancamento(conta.getHistorico(), TipoTransacao.SAQUE, valor);

        var antes = extrato(CPF_A);
        var falha = assertThrows(SaldoInsuficienteException.class, () -> contaService.sacar(CPF_A, valor));
        assertTrue(falha.getMessage().contains("Limite diário de saque"));
        assertEquals(antes, extrato(CPF_A));
    }

    @Test
    void excluirContaZeradaRemoveEnderecoECredencial() throws Exception {
        criarConta(CPF_A, "0.00");
        credencialDAO.criarCliente(CPF_A, SENHA_CLIENTE);
        assertTrue(existe("SELECT EXISTS (SELECT FROM enderecos WHERE cpf_titular = ?)", CPF_A));
        mvc.perform(get("/contas/me").with(httpBasic(CPF_A, SENHA_CLIENTE)))
                .andExpect(status().isOk());

        mvc.perform(delete("/contas/admin/{cpf}", CPF_A).with(httpBasic("admin", SENHA_ADMIN)))
                .andExpect(status().isNoContent());

        assertTrue(contaDAO.buscarPorCpf(CPF_A).isEmpty());
        assertFalse(existe("SELECT EXISTS (SELECT FROM enderecos WHERE cpf_titular = ?)", CPF_A));
        assertFalse(existe("SELECT EXISTS (SELECT FROM usuarios WHERE login = ?)", CPF_A));
        mvc.perform(get("/contas/me").with(httpBasic(CPF_A, SENHA_CLIENTE)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void chaveEstrangeiraImpedeExclusaoDiretaDeContaComTransacoes() {
        criarConta(CPF_A, "10.00");
        contaService.sacar(CPF_A, new BigDecimal("10.00"));
        var antes = extrato(CPF_A);

        var falha = assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("DELETE FROM contas WHERE cpf = ?", CPF_A));

        assertEquals("23001", assertInstanceOf(SQLException.class, falha.getMostSpecificCause()).getSQLState());
        assertEquals(antes, extrato(CPF_A));
    }

    @Test
    void extratoPaginadoOrdenaPorDataEIdEmOrdemDecrescente() throws Exception {
        var conta = criarConta(CPF_A, "100.00");
        var momento = LocalDateTime.of(2026, 1, 2, 3, 4);
        contaDAO.movimentarComTransacao(conta, List.of(
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("1.01"), momento),
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("2.02"), momento.minusHours(1)),
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("3.03"), momento),
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("4.04"), momento.plusHours(1))));

        var admin = httpBasic("admin", SENHA_ADMIN);
        mvc.perform(get("/contas/admin/{cpf}/extrato", CPF_A).param("pagina", "0").param("tamanho", "2").with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.totalDePaginas").value(2))
                .andExpect(jsonPath("$.transacoes[*].valor").value(contains(4.04, 3.03)));
        mvc.perform(get("/contas/admin/{cpf}/extrato", CPF_A).param("pagina", "1").param("tamanho", "2").with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.transacoes[*].valor").value(contains(1.01, 2.02)));
    }

    @Test
    void carteiraPaginadaOrdenaPorSaldoDecrescenteECpfCrescente() throws Exception {
        criarConta(CPF_C, "500.00");
        criarConta(CPF_B, "500.00");
        criarConta(CPF_A, "501.00");

        var admin = httpBasic("admin", SENHA_ADMIN);
        mvc.perform(get("/contas").param("pagina", "0").param("tamanho", "2").with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.totalDePaginas").value(2))
                .andExpect(jsonPath("$.itens[*].cpf").value(contains(CPF_A, CPF_B)));
        mvc.perform(get("/contas").param("pagina", "1").param("tamanho", "2").with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.itens[*].cpf").value(contains(CPF_C)));
    }

    @Test
    void planoDoExtratoUsaIndiceComCemMilLancamentos() {
        jdbc.update("""
                INSERT INTO contas (cpf, titular, email, tipo)
                SELECT lpad(n::text, 11, '0'), 'Conta fictícia', n || '@example.com', 'CORRENTE'
                FROM generate_series(1, 500) AS n
                """);
        jdbc.update("""
                INSERT INTO transacoes (cpf_titular, tipo, valor, data_hora)
                SELECT c.cpf, 'DEPOSITO', 1.01, TIMESTAMP '2026-01-01 12:00:00' + n * INTERVAL '1 second'
                FROM contas c CROSS JOIN generate_series(1, 200) AS n
                """);
        jdbc.execute("ANALYZE transacoes");

        assertEquals(100_000L, jdbc.queryForObject("SELECT count(*) FROM transacoes", Long.class));
        String plano = String.join("\n", jdbc.queryForList("""
                EXPLAIN (ANALYZE, BUFFERS)
                SELECT id, cpf_titular, tipo, valor, data_hora
                FROM transacoes
                WHERE cpf_titular = ?
                ORDER BY data_hora DESC, id DESC
                OFFSET ? ROWS FETCH FIRST ? ROWS ONLY
                """, String.class, "00000000042", 20, 20));
        System.out.println("Plano do extrato: 500 contas, 200 lançamentos por conta, página 1 de 20 itens.");
        System.out.println(plano);
        assertTrue(plano.contains("idx_transacoes_cpf_data_id"), plano);
    }

    private ContaCorrente criarConta(String cpf, String saldo) {
        Endereco endereco = new Endereco("01001000", "Praça da Sé", "Sé", "São Paulo", "SP");
        var conta = new ContaCorrente("Cliente fictício", new BigDecimal(saldo), cpf,
                cpf + "@example.com", endereco);
        contaDAO.salvar(conta);
        return conta;
    }

    private ExtratoResponse extrato(String cpf) {
        return ExtratoMapper.de(contaService.buscarConta(cpf));
    }

    private MvcResult tentarSaque(BigDecimal valor) throws Exception {
        return mvc.perform(post("/contas/me/saques")
                        .with(httpBasic(CPF_A, SENHA_CLIENTE))
                        .contentType("application/json")
                        .content("""
                                {"valor":%s,"senha":"%s"}
                                """.formatted(valor.toPlainString(), SENHA_CLIENTE)))
                .andReturn();
    }

    private boolean existe(String consulta, String cpf) {
        return Boolean.TRUE.equals(jdbc.queryForObject(consulta, Boolean.class, cpf));
    }

    private void aguardar(CountDownLatch marco) {
        try {
            assertTrue(marco.await(10, TimeUnit.SECONDS));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Teste concorrente interrompido", ex);
        }
    }

    private void assertLancamento(List<Transacao> historico, TipoTransacao tipo, BigDecimal valor) {
        assertEquals(1, historico.size());
        assertEquals(tipo, historico.getFirst().getTipo());
        assertEquals(valor, historico.getFirst().getValor());
    }
}
