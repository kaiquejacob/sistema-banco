package br.com.sistemabanco.infrastructure.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

@SpringBootTest(properties = {
        "seguranca.admin-password=AdminFicticioOrigemTeste",
        "banco.cotas.render.habilitado=true",
        "banco.cotas.render.ingresso=192.0.2.10,192.0.2.11"
})
@ActiveProfiles({"test", "deploy"})
class OrigemRenderIntegracaoTest {

    private static final String INGRESSO = "192.0.2.10";

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mvc;

    @BeforeEach
    void configurarMvc() {
        mvc = webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @Test
    void cadastroSeparaOrigensEUnificaRepresentacoesDoMesmoIpv6() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(origem(post("/contas"), INGRESSO, "2001:db8::1"))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(origem(post("/contas"), INGRESSO, "2001:0db8:0:0:0:0:0:1"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, matchesPattern("[1-9][0-9]*")));
        mvc.perform(origem(post("/contas"), INGRESSO, "198.51.100.2"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void autenticacaoCompartilhaOrigemEntreBasicValidoEMalformado() throws Exception {
        for (int i = 0; i < 19; i++) {
            mvc.perform(origem(get("/contas/me"), INGRESSO, "198.51.100.3")
                            .header(HttpHeaders.AUTHORIZATION, "Basic !!!"))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(origem(get("/contas/me"), INGRESSO, "198.51.100.3").with(httpBasic("admin", "incorreta")))
                .andExpect(status().isUnauthorized());
        mvc.perform(origem(get("/contas/me"), INGRESSO, "198.51.100.3").with(httpBasic("admin", "incorreta")))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, matchesPattern("[1-9][0-9]*")));
        mvc.perform(origem(get("/contas/me"), INGRESSO, "198.51.100.4").with(httpBasic("admin", "incorreta")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cadastroUsaConexaoQuandoIngressoOuCabecalhoNaoSaoConfiaveis() throws Exception {
        for (String[] valores : new String[][]{
                {"192.0.2.20", "198.51.100.5", "198.51.100.6", "198.51.100.7", "198.51.100.8", "198.51.100.9"},
                {"192.0.2.11", null, "localhost", "198.51.100.5, 198.51.100.6", "fe80::1%eth0", "198.51.100.5:80"}
        }) {
            for (int i = 1; i < valores.length; i++) {
                mvc.perform(origem(post("/contas"), valores[0], valores[i])).andExpect(status().isBadRequest());
            }
            mvc.perform(origem(post("/contas"), valores[0], "198.51.100.10")
                            .header("CF-Connecting-IP", "198.51.100.11"))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().string(HttpHeaders.RETRY_AFTER, matchesPattern("[1-9][0-9]*")));
        }
    }

    @Test
    void origemExigePerfilModoEListaDeIngresso() {
        var ambiente = new MockEnvironment().withProperty("banco.cotas.render.ingresso", INGRESSO);
        ambiente.setActiveProfiles("deploy");
        var request = new MockHttpServletRequest();
        request.setRemoteAddr(INGRESSO);
        request.addHeader("CF-Connecting-IP", "198.51.100.12");
        assertEquals(INGRESSO, new OrigemRequisicao(ambiente).resolver(request));

        ambiente.setProperty("banco.cotas.render.habilitado", "true");
        ambiente.setActiveProfiles("dev");
        assertEquals(INGRESSO, new OrigemRequisicao(ambiente).resolver(request));

        ambiente.setActiveProfiles("deploy");
        ambiente.setProperty("banco.cotas.render.ingresso", "");
        assertEquals(INGRESSO, new OrigemRequisicao(ambiente).resolver(request));
    }

    private MockHttpServletRequestBuilder origem(MockHttpServletRequestBuilder pedido, String conexao, String borda) {
        if (borda != null) {
            pedido.header("CF-Connecting-IP", borda);
        }
        return pedido.with(request -> {
            request.setRemoteAddr(conexao);
            return request;
        });
    }
}
