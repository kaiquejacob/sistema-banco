package br.com.sistemabanco.infrastructure.security;

import br.com.sistemabanco.domain.exception.SenhaConfirmacaoInvalidaException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProtecaoTentativasTest {

    @Test
    void confirmacoesSimultaneasNaoUltrapassamCota() throws Exception {
        var protecao = new ProtecaoTentativas(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        var verificacoes = new AtomicInteger();
        Callable<Void> confirmar = () -> {
            try {
                protecao.confirmar("52998224725", () -> {
                    verificacoes.incrementAndGet();
                    throw new SenhaConfirmacaoInvalidaException();
                });
            } catch (SenhaConfirmacaoInvalidaException | LimiteTentativasExcedidoException esperado) {
                return null;
            }
            throw new AssertionError("A confirmação deveria ter falhado.");
        };

        try (var executor = Executors.newFixedThreadPool(8)) {
            var tarefas = IntStream.range(0, 16).mapToObj(indice -> confirmar).toList();
            for (var tarefa : executor.invokeAll(tarefas)) {
                tarefa.get();
            }
        }

        assertEquals(5, verificacoes.get());
    }

    @Test
    void atingirCapacidadeNaoDescartaContagensAtivas() {
        var janela = new JanelaDeTentativas(
                Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), Duration.ofMinutes(1), 1, 2);
        janela.consumir("origem-A");
        janela.consumir("origem-B");

        var bloqueio = assertThrows(LimiteTentativasExcedidoException.class, () -> janela.consumir("origem-C"));
        assertEquals(60, bloqueio.segundosDeEspera());
        assertEquals(60, janela.segundosDeEspera("origem-A"));
        assertEquals(60, janela.segundosDeEspera("origem-B"));
    }
}
