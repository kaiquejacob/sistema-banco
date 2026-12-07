package br.com.sistemabanco.infrastructure.observability;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import java.io.IOException;
import java.net.InetAddress;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

@Component
@Profile("deploy")
@ConditionalOnProperty(name = "banco.diagnostico.origem.health", havingValue = "true")
final class OrigemHealthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(OrigemHealthFilter.class);
    private static final String ALGORITMO = "HmacSHA256";

    private final Mac mac = criarMac();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"GET".equals(request.getMethod())
                || !request.getRequestURI().equals(request.getContextPath() + "/actuator/health");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (log.isInfoEnabled()) {
            String ipBorda = request.getHeader("CF-Connecting-IP");
            log.info("Origem do health: cfConnectingIpPresente={} bordaId={} conexaoId={}",
                    ipBorda != null, identificar(ipBorda), identificar(request.getRemoteAddr()));
        }
        chain.doFilter(request, response);
    }

    private synchronized String identificar(String valor) {
        if (valor == null) {
            return null;
        }
        try {
            byte[] endereco = InetAddress.ofLiteral(valor.strip()).getAddress();
            return HexFormat.of().formatHex(mac.doFinal(endereco), 0, 12);
        } catch (IllegalArgumentException invalido) {
            return null;
        }
    }

    private static Mac criarMac() {
        try {
            var gerador = KeyGenerator.getInstance(ALGORITMO);
            gerador.init(256);
            var mac = Mac.getInstance(ALGORITMO);
            mac.init(gerador.generateKey());
            return mac;
        } catch (GeneralSecurityException erro) {
            throw new IllegalStateException("Falha ao iniciar o diagnóstico de origem do health", erro);
        }
    }
}
