package br.com.sistemabanco.infrastructure.openapi;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;

import java.util.List;
import java.util.Map;

@Configuration
public class OpenApiConfig {

    private static final String BASIC_AUTH = "basicAuth";
    private static final String PERFIL_DEMO = "deploy & demo";

    @Bean
    public OpenAPI sistemaBancoOpenApi(Environment ambiente) {
        var documento = new OpenAPI()
                .info(new Info()
                        .title("Sistema de Banco API")
                        .description("API REST para contas bancárias, depósitos, saques, transferências e operações administrativas.")
                        .version("1.0.0")
                        .contact(new Contact().name("Kaíque Jacob")))
                .addSecurityItem(new SecurityRequirement().addList(BASIC_AUTH))
                .components(new Components()
                        .addResponses("LimiteDeTentativas", limiteDeTentativas())
                        .addSecuritySchemes(BASIC_AUTH,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("basic")));
        if (ambiente.matchesProfiles(PERFIL_DEMO)) {
            documento.addServersItem(new Server().url("/"));
        }
        return documento;
    }

    @Bean
    @Profile(PERFIL_DEMO)
    OpenApiCustomizer documentarHealthPublico() {
        return documento -> {
            var health = documento.getPaths().get("/actuator/health");
            if (health != null && health.getGet() != null) {
                health.getGet().setSecurity(List.of());
            }
        };
    }

    private ApiResponse limiteDeTentativas() {
        return new ApiResponse()
                .description("Cota de autenticação, cadastro ou confirmação de senha atingida, conforme a operação.")
                .addHeaderObject(HttpHeaders.RETRY_AFTER, new Header()
                        .description("Segundos até uma nova tentativa.")
                        .schema(new IntegerSchema().format("int64").example(60)))
                .content(new Content().addMediaType("application/problem+json", new MediaType()
                        .schema(new ObjectSchema()
                                .addProperty("title", new StringSchema())
                                .addProperty("status", new IntegerSchema())
                                .addProperty("detail", new StringSchema()))
                        .example(Map.of(
                                "title", "Limite de tentativas atingido",
                                "status", 429,
                                "detail", "Aguarde o tempo indicado antes de tentar novamente."))));
    }
}
