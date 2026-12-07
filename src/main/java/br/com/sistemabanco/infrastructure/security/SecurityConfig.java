package br.com.sistemabanco.infrastructure.security;

import br.com.sistemabanco.domain.util.LimiteSenhaBcrypt;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.security.web.authentication.www.BasicAuthenticationConverter;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

import java.time.Clock;

@Configuration
public class SecurityConfig {

    private final ApiAuthenticationEntryPoint entryPoint;

    public SecurityConfig(ApiAuthenticationEntryPoint entryPoint) {
        this.entryPoint = entryPoint;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public Clock relogioTentativas() {
        return Clock.systemUTC();
    }

    @Bean
    public SecurityFilterChain filtrosDeSeguranca(
            HttpSecurity http, UsuarioDetailsService usuarios, PasswordEncoder encoder, ProtecaoTentativas protecao,
            OrigemRequisicao origem
    ) throws Exception {
        BasicAuthenticationFilter autenticacao = autenticacaoBasic(usuarios, encoder, protecao, origem);
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterAt(autenticacao, BasicAuthenticationFilter.class)
                .addFilterBefore(new LimiteCadastroFilter(protecao, origem), BasicAuthenticationFilter.class)
                .exceptionHandling(excecoes -> excecoes
                        .authenticationEntryPoint(entryPoint))
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers(HttpMethod.POST, "/contas").permitAll()
                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers(
                                "/",
                                "/index.html",
                                "/style.css",
                                "/app.js",
                                "/css/**",
                                "/js/**",
                                "/assets/**"
                        ).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/prometheus")
                                .hasAnyRole("ADMIN", CredencialDeColeta.PAPEL)
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/contas").hasRole("ADMIN")
                        .requestMatchers("/contas/admin/**").hasRole("ADMIN")
                        .requestMatchers("/contas/me/**", "/transferencias").hasRole("CLIENTE")
                        .anyRequest().denyAll());

        return http.build();
    }

    private BasicAuthenticationFilter autenticacaoBasic(
            UsuarioDetailsService usuarios, PasswordEncoder encoder, ProtecaoTentativas protecao, OrigemRequisicao origem
    ) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(usuarios);
        provider.setPasswordEncoder(encoder);
        ProviderManager autenticador = new ProviderManager(provider);
        BasicAuthenticationFilter filtro = new BasicAuthenticationFilter(token -> {
            WebAuthenticationDetails detalhes = (WebAuthenticationDetails) token.getDetails();
            return protecao.autenticar(detalhes.getRemoteAddress(), token.getName(),
                    () -> {
                        if (LimiteSenhaBcrypt.excedido((String) token.getCredentials())) {
                            throw new BadCredentialsException("Credenciais inválidas.");
                        }
                        return autenticador.authenticate(token);
                    });
        }, entryPoint);

        BasicAuthenticationConverter converter = new BasicAuthenticationConverter();
        converter.setAuthenticationDetailsSource(request -> {
            var sessao = request.getSession(false);
            return new WebAuthenticationDetails(origem.resolver(request), sessao == null ? null : sessao.getId());
        });
        filtro.setAuthenticationConverter(request -> {
            try {
                return converter.convert(request);
            } catch (BadCredentialsException erro) {
                return protecao.autenticar(origem.resolver(request), null, () -> { throw erro; });
            }
        });
        return filtro;
    }
}
