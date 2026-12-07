package br.com.sistemabanco.infrastructure.security;

import br.com.sistemabanco.domain.exception.SenhaConfirmacaoInvalidaException;
import br.com.sistemabanco.domain.util.Validador;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.function.Supplier;

@Component
public class ProtecaoTentativas {

    private static final int CAPACIDADE_POR_COTA = 10_000;
    private final Object[] travas = new Object[256];
    private final JanelaDeTentativas loginsPorOrigem;
    private final JanelaDeTentativas loginsPorIdentificador;
    private final JanelaDeTentativas cadastros;
    private final JanelaDeTentativas confirmacoes;

    public ProtecaoTentativas(@Qualifier("relogioTentativas") Clock relogioTentativas) {
        Arrays.setAll(travas, indice -> new Object());
        Duration cincoMinutos = Duration.ofMinutes(5);
        loginsPorOrigem = new JanelaDeTentativas(relogioTentativas, cincoMinutos, 20, CAPACIDADE_POR_COTA);
        loginsPorIdentificador = new JanelaDeTentativas(relogioTentativas, cincoMinutos, 5, CAPACIDADE_POR_COTA);
        confirmacoes = new JanelaDeTentativas(relogioTentativas, cincoMinutos, 5, CAPACIDADE_POR_COTA);
        cadastros = new JanelaDeTentativas(relogioTentativas, Duration.ofMinutes(1), 5, CAPACIDADE_POR_COTA);
    }

    Authentication autenticar(String origem, String login, Supplier<Authentication> autenticacao) {
        String identificador = Validador.normalizarCpf(login);
        // O maior login armazenável tem 30 caracteres. Agrupa entradas maiores em uma única chave.
        String chave = identificador != null && identificador.length() <= 30 ? identificador : "";
        int travaOrigem = indiceDaTrava("origem:", origem);
        int travaLogin = login == null ? travaOrigem : indiceDaTrava("login:", chave);

        // Ordem fixa para que requisições com pares de chaves diferentes não entrem em deadlock.
        synchronized (travas[Math.min(travaOrigem, travaLogin)]) {
            synchronized (travas[Math.max(travaOrigem, travaLogin)]) {
                return autenticarComCota(origem, login != null ? chave : null, autenticacao);
            }
        }
    }

    void limitarCadastro(String origem) {
        cadastros.consumir(origem);
    }

    void confirmar(String login, Runnable verificacao) {
        synchronized (travas[indiceDaTrava("confirmacao:", login)]) {
            JanelaDeTentativas.conferirEspera(confirmacoes.segundosDeEspera(login));
            try {
                verificacao.run();
            } catch (SenhaConfirmacaoInvalidaException ex) {
                confirmacoes.registrar(login);
                throw ex;
            }
        }
    }

    private Authentication autenticarComCota(String origem, String chave, Supplier<Authentication> autenticacao) {
        long esperaOrigem = loginsPorOrigem.segundosDeEspera(origem);
        long esperaLogin = chave == null ? 0 : loginsPorIdentificador.segundosDeEspera(chave);
        JanelaDeTentativas.conferirEspera(Math.max(esperaOrigem, esperaLogin));
        try {
            return autenticacao.get();
        } catch (BadCredentialsException ex) {
            loginsPorOrigem.registrar(origem);
            if (chave != null) loginsPorIdentificador.registrar(chave);
            throw ex;
        }
    }

    private int indiceDaTrava(String prefixo, String chave) {
        return Math.floorMod((prefixo + chave).hashCode(), travas.length);
    }
}
