package br.com.sistemabanco.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

final class LimiteCadastroFilter extends OncePerRequestFilter {

    private final ProtecaoTentativas protecao;
    private final OrigemRequisicao origem;
    private final PathPatternRequestMatcher cadastro =
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/contas");

    LimiteCadastroFilter(ProtecaoTentativas protecao, OrigemRequisicao origem) {
        this.protecao = protecao;
        this.origem = origem;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !cadastro.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            protecao.limitarCadastro(origem.resolver(request));
        } catch (LimiteTentativasExcedidoException erro) {
            RespostaLimiteTentativas.escrever(response, erro);
            return;
        }
        chain.doFilter(request, response);
    }
}
