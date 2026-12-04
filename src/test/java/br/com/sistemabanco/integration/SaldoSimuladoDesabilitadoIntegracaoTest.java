package br.com.sistemabanco.integration;

import br.com.sistemabanco.domain.model.ContaCorrente;
import br.com.sistemabanco.domain.model.Endereco;
import br.com.sistemabanco.domain.repository.ContaDAO;
import br.com.sistemabanco.domain.repository.CredencialDAO;
import br.com.sistemabanco.domain.service.CepService;
import br.com.sistemabanco.infrastructure.security.UsuarioJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class SaldoSimuladoDesabilitadoIntegracaoTest {

    private static final String CPF_REJEITADO = "15350946056";
    private static final String CPF_SALDO_ZERO = "12345678909";
    private static final String CPF_ORIGEM = "52998224725";
    private static final String CPF_DESTINO = "11144477735";
    private static final String SENHA = "SenhaTeste#1";
    private static final Endereco ENDERECO = new Endereco("01001000", "Praça da Sé", "Sé", "São Paulo", "SP");

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private ContaDAO contaDAO;

    @Autowired
    private CredencialDAO credencialDAO;

    @Autowired
    private UsuarioJpaRepository usuarios;

    @MockitoBean
    private CepService cepService;

    private MockMvc mvc;

    @BeforeEach
    void configurarMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @Test
    void saldoInicialPositivoEhRecusadoAntesDoViaCepEDaPersistencia() throws Exception {
        when(cepService.buscarEnderecoPorCep("01001000")).thenReturn(ENDERECO);

        mvc.perform(post("/contas").contentType(MediaType.APPLICATION_JSON)
                        .content(cadastro(CPF_REJEITADO, "100.00")))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.codigo").value("SALDO_SIMULADO_DESABILITADO"));

        verifyNoInteractions(cepService);
        assertTrue(contaDAO.buscarPorCpf(CPF_REJEITADO).isEmpty());
        assertFalse(usuarios.existsById(CPF_REJEITADO));
    }

    @Test
    void aceitaCadastroComSaldoZeroECriaCredencial() throws Exception {
        when(cepService.buscarEnderecoPorCep("01001000")).thenReturn(ENDERECO);

        mvc.perform(post("/contas").contentType(MediaType.APPLICATION_JSON)
                        .content(cadastro(CPF_SALDO_ZERO, "0.00")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saldo").value(0));

        mvc.perform(get("/contas/me/extrato").with(httpBasic(CPF_SALDO_ZERO, SENHA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(0))
                .andExpect(jsonPath("$.transacoes").isEmpty());
    }

    @Test
    void bloqueiaDepositoSemEditarExtratoEPermiteSaqueETransferencia() throws Exception {
        prepararConta(CPF_ORIGEM, "100.00");
        prepararConta(CPF_DESTINO, "0.00");
        String antes = extratoPersistido(CPF_ORIGEM);

        mvc.perform(post("/contas/me/depositos").with(httpBasic(CPF_ORIGEM, SENHA))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"valor\":50.00}"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.codigo").value("SALDO_SIMULADO_DESABILITADO"));
        assertEquals(antes, extratoPersistido(CPF_ORIGEM));

        mvc.perform(post("/contas/me/saques").with(httpBasic(CPF_ORIGEM, SENHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\":10.00,\"senha\":\"" + SENHA + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(90));

        mvc.perform(post("/transferencias").with(httpBasic(CPF_ORIGEM, SENHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"valor":20.00,"cpfDestino":"%s","senha":"%s"}
                                """.formatted(CPF_DESTINO, SENHA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(70));

        mvc.perform(get("/contas/me/extrato").with(httpBasic(CPF_DESTINO, SENHA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(20))
                .andExpect(jsonPath("$.transacoes[0].tipo").value("TRANSFERENCIA_RECEBIDA"));
    }

    private String cadastro(String cpf, String saldo) {
        return """
                {"titular":"Cliente Teste","cpf":"%s","email":"%s@example.com",
                 "cep":"01001000","tipo":"CORRENTE","saldoInicial":%s,"senha":"%s"}
                """.formatted(cpf, cpf, saldo, SENHA);
    }

    private void prepararConta(String cpf, String saldo) {
        ContaCorrente conta = new ContaCorrente("Cliente Teste", new BigDecimal(saldo), cpf,
                cpf + "@example.com", ENDERECO);
        conta.registrarAbertura();
        contaDAO.salvar(conta);
        credencialDAO.criarCliente(cpf, SENHA);
    }

    private String extratoPersistido(String cpf) throws Exception {
        return mvc.perform(get("/contas/me/extrato").with(httpBasic(cpf, SENHA)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }
}
