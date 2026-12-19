package br.com.sistemabanco.infrastructure.security;

import br.com.sistemabanco.application.ContaService;
import br.com.sistemabanco.domain.exception.ContaNaoEncontradaException;
import br.com.sistemabanco.domain.exception.ServicoCepException;
import br.com.sistemabanco.domain.model.ContaCorrente;
import br.com.sistemabanco.domain.model.Endereco;
import br.com.sistemabanco.domain.repository.ContaDAO;
import br.com.sistemabanco.domain.repository.CredencialDAO;
import br.com.sistemabanco.domain.service.CepService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@SpringBootTest(properties = {
        "banco.saldo-simulado.habilitado=true",
        "banco.deposito-simulado.habilitado=true"
})
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SegurancaIntegracaoTest {

    private static final String CPF_A = "52998224725";   // só leitura
    private static final String CPF_B = "11144477735";   // só leitura e destino de transferência
    private static final String CPF_C = "12345678909";   // recebe um depósito
    private static final String CPF_D = "39053344705";   // origem de uma transferência
    private static final String CPF_NOVO = "15350946056"; // criado pelo cadastro público

    private static final String SENHA_CLIENTE = "SenhaCliente#1";
    private static final String SENHA_ADMIN = "SenhaAdmin#1";

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private ContaDAO contaDAO;

    @Autowired
    private ContaService contaService;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private CredencialDAO credencialDAO;

    @Autowired
    private UsuarioJpaRepository usuarioRepository;

    @MockitoSpyBean
    private PasswordEncoder passwordEncoder;

    @MockitoBean(name = "relogioTentativas")
    private Clock relogio;

    private long agora;

    @MockitoBean
    private CepService cepService;

    private MockMvc mvc;

    @BeforeAll
    void prepararDados() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(springSecurity())
                .build();

        criarCliente(CPF_A, "Cliente A", "a@example.com");
        criarCliente(CPF_B, "Cliente B", "b@example.com");
        criarCliente(CPF_C, "Cliente C", "c@example.com");
        criarCliente(CPF_D, "Cliente D", "d@example.com");

        usuarioRepository.save(
                new UsuarioEntity("admin", passwordEncoder.encode(SENHA_ADMIN), Papel.ADMIN, null));
    }

    @BeforeEach
    void iniciarJanela() {
        agora += Duration.ofMinutes(10).toMillis();
        when(relogio.millis()).thenAnswer(ignorado -> agora);
    }

    // ---- autenticação ----

    @Test
    void encerramentoExigeConfirmacaoDaSenha() throws Exception {
        mvc.perform(delete("/contas/me").with(httpBasic(CPF_A, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/contas/me").with(httpBasic(CPF_A, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"senhaAtual":"SenhaErrada"}
                                """))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("SENHA_CONFIRMACAO_INVALIDA"));
        assertTrue(contaDAO.buscarPorCpf(CPF_A).isPresent());
    }

    @Test
    void autoatendimentoExigeClienteEAOrigemExternaNaoGanhaPermissao() throws Exception {
        var rotas = List.of(patch("/contas/me"), patch("/contas/me/senha"), delete("/contas/me"));
        for (var rota : rotas) {
            mvc.perform(rota.contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(rota.with(httpBasic("admin", SENHA_ADMIN)))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(options("/contas/me")
                        .header("Origin", "https://externo.example")
                        .header("Access-Control-Request-Method", "DELETE"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void patchAtualizaApenasCamposEnviadosDaContaAutenticada() throws Exception {
        String cpf = "49272831008";
        criarCliente(cpf, "Cliente Cadastro", "cadastro@example.com");
        var outroCliente = contaService.buscarResumoConta(CPF_B);
        var antes = contaService.buscarConta(cpf);
        for (String corpo : new String[]{"{}", "null", "{\"titular\":null}", "{\"titular\":false}",
                "{\"email\":\" \"}", "{\"cpf\":\"" + CPF_B + "\"}", "{\"saldo\":0}", "{\"tipo\":\"POUPANCA\"}"}) {
            mvc.perform(patch("/contas/me").with(httpBasic(cpf, SENHA_CLIENTE))
                            .contentType(MediaType.APPLICATION_JSON).content(corpo))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(patch("/contas/me").with(httpBasic(cpf, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"titular\":\"Marina Exemplo\"}"))
                .andExpect(status().isNoContent());
        var parcial = contaService.buscarConta(cpf);
        assertEquals("Marina Exemplo", parcial.getTitular());
        assertEquals(antes.getEmail(), parcial.getEmail());
        assertEquals(antes.getEndereco(), parcial.getEndereco());

        Endereco novoEndereco = new Endereco("20040020", "Rua Exemplo", "Centro", "Rio de Janeiro", "RJ");
        when(cepService.buscarEnderecoPorCep("20040-020"))
                .thenThrow(new ServicoCepException("Falha de teste")).thenReturn(novoEndereco);
        String dados = "{\"email\":\"marina@example.com\",\"cep\":\"20040-020\"}";
        mvc.perform(patch("/contas/me").with(httpBasic(cpf, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON).content(dados))
                .andExpect(status().isBadGateway());
        assertEquals(antes.getEmail(), contaService.buscarConta(cpf).getEmail());
        mvc.perform(patch("/contas/me").with(httpBasic(cpf, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON).content(dados))
                .andExpect(status().isNoContent());
        var depois = contaService.buscarConta(cpf);
        assertEquals("marina@example.com", depois.getEmail());
        assertEquals(novoEndereco, depois.getEndereco());
        assertEquals(antes.getSaldo(), depois.getSaldo());
        assertEquals(outroCliente, contaService.buscarResumoConta(CPF_B));
    }

    @Test
    void trocaSenhaAplicaCotaELimiteEmBytesERevogaASenhaAntiga() throws Exception {
        String cpf = "28447159825";
        criarCliente(cpf, "Cliente Senha", "senha@example.com");
        String senhaNova = "é".repeat(36);
        mvc.perform(patch("/contas/me/senha").with(httpBasic(cpf, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"senhaAtual\":\"" + SENHA_CLIENTE + "\",\"novaSenha\":\"" + senhaNova + "x\"}"))
                .andExpect(status().isBadRequest());
        String corpoIncorreto = "{\"senhaAtual\":\"SenhaErrada\",\"novaSenha\":\"NovaSenhaValida\"}";
        for (int tentativa = 0; tentativa < 5; tentativa++) {
            mvc.perform(patch("/contas/me/senha").with(httpBasic(cpf, SENHA_CLIENTE))
                            .contentType(MediaType.APPLICATION_JSON).content(corpoIncorreto))
                    .andExpect(status().isUnprocessableContent());
        }
        String corpo = "{\"senhaAtual\":\"" + SENHA_CLIENTE + "\",\"novaSenha\":\"" + senhaNova + "\"}";
        mvc.perform(patch("/contas/me/senha").with(httpBasic(cpf, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().is(429))
                .andExpect(header().exists("Retry-After"));
        agora += Duration.ofMinutes(5).toMillis();
        mvc.perform(patch("/contas/me/senha").with(httpBasic(cpf, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isNoContent());
        mvc.perform(get("/contas/me").with(httpBasic(cpf, SENHA_CLIENTE))).andExpect(status().isUnauthorized());
        mvc.perform(get("/contas/me").with(httpBasic(cpf, senhaNova))).andExpect(status().isOk());
    }

    @Test
    void encerramentoPreservaHistoricoEImpedeAcessoEMovimentacoes() throws Exception {
        String cpf = "93541134780";
        contaDAO.salvar(new ContaCorrente("Cliente Encerramento", BigDecimal.TEN, cpf, "fechar@example.com", null));
        credencialDAO.criarCliente(cpf, SENHA_CLIENTE);
        String corpo = "{\"senhaAtual\":\"" + SENHA_CLIENTE + "\"}";
        mvc.perform(delete("/contas/me").with(httpBasic(cpf, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isConflict());
        mvc.perform(get("/contas/me").with(httpBasic(cpf, SENHA_CLIENTE))).andExpect(status().isOk());
        contaService.sacar(cpf, BigDecimal.TEN);
        String consulta = "SELECT id FROM transacoes WHERE cpf_titular = ? ORDER BY id";
        var lancamentos = jdbc.queryForList(consulta, Integer.class, cpf);
        assertEquals(1, lancamentos.size());
        long contasAtivas = contaDAO.contarContas();
        mvc.perform(delete("/contas/me").with(httpBasic(cpf, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isNoContent());
        assertEquals(lancamentos, jdbc.queryForList(consulta, Integer.class, cpf));
        assertEquals(contasAtivas - 1, contaDAO.contarContas());
        assertTrue(usuarioRepository.findById(cpf).isEmpty());
        mvc.perform(get("/contas/me").with(httpBasic(cpf, SENHA_CLIENTE))).andExpect(status().isUnauthorized());
        mvc.perform(post("/contas/me/depositos").with(httpBasic(cpf, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"valor\":1}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/transferencias").with(httpBasic(CPF_B, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cpfDestino\":\"" + cpf + "\",\"valor\":1,\"senha\":\"" + SENHA_CLIENTE + "\"}"))
                .andExpect(status().isNotFound());
        assertThrows(ContaNaoEncontradaException.class, () -> contaService.depositar(cpf, BigDecimal.ONE));
        assertThrows(ContaNaoEncontradaException.class, () -> contaService.sacar(cpf, BigDecimal.ONE));
        assertThrows(ContaNaoEncontradaException.class, () -> contaService.transferir(cpf, CPF_B, BigDecimal.ONE));
        mvc.perform(post("/contas").contentType(MediaType.APPLICATION_JSON).content(cadastroComSenha(cpf, SENHA_CLIENTE)))
                .andExpect(status().isConflict());
    }

    @Test
    void semCredencialDeveRetornar401() throws Exception {
        mvc.perform(get("/contas/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void comSenhaErradaDeveRetornar401() throws Exception {
        mvc.perform(get("/contas/me").with(httpBasic(CPF_A, "senha-errada")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void falhaDeLoginNaoDeveAbrirDesafioBasicDoNavegador() throws Exception {
        mvc.perform(get("/contas").with(httpBasic("admin", "senha-errada")))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("WWW-Authenticate"));
    }

    @Test
    void comUsuarioInexistenteDeveRetornarOMesmo401() throws Exception {
        // Mesma resposta de "senha errada": quem tenta não descobre quais CPFs têm conta.
        mvc.perform(get("/contas/me").with(httpBasic("00000000191", "qualquer-senha")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void normalizaCpfParaBloquearPorIdentificadorMesmoComOrigensDiferentes() throws Exception {
        for (int tentativa = 0; tentativa < 5; tentativa++) {
            String login = tentativa % 2 == 0 ? CPF_A : "529.982.247-25";
            String origem = "192.0.2." + (tentativa + 1);
            mvc.perform(get("/contas/me").with(httpBasic(login, "credencial-incorreta"))
                            .with(request -> { request.setRemoteAddr(origem); return request; }))
                    .andExpect(status().isUnauthorized());
        }

        mvc.perform(get("/contas/me").with(httpBasic(CPF_A, SENHA_CLIENTE)))
                .andExpect(status().is(429))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("Retry-After", "300"));

        agora += Duration.ofMillis(299_500).toMillis();
        mvc.perform(get("/contas/me").with(httpBasic("529.982.247-25", SENHA_CLIENTE)))
                .andExpect(status().is(429))
                .andExpect(header().string("Retry-After", "1"));

        agora += 500;
        mvc.perform(get("/contas/me").with(httpBasic(CPF_A, SENHA_CLIENTE)))
                .andExpect(status().isOk());
    }

    @Test
    void autenticacoesValidasRepetidasNaoConsomemCota() throws Exception {
        for (int tentativa = 0; tentativa < 21; tentativa++) {
            mvc.perform(get("/contas/me").with(httpBasic(CPF_A, SENHA_CLIENTE)))
                    .andExpect(status().isOk());
        }
        mvc.perform(get("/contas").with(httpBasic("admin", SENHA_ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void administradorTambemTemLimitePorIdentificador() throws Exception {
        for (int tentativa = 0; tentativa < 5; tentativa++) {
            mvc.perform(get("/contas").with(httpBasic("admin", "credencial-incorreta")))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(get("/contas").with(httpBasic("admin", SENHA_ADMIN)))
                .andExpect(status().is(429))
                .andExpect(header().string("Retry-After", "300"));
    }

    @Test
    void falhasDeIdentificadoresDiferentesConsomemCotaDaOrigemSemConfiarEmForwarded() throws Exception {
        String falhaDeSenha = mvc.perform(get("/contas/me").with(httpBasic(CPF_A, "credencial-incorreta")))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        for (int tentativa = 1; tentativa < 20; tentativa++) {
            mvc.perform(get("/contas/me").with(httpBasic("inexistente-" + tentativa, "credencial-incorreta"))
                            .header("X-Forwarded-For", "192.0.2." + tentativa))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().string(falhaDeSenha));
        }

        mvc.perform(get("/contas").with(httpBasic("admin", SENHA_ADMIN))
                        .header("Forwarded", "for=192.0.2.100"))
                .andExpect(status().is(429))
                .andExpect(header().string("Retry-After", "300"));
        mvc.perform(get("/contas").with(httpBasic("admin", SENHA_ADMIN))
                        .with(request -> { request.setRemoteAddr("192.0.2.100"); return request; }))
                .andExpect(status().isOk());
    }

    // ---- o cliente só enxerga a própria conta ----

    @Test
    void clienteSoEnxergaAPropriaConta() throws Exception {
        mvc.perform(get("/contas/me").with(httpBasic(CPF_A, SENHA_CLIENTE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpf").value(CPF_A));

        mvc.perform(get("/contas/me").with(httpBasic(CPF_B, SENHA_CLIENTE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpf").value(CPF_B));
    }

    @Test
    void rotasAntigasPorCpfEstaoNegadas() throws Exception {
        // Não existe mais rota em que o cliente informe o CPF na URL.
        mvc.perform(get("/contas/" + CPF_B).with(httpBasic(CPF_A, SENHA_CLIENTE)))
                .andExpect(status().isForbidden());

        mvc.perform(post("/contas/" + CPF_B + "/saques")
                        .with(httpBasic(CPF_A, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\":10.00}"))
                .andExpect(status().isForbidden());
    }

    // ---- papéis ----

    @Test
    void clienteNaoAcessaRotasDeAdmin() throws Exception {
        mvc.perform(get("/contas").with(httpBasic(CPF_A, SENHA_CLIENTE)))
                .andExpect(status().isForbidden());

        mvc.perform(get("/contas/admin/" + CPF_B).with(httpBasic(CPF_A, SENHA_CLIENTE)))
                .andExpect(status().isForbidden());

        mvc.perform(delete("/contas/admin/" + CPF_B).with(httpBasic(CPF_A, SENHA_CLIENTE)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminNaoUsaRotasDoCliente() throws Exception {
        mvc.perform(get("/contas/me").with(httpBasic("admin", SENHA_ADMIN)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminListaContas() throws Exception {
        mvc.perform(get("/contas").with(httpBasic("admin", SENHA_ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens").isArray());
    }

    @Test
    void adminConsultaContaPorCpf() throws Exception {
        mvc.perform(get("/contas/admin/" + CPF_B).with(httpBasic("admin", SENHA_ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpf").value(CPF_B));
    }

    // ---- operações do cliente ----

    @Test
    void clienteDepositaNaPropriaConta() throws Exception {
        mvc.perform(post("/contas/me/depositos")
                        .with(httpBasic(CPF_C, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\":100.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpf").value(CPF_C))
                .andExpect(jsonPath("$.saldo").value(1100.00));
    }

    @Test
    void transferenciaDebitaOClienteLogado() throws Exception {
        mvc.perform(post("/transferencias")
                        .with(httpBasic(CPF_D, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cpfDestino\":\"" + CPF_B + "\",\"valor\":100.00,\"senha\":\"" + SENHA_CLIENTE + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpf").value(CPF_D))
                .andExpect(jsonPath("$.saldo").value(900.00));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/contas/me/saques", "/transferencias"})
    void exigeSenhaNaoVaziaParaMovimentar(String rota) throws Exception {
        for (String campoSenha : new String[]{"", ",\"senha\":\"  \""}) {
            mvc.perform(post(rota)
                            .with(httpBasic(CPF_D, SENHA_CLIENTE))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(corpoMovimentacao(rota, campoSenha)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("senha atual")));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/contas/me/saques", "/transferencias"})
    void senhaDeConfirmacaoIncorretaPreservaSaldoEExtrato(String rota) throws Exception {
        String origemAntes = extratoPersistido(CPF_D);
        String destinoAntes = extratoPersistido(CPF_B);

        mvc.perform(post(rota)
                        .with(httpBasic(CPF_D, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoMovimentacao(rota, ",\"senha\":\"confirmacao-incorreta\"")))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.codigo").value("SENHA_CONFIRMACAO_INVALIDA"))
                .andExpect(content().string(not(containsString("confirmacao-incorreta"))));

        // O extrato inclui o saldo e todos os lançamentos, consultados novamente após a resposta.
        assertEquals(origemAntes, extratoPersistido(CPF_D));
        assertEquals(destinoAntes, extratoPersistido(CPF_B));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/contas/me/saques", "/transferencias"})
    void confirmacaoCorretaNaoSubstituiAutenticacaoBasic(String rota) throws Exception {
        mvc.perform(post(rota)
                        .with(httpBasic(CPF_D, "credencial-incorreta"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoMovimentacao(rota, ",\"senha\":\"" + SENHA_CLIENTE + "\"")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void confirmacoesCompartilhamCotaEBloqueioPreservaAsDuasContas() throws Exception {
        String origemAntes = extratoPersistido(CPF_D);
        String destinoAntes = extratoPersistido(CPF_B);
        for (int tentativa = 0; tentativa < 5; tentativa++) {
            String rota = tentativa % 2 == 0 ? "/contas/me/saques" : "/transferencias";
            mvc.perform(post(rota).with(httpBasic(CPF_D, SENHA_CLIENTE))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(corpoMovimentacao(rota, ",\"senha\":\"confirmacao-incorreta\"")))
                    .andExpect(status().is(422))
                    .andExpect(jsonPath("$.codigo").value("SENHA_CONFIRMACAO_INVALIDA"));
        }

        clearInvocations(passwordEncoder);
        for (String rota : new String[]{"/contas/me/saques", "/transferencias"}) {
            mvc.perform(post(rota).with(httpBasic(CPF_D, SENHA_CLIENTE))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(corpoMovimentacao(rota, ",\"senha\":\"" + SENHA_CLIENTE + "\"")))
                    .andExpect(status().is(429))
                    .andExpect(header().string("Retry-After", "300"));
        }
        // Só o HTTP Basic deve verificar o hash em cada requisição bloqueada.
        verify(passwordEncoder, times(2)).matches(eq(SENHA_CLIENTE), anyString());
        assertEquals(origemAntes, extratoPersistido(CPF_D));
        assertEquals(destinoAntes, extratoPersistido(CPF_B));

        agora += Duration.ofMinutes(5).toMillis();
        mvc.perform(post("/contas/me/saques").with(httpBasic(CPF_D, SENHA_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoMovimentacao("/contas/me/saques", ",\"senha\":\"confirmacao-incorreta\"")))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.codigo").value("SENHA_CONFIRMACAO_INVALIDA"));
    }

    private String corpoMovimentacao(String rota, String campoSenha) {
        String destino = rota.equals("/transferencias") ? ",\"cpfDestino\":\"" + CPF_B + "\"" : "";
        return "{\"valor\":25.50" + destino + campoSenha + "}";
    }

    private String extratoPersistido(String cpf) throws Exception {
        return extratoPersistido(cpf, SENHA_CLIENTE);
    }

    private String extratoPersistido(String cpf, String senha) throws Exception {
        return mvc.perform(get("/contas/me/extrato").with(httpBasic(cpf, senha)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    // ---- cadastro público ----

    @Test
    void cadastroPublicoCriaAContaEACredencial() throws Exception {
        when(cepService.buscarEnderecoPorCep(any()))
                .thenReturn(new Endereco("01001000", "Praca da Se", "Se", "Sao Paulo", "SP"));

        mvc.perform(post("/contas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titular":"Cliente Novo","cpf":"15350946056","email":"novo@example.com",
                                 "cep":"01001000","tipo":"CORRENTE","saldoInicial":50.00,"senha":"SenhaNova#1"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cpf").value(CPF_NOVO));

        // A senha informada no cadastro já serve para entrar.
        mvc.perform(get("/contas/me/extrato").with(httpBasic(CPF_NOVO, "SenhaNova#1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(50.00))
                .andExpect(jsonPath("$.transacoes[0].tipo").value("ABERTURA_CONTA"));
    }

    @Test
    void cadastroRejeitaSenhaAcimaDe72BytesAntesDoViaCep() throws Exception {
        String cpf = "00000000191";
        String senhaAcimaDoLimite = "é".repeat(36) + "x";
        mvc.perform(post("/contas").contentType(MediaType.APPLICATION_JSON)
                        .content(cadastroComSenha(cpf, senhaAcimaDoLimite)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("72 bytes")))
                .andExpect(content().string(not(containsString(senhaAcimaDoLimite))));

        verifyNoInteractions(cepService);
        assertTrue(contaDAO.buscarPorCpf(cpf).isEmpty());
        assertTrue(usuarioRepository.findById(cpf).isEmpty());
    }

    @Test
    void senhaDe72BytesFuncionaEConfirmacaoAcimaDoLimitePreservaExtratos() throws Exception {
        String cpf = "24614182097";
        String senhaNoLimite = "é".repeat(36);
        String senhaAcimaDoLimite = senhaNoLimite + "x";
        when(cepService.buscarEnderecoPorCep(any()))
                .thenReturn(new Endereco("01001000", "Praça da Sé", "Sé", "São Paulo", "SP"));

        mvc.perform(post("/contas").contentType(MediaType.APPLICATION_JSON)
                        .content(cadastroComSenha(cpf, senhaNoLimite)))
                .andExpect(status().isCreated());

        String origemAntes = extratoPersistido(cpf, senhaNoLimite);
        String destinoAntes = extratoPersistido(CPF_B);
        for (String rota : new String[]{"/contas/me/saques", "/transferencias"}) {
            mvc.perform(post(rota).with(httpBasic(cpf, senhaNoLimite))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(corpoMovimentacao(rota, ",\"senha\":\"" + senhaAcimaDoLimite + "\"")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("72 bytes")))
                    .andExpect(content().string(not(containsString(senhaAcimaDoLimite))));
            assertEquals(origemAntes, extratoPersistido(cpf, senhaNoLimite));
            assertEquals(destinoAntes, extratoPersistido(CPF_B));
        }

        mvc.perform(get("/contas/me").with(httpBasic(cpf, senhaAcimaDoLimite)))
                .andExpect(status().isUnauthorized());
        for (String rota : new String[]{"/contas/me/saques", "/transferencias"}) {
            mvc.perform(post(rota).with(httpBasic(cpf, senhaNoLimite))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(corpoMovimentacao(rota, ",\"senha\":\"" + senhaNoLimite + "\"")))
                    .andExpect(status().isOk());
        }
    }

    private String cadastroComSenha(String cpf, String senha) {
        return """
                {"titular":"Cliente Teste","cpf":"%s","email":"%s@example.com",
                 "cep":"01001000","tipo":"CORRENTE","saldoInicial":100.00,"senha":"%s"}
                """.formatted(cpf, cpf, senha);
    }

    @Test
    void cadastroBloqueadoNaoConsultaViaCepNemGeraHash() throws Exception {
        for (int tentativa = 0; tentativa < 5; tentativa++) {
            mvc.perform(post("/contas").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest());
        }
        clearInvocations(passwordEncoder);
        mvc.perform(post("/contas").contentType(MediaType.APPLICATION_JSON).content("""
                        {"titular":"Cliente Teste","cpf":"00000000191","email":"teste@example.com",
                         "cep":"01001000","tipo":"CORRENTE","saldoInicial":0,"senha":"SenhaTeste#1"}
                        """))
                .andExpect(status().is(429))
                .andExpect(header().string("Retry-After", "60"));
        verifyNoInteractions(cepService, passwordEncoder);
        assertTrue(contaDAO.buscarPorCpf("00000000191").isEmpty());

        agora += Duration.ofMinutes(1).toMillis();
        mvc.perform(post("/contas").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    // ---- o que é público e o que é negado por padrão ----

    @Test
    void healthEPublico() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    @Test
    void rotaNaoListadaEhNegada() throws Exception {
        mvc.perform(get("/qualquer-coisa").with(httpBasic(CPF_A, SENHA_CLIENTE)))
                .andExpect(status().isForbidden());
    }

    private void criarCliente(String cpf, String titular, String email) {
        Endereco endereco = new Endereco("01001000", "Praca da Se", "Se", "Sao Paulo", "SP");
        contaDAO.salvar(new ContaCorrente(titular, new BigDecimal("1000.00"), cpf, email, endereco));
        credencialDAO.criarCliente(cpf, SENHA_CLIENTE);
    }
}
