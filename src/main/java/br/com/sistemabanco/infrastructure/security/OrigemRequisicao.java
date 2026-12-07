package br.com.sistemabanco.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.util.Arrays;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
final class OrigemRequisicao {

    private static final Pattern IP_LITERAL = Pattern.compile(
            "(?:[0-9]{1,3}\\.){3}[0-9]{1,3}|[0-9A-Fa-f.]*:[0-9A-Fa-f:.]*");
    private final Set<String> ingresso;

    OrigemRequisicao(Environment ambiente) {
        ingresso = ambiente.matchesProfiles("deploy")
                && ambiente.getProperty("banco.cotas.render.habilitado", Boolean.class, false)
                ? Arrays.stream(ambiente.getProperty("banco.cotas.render.ingresso", "").split(","))
                        .map(OrigemRequisicao::normalizarIp)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toUnmodifiableSet())
                : Set.of();
    }

    String resolver(HttpServletRequest request) {
        String conexao = request.getRemoteAddr();
        String ipConexao = ingresso.isEmpty() ? null : normalizarIp(conexao);
        if (ipConexao == null || !ingresso.contains(ipConexao)) {
            return conexao;
        }

        var valores = request.getHeaders("CF-Connecting-IP");
        if (!valores.hasMoreElements()) {
            return conexao;
        }
        String ipBorda = normalizarIp(valores.nextElement());
        return ipBorda != null && !valores.hasMoreElements() ? ipBorda : conexao;
    }

    private static String normalizarIp(String valor) {
        if (valor == null) {
            return null;
        }
        String literal = valor.strip();
        if (literal.length() > 45 || !IP_LITERAL.matcher(literal).matches()) {
            return null;
        }
        try {
            return InetAddress.ofLiteral(literal).getHostAddress();
        } catch (IllegalArgumentException invalido) {
            return null;
        }
    }
}
