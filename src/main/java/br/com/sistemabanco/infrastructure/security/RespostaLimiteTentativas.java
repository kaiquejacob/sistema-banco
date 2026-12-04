package br.com.sistemabanco.infrastructure.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class RespostaLimiteTentativas {

    private RespostaLimiteTentativas() {}

    public static void escrever(HttpServletResponse response, LimiteTentativasExcedidoException erro)
            throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(erro.segundosDeEspera()));
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("""
                {
                  "title": "Limite de tentativas atingido",
                  "status": 429,
                  "detail": "Aguarde o tempo indicado antes de tentar novamente."
                }
                """);
    }
}
