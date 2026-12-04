package br.com.sistemabanco.infrastructure.security;

import br.com.sistemabanco.domain.model.ContaCorrente;
import br.com.sistemabanco.domain.model.Endereco;
import br.com.sistemabanco.domain.repository.ContaDAO;
import br.com.sistemabanco.domain.repository.CredencialDAO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "seguranca.prometheus-password-file=src/test/resources/prometheus-password-test.txt",
        "seguranca.admin-password=SenhaAdminFicticia-45"
})
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ObservabilidadeIntegracaoTest {

    private static final String CPF_CLIENTE = "52998224725";
    private static final String SENHA_CLIENTE = "SenhaClienteFicticia-45";
    private static final String SENHA_ADMIN = "SenhaAdminFicticia-45";
    private static final String SENHA_COLETA = "ColetaFicticiaDeTeste-45";

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private Environment ambiente;

    @Autowired
    private ContaDAO contaDAO;

    @Autowired
    private CredencialDAO credencialDAO;

    private MockMvc mvc;

    @BeforeAll
    void prepararAplicacao() {
        Endereco endereco = new Endereco("01001000", "Praça da Sé", "Sé", "São Paulo", "SP");
        contaDAO.salvar(new ContaCorrente("Cliente Teste", BigDecimal.ZERO, CPF_CLIENTE,
                "cliente@example.com", endereco));
        credencialDAO.criarCliente(CPF_CLIENTE, SENHA_CLIENTE);
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @Test
    void healthExibeSomenteStatusMesmoParaAdmin() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"UP\"}", JsonCompareMode.STRICT));
        mvc.perform(get("/actuator/health").with(httpBasic("admin", SENHA_ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components").doesNotExist())
                .andExpect(jsonPath("$.details").doesNotExist());
    }

    @Test
    void coletaAutenticaRepetidamenteEAcessaSomentePrometheus() throws Exception {
        for (int tentativa = 0; tentativa < 2; tentativa++) {
            mvc.perform(get("/actuator/prometheus").with(httpBasic("prometheus", SENHA_COLETA)))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("jvm_memory_used_bytes")));
        }

        for (String rota : new String[]{"/actuator", "/actuator/info", "/actuator/metrics",
                "/contas", "/contas/admin/" + CPF_CLIENTE, "/contas/me"}) {
            mvc.perform(get(rota).with(httpBasic("prometheus", SENHA_COLETA)))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void actuatorProtegidoPreservaAcessoAdminEBloqueiaClienteEAnonimo() throws Exception {
        for (String rota : new String[]{"/actuator", "/actuator/info", "/actuator/metrics", "/actuator/prometheus"}) {
            mvc.perform(get(rota)).andExpect(status().isUnauthorized());
            mvc.perform(get(rota).with(httpBasic(CPF_CLIENTE, SENHA_CLIENTE)))
                    .andExpect(status().isForbidden());
            mvc.perform(get(rota).with(httpBasic("admin", SENHA_ADMIN)))
                    .andExpect(status().isOk());
        }
        mvc.perform(get("/contas/admin/" + CPF_CLIENTE).with(httpBasic("admin", SENHA_ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void swaggerEDocumentacaoEstaoDesativadosForaDeDev() throws Exception {
        assertFalse(ambiente.getProperty("springdoc.api-docs.enabled", Boolean.class, true));
        assertFalse(ambiente.getProperty("springdoc.swagger-ui.enabled", Boolean.class, true));
        for (String rota : new String[]{"/v3/api-docs", "/swagger-ui.html", "/swagger-ui/index.html"}) {
            mvc.perform(get(rota)).andExpect(status().isUnauthorized());
            mvc.perform(get(rota).with(httpBasic("admin", SENHA_ADMIN)))
                    .andExpect(status().isForbidden());
        }
    }
}
