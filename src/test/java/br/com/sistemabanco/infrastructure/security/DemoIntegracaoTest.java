package br.com.sistemabanco.infrastructure.security;

import br.com.sistemabanco.domain.model.Endereco;
import br.com.sistemabanco.domain.service.CepService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "seguranca.admin-password=AdminFicticioDemoTeste")
@ActiveProfiles({"test", "deploy", "demo"})
class DemoIntegracaoTest {
    private static final String CPF_CLIENTE = "52998224725";
    private static final String SENHA_CLIENTE = "ClienteFicticioDemoTeste";

    @Autowired
    private WebApplicationContext contexto;

    @MockitoBean
    private CepService cepService;

    @Test
    void demonstraDocumentacaoPublicaSemAbrirOperacoesProtegidas() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        var admin = httpBasic("admin", "AdminFicticioDemoTeste");
        var cliente = httpBasic(CPF_CLIENTE, SENHA_CLIENTE);
        when(cepService.buscarEnderecoPorCep("01001000"))
                .thenReturn(new Endereco("01001000", "Rua Teste", "Centro", "São Paulo", "SP"));

        mvc.perform(get("/")).andExpect(status().isFound())
                .andExpect(redirectedUrl("/swagger-ui.html"));
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isOk())
                .andExpect(jsonPath("$.urls").doesNotExist());
        mvc.perform(get("http://demo.example.com/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.servers.length()").value(1))
                .andExpect(jsonPath("$.servers[0].url").value("/"))
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"))
                .andExpect(jsonPath("$.paths['/contas/me'].get").exists())
                .andExpect(jsonPath("$.paths['/contas/me/depositos'].post.responses['200']").exists())
                .andExpect(jsonPath("$.security[0].basicAuth").isArray())
                .andExpect(jsonPath("$.paths['/actuator/health'].get.security").isEmpty())
                .andExpect(jsonPath("$.paths['/actuator/metrics']").doesNotExist());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"UP\"}", JsonCompareMode.STRICT));
        mvc.perform(get("/actuator/metrics").with(admin)).andExpect(status().isNotFound());

        var cadastro = """
                {
                  "tipo": "CORRENTE",
                  "titular": "Cliente Teste",
                  "cpf": "%s",
                  "email": "cliente@example.com",
                  "cep": "01001000",
                  "saldoInicial": %s,
                  "senha": "%s"
                }
                """;
        mvc.perform(post("/contas").contentType("application/json")
                        .content(cadastro.formatted(CPF_CLIENTE, "1.00", SENHA_CLIENTE)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("SALDO_SIMULADO_DESABILITADO"));
        mvc.perform(post("/contas").contentType("application/json")
                        .content(cadastro.formatted(CPF_CLIENTE, "0.00", SENHA_CLIENTE)))
                .andExpect(status().isCreated());
        mvc.perform(get("/contas/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/contas/me").with(cliente)).andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(0));
        mvc.perform(get("/contas").with(cliente)).andExpect(status().isForbidden());
        var deposito = "{\"valor\": 1.00}";
        mvc.perform(post("/contas/me/depositos").contentType("application/json").content(deposito))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/contas/me/depositos").with(cliente).contentType("application/json").content(deposito))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpf").value(CPF_CLIENTE))
                .andExpect(jsonPath("$.saldo").value(1));
        mvc.perform(get("/contas/me/extrato").with(cliente))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(1))
                .andExpect(jsonPath("$.transacoes[0].tipo").value("DEPOSITO"))
                .andExpect(jsonPath("$.transacoes[0].valor").value(1));
    }
}
