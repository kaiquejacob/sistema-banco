package br.com.sistemabanco.integration;

import br.com.sistemabanco.domain.exception.ServicoCepException;
import br.com.sistemabanco.domain.model.ContaCorrente;
import br.com.sistemabanco.domain.model.Endereco;
import br.com.sistemabanco.domain.model.TipoTransacao;
import br.com.sistemabanco.domain.model.Transacao;
import br.com.sistemabanco.domain.repository.ContaDAO;
import br.com.sistemabanco.domain.repository.CredencialDAO;
import br.com.sistemabanco.domain.service.CepService;
import br.com.sistemabanco.infrastructure.security.Papel;
import br.com.sistemabanco.infrastructure.security.UsuarioEntity;
import br.com.sistemabanco.infrastructure.security.UsuarioJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.annotation.DirtiesContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import static org.hamcrest.Matchers.contains;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles({"dev", "test"})
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class FluxoBancarioIntegracaoTest {

    private static final String CPF_DEPOSITO = "52998224725";
    private static final String CPF_SAQUE = "11144477735";
    private static final String CPF_TAXA = "12345678909";
    private static final String CPF_ORIGEM = "39053344705";
    private static final String CPF_DESTINO = "98765432100";
    private static final String CPF_SEM_HISTORICO = "15350946056";
    private static final String CPF_NOVO = "20000000027";

    private static final String SENHA = "SenhaTeste#1";
    private static final String SENHA_ADMIN = "SenhaAdmin#1";

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private ContaDAO contaDAO;

    @Autowired
    private CredencialDAO credencialDAO;

    @Autowired
    private UsuarioJpaRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private CepService cepService;

    private MockMvc mvc;

    @BeforeEach
    void prepararCenario() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(springSecurity())
                .build();

        when(cepService.buscarEnderecoPorCep(any()))
                .thenReturn(new Endereco("01001000", "Praca da Se", "Se", "Sao Paulo", "SP"));

        criarConta(CPF_DEPOSITO, "Cliente Deposito");
        criarConta(CPF_SAQUE, "Cliente Saque");
        criarConta(CPF_TAXA, "Cliente Taxa");
        criarConta(CPF_ORIGEM, "Cliente Origem");
        criarConta(CPF_DESTINO, "Cliente Destino");
        criarConta(CPF_SEM_HISTORICO, "Cliente Sem Historico", BigDecimal.ZERO);

        usuarioRepository.save(
                new UsuarioEntity("admin", passwordEncoder.encode(SENHA_ADMIN), Papel.ADMIN, null)
        );
    }

    @Test
    void perfilDevPreservaAPaginaInicialEADocumentacaoPublica() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("index.html"));
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").isString())
                .andExpect(jsonPath("$.servers[0].url").value("http://localhost"));
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    void swaggerDocumentaOContratoDeAutoatendimento() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.security[0].basicAuth").isArray())
                .andExpect(jsonPath("$.paths['/contas/me'].patch.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/contas/me'].patch.responses['502']").exists())
                .andExpect(jsonPath("$.paths['/contas/me/senha'].patch.responses['422']").exists())
                .andExpect(jsonPath("$.paths['/contas/me/senha'].patch.responses['429']['$ref']")
                        .value("#/components/responses/LimiteDeTentativas"))
                .andExpect(jsonPath("$.paths['/contas/me'].delete.requestBody.required").value(true))
                .andExpect(jsonPath("$.paths['/contas/me'].delete.responses['409']").exists())
                .andExpect(jsonPath("$.components.schemas.AtualizarCadastroRequest.properties.cpf").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.AlterarSenhaRequest.properties.novaSenha.writeOnly").value(true))
                .andExpect(jsonPath("$.components.schemas.EncerrarContaRequest.properties.senhaAtual.format").value("password"))
                .andExpect(jsonPath("$.components.schemas.EncerrarContaRequest.properties.senhaAtual.writeOnly").value(true));
    }

    @Test
    void depositoDeveAumentarSaldoECriarTransacao() throws Exception {
        mvc.perform(post("/contas/me/depositos")
                        .with(httpBasic(CPF_DEPOSITO, SENHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\":250.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpf").value(CPF_DEPOSITO))
                .andExpect(jsonPath("$.saldo").value(1250.00));
    }

    @Test
    void saqueDeveDiminuirSaldoECriarTransacao() throws Exception {
        mvc.perform(post("/contas/me/saques")
                        .with(httpBasic(CPF_SAQUE, SENHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\":100.00,\"senha\":\"" + SENHA + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpf").value(CPF_SAQUE))
                .andExpect(jsonPath("$.saldo").value(900.00));
    }

    @Test
    void saqueComSaldoInsuficienteDeveRetornar422() throws Exception {
        mvc.perform(post("/contas/me/saques")
                        .with(httpBasic(CPF_SAQUE, SENHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\":999999.00,\"senha\":\"" + SENHA + "\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void rotaDeCobrancaManualDeveRetornar404ParaAdmin() throws Exception {
        mvc.perform(post("/contas/admin/{cpf}/taxa-manutencao", CPF_TAXA)
                        .with(httpBasic("admin", SENHA_ADMIN)))
                .andExpect(status().isNotFound());
    }

    @Test
    void extratosDevemExibirTaxasHistoricasDeSaqueEManutencao() throws Exception {
        var conta = contaDAO.buscarPorCpf(CPF_TAXA).orElseThrow();
        conta.debitarTarifa(new BigDecimal("10.00"), TipoTransacao.TAXA_SAQUE);
        conta.debitarTarifa(new BigDecimal("12.00"), TipoTransacao.TAXA_MANUTENCAO);
        contaDAO.movimentarComTransacao(conta, conta.getHistorico());

        for (var consulta : List.of(
                get("/contas/me/extrato").with(httpBasic(CPF_TAXA, SENHA)),
                get("/contas/admin/{cpf}/extrato", CPF_TAXA).with(httpBasic("admin", SENHA_ADMIN)))) {
            mvc.perform(consulta)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.saldo").value(978.00))
                    .andExpect(jsonPath("$.transacoes.length()").value(2))
                    .andExpect(jsonPath("$.transacoes[0].tipo").value("TAXA_SAQUE"))
                    .andExpect(jsonPath("$.transacoes[0].descricao").value("Taxa de saque"))
                    .andExpect(jsonPath("$.transacoes[0].valor").value(10.00))
                    .andExpect(jsonPath("$.transacoes[1].tipo").value("TAXA_MANUTENCAO"))
                    .andExpect(jsonPath("$.transacoes[1].descricao").value("Taxa de manutenção"))
                    .andExpect(jsonPath("$.transacoes[1].valor").value(12.00));
        }
    }

    @Test
    void meuExtratoDeveLimitarOsMaisRecentesEDesempatarPorId() throws Exception {
        var conta = contaDAO.buscarPorCpf(CPF_DEPOSITO).orElseThrow();
        var momento = LocalDateTime.of(2026, 12, 1, 10, 0);
        contaDAO.movimentarComTransacao(conta, List.of(
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("20.00"), momento.plusHours(1)),
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("10.00"), momento),
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("30.00"), momento.plusHours(1)),
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("40.00"), momento.plusHours(1)),
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("50.00"), momento.plusHours(2))
        ));

        mvc.perform(get("/contas/me/extrato").param("limite", "3").with(httpBasic(CPF_DEPOSITO, SENHA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpf").value(CPF_DEPOSITO))
                .andExpect(jsonPath("$.saldo").value(1000.00))
                .andExpect(jsonPath("$.endereco.cidade").value("Sao Paulo"))
                .andExpect(jsonPath("$.transacoes[*].valor").value(contains(30.0, 40.0, 50.0)))
                .andExpect(jsonPath("$.totalDePaginas").doesNotHaveJsonPath());

        mvc.perform(get("/contas/me/extrato").with(httpBasic(CPF_DEPOSITO, SENHA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transacoes[*].valor").value(contains(10.0, 20.0, 30.0, 40.0, 50.0)));
    }

    @Test
    void extratosPaginadosDevemOrdenarPorDataEIdEInformarMetadados() throws Exception {
        var conta = contaDAO.buscarPorCpf(CPF_DEPOSITO).orElseThrow();
        var momento = LocalDateTime.of(2026, 12, 1, 10, 0);
        contaDAO.movimentarComTransacao(conta, List.of(
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("10.00"), momento),
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("20.00"), momento),
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("5.00"), momento.minusHours(1)),
                new Transacao(TipoTransacao.DEPOSITO, new BigDecimal("30.00"), momento)
        ));

        for (boolean admin : List.of(false, true)) {
            String rota = admin ? "/contas/admin/" + CPF_DEPOSITO + "/extrato" : "/contas/me/extrato";
            var credenciais = admin ? httpBasic("admin", SENHA_ADMIN) : httpBasic(CPF_DEPOSITO, SENHA);

            mvc.perform(get(rota).param("tamanho", "2").with(credenciais))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.saldo").value(1000.00))
                    .andExpect(jsonPath("$.endereco.cidade").value("Sao Paulo"))
                    .andExpect(jsonPath("$.detalhes").isMap())
                    .andExpect(jsonPath("$.pagina").value(0))
                    .andExpect(jsonPath("$.tamanho").value(2))
                    .andExpect(jsonPath("$.total").value(4))
                    .andExpect(jsonPath("$.totalDePaginas").value(2))
                    .andExpect(jsonPath("$.transacoes[*].valor").value(contains(30.0, 20.0)));

            mvc.perform(get(rota).param("pagina", "1").param("tamanho", "2").with(credenciais))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.pagina").value(1))
                    .andExpect(jsonPath("$.transacoes[*].valor").value(contains(10.0, 5.0)));

            mvc.perform(get(rota).with(credenciais))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transacoes[*].valor").value(contains(5.0, 10.0, 20.0, 30.0)))
                    .andExpect(jsonPath("$.pagina").doesNotHaveJsonPath())
                    .andExpect(jsonPath("$.tamanho").doesNotHaveJsonPath())
                    .andExpect(jsonPath("$.total").doesNotHaveJsonPath())
                    .andExpect(jsonPath("$.totalDePaginas").doesNotHaveJsonPath());
        }
    }

    @Test
    void meuExtratoPaginadoDeveAceitarHistoricoVazioComSaldoZero() throws Exception {
        mvc.perform(get("/contas/me/extrato").param("pagina", "0").with(httpBasic(CPF_SEM_HISTORICO, SENHA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(0))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanho").value(20))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.totalDePaginas").value(0))
                .andExpect(jsonPath("$.transacoes").isEmpty());
    }

    @Test
    void extratosDevemRejeitarPaginacaoInvalidaOuComLimite() throws Exception {
        for (boolean admin : List.of(false, true)) {
            String rota = admin ? "/contas/admin/" + CPF_DEPOSITO + "/extrato" : "/contas/me/extrato";
            var credenciais = admin ? httpBasic("admin", SENHA_ADMIN) : httpBasic(CPF_DEPOSITO, SENHA);
            for (String[] parametro : List.of(
                    new String[]{"pagina", "-1"}, new String[]{"pagina", "x"},
                    new String[]{"tamanho", "0"}, new String[]{"tamanho", "101"},
                    new String[]{"tamanho", ""})) {
                mvc.perform(get(rota).param(parametro[0], parametro[1]).with(credenciais))
                        .andExpect(status().isBadRequest());
            }
            for (String parametro : List.of("pagina", "tamanho")) {
                mvc.perform(get(rota).param("limite", "3").param(parametro, "1").with(credenciais))
                        .andExpect(status().isBadRequest());
            }
        }
    }

    @Test
    void meuExtratoDeveRejeitarLimitesInvalidos() throws Exception {
        for (String limite : List.of("0", "101", "", "3.5")) {
            mvc.perform(get("/contas/me/extrato").param("limite", limite).with(httpBasic(CPF_DEPOSITO, SENHA)))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void transferenciaDeveDebitarOrigemECreditarDestino() throws Exception {
        mvc.perform(post("/transferencias")
                        .with(httpBasic(CPF_ORIGEM, SENHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cpfDestino\":\"" + CPF_DESTINO + "\",\"valor\":150.00,\"senha\":\"" + SENHA + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpf").value(CPF_ORIGEM))
                .andExpect(jsonPath("$.saldo").value(850.00));

        mvc.perform(get("/contas/me")
                        .with(httpBasic(CPF_DESTINO, SENHA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(1150.00));
    }

    @Test
    void transferenciaParaAPropriaContaDeveRetornar400() throws Exception {
        mvc.perform(post("/transferencias")
                        .with(httpBasic(CPF_ORIGEM, SENHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cpfDestino\":\"" + CPF_ORIGEM + "\",\"valor\":10.00,\"senha\":\"" + SENHA + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void transferenciaComSaldoInsuficienteDeveRetornar422() throws Exception {
        mvc.perform(post("/transferencias")
                        .with(httpBasic(CPF_ORIGEM, SENHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cpfDestino\":\"" + CPF_DESTINO + "\",\"valor\":999999.00,\"senha\":\"" + SENHA + "\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void transferenciaParaContaInexistenteDeveRetornar404() throws Exception {
        mvc.perform(post("/transferencias")
                        .with(httpBasic(CPF_ORIGEM, SENHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cpfDestino\":\"00000000191\",\"valor\":10.00,\"senha\":\"" + SENHA + "\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void remocaoDeContaComHistoricoDeveRetornar409() throws Exception {
        mvc.perform(post("/contas/me/depositos")
                        .with(httpBasic(CPF_DEPOSITO, SENHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\":10.00}"))
                .andExpect(status().isOk());

        mvc.perform(delete("/contas/admin/" + CPF_DEPOSITO)
                        .with(httpBasic("admin", SENHA_ADMIN)))
                .andExpect(status().isConflict());
    }

    @Test
    void remocaoDeContaSemHistoricoDeveRetornar204() throws Exception {
        mvc.perform(delete("/contas/admin/" + CPF_SEM_HISTORICO)
                        .with(httpBasic("admin", SENHA_ADMIN)))
                .andExpect(status().isNoContent());
    }

    @Test
    void cadastroComCpfDuplicadoDeveRetornar409() throws Exception {
        mvc.perform(post("/contas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "titular": "Duplicado",
                                  "cpf": "%s",
                                  "email": "duplicado@example.com",
                                  "cep": "01001000",
                                  "tipo": "CORRENTE",
                                  "saldoInicial": 100.00,
                                  "senha": "SenhaNova#1"
                                }
                                """.formatted(CPF_DEPOSITO)))
                .andExpect(status().isConflict());
    }

    @Test
    void cadastroComEmailInvalidoDeveRetornar400() throws Exception {
        mvc.perform(post("/contas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "titular": "Cliente Invalido",
                                  "cpf": "%s",
                                  "email": "email-invalido",
                                  "cep": "01001000",
                                  "tipo": "CORRENTE",
                                  "saldoInicial": 100.00,
                                  "senha": "SenhaNova#1"
                                }
                                """.formatted(CPF_NOVO)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cadastroComViaCepIndisponivelDeveRetornar502() throws Exception {
        when(cepService.buscarEnderecoPorCep(any()))
                .thenThrow(new ServicoCepException("ViaCEP indisponível"));

        mvc.perform(post("/contas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "titular": "Cliente Cep Falho",
                                  "cpf": "%s",
                                  "email": "cep.falho@example.com",
                                  "cep": "01001000",
                                  "tipo": "CORRENTE",
                                  "saldoInicial": 100.00,
                                  "senha": "SenhaNova#1"
                                }
                                """.formatted(CPF_NOVO)))
                .andExpect(status().isBadGateway());
    }

    private void criarConta(String cpf, String titular) {
        criarConta(cpf, titular, new BigDecimal("1000.00"));
    }

    private void criarConta(String cpf, String titular, BigDecimal saldo) {
        Endereco endereco = new Endereco("01001000", "Praca da Se", "Se", "Sao Paulo", "SP");

        contaDAO.salvar(
                new ContaCorrente(
                        titular,
                        saldo,
                        cpf,
                        titular.replace(" ", ".").toLowerCase(Locale.ROOT) + "@example.com",
                        endereco
                )
        );

        credencialDAO.criarCliente(cpf, SENHA);
    }
}
