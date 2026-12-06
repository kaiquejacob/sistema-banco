package br.com.sistemabanco.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "seguranca.admin-password=AdminFicticioDeployTeste")
@ActiveProfiles({"test", "deploy", "dev"})
class DeployIntegracaoTest {

    @Autowired
    private WebApplicationContext contexto;

    @Test
    void deployRestringeOsRecursosMesmoComDevPorUltimo() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        var admin = httpBasic("admin", "AdminFicticioDeployTeste");

        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"UP\"}", JsonCompareMode.STRICT));
        for (String rota : new String[]{"/actuator", "/actuator/info", "/actuator/metrics", "/actuator/prometheus"}) {
            mvc.perform(get(rota).with(admin)).andExpect(status().isNotFound());
        }
        for (String rota : new String[]{"/swagger-ui.html", "/swagger-ui/index.html", "/v3/api-docs"}) {
            mvc.perform(get(rota).with(admin)).andExpect(status().isForbidden());
        }
        mvc.perform(get("/contas").with(admin)).andExpect(status().isOk());
        mvc.perform(post("/contas").contentType("application/json").content("""
                {
                  "tipo": "CORRENTE",
                  "titular": "Cliente Teste",
                  "cpf": "52998224725",
                  "email": "cliente@example.com",
                  "cep": "01001000",
                  "saldoInicial": 1.00,
                  "senha": "ClienteFicticioDeployTeste"
                }
                """))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("SALDO_SIMULADO_DESABILITADO"));
    }
}
