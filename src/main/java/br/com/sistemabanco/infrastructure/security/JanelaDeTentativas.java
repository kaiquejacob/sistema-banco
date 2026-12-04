package br.com.sistemabanco.infrastructure.security;

import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;

final class JanelaDeTentativas {

    private final Clock relogio;
    private final long duracaoMillis;
    private final int limite;
    private final int capacidade;
    private final LinkedHashMap<String, Contagem> contagens = new LinkedHashMap<>();
    private long ultimoInstante = Long.MIN_VALUE;

    JanelaDeTentativas(Clock relogio, Duration duracao, int limite, int capacidade) {
        this.relogio = relogio;
        this.duracaoMillis = duracao.toMillis();
        this.limite = limite;
        this.capacidade = capacidade;
    }

    synchronized long segundosDeEspera(String chave) {
        long agora = expirarContagens();
        Contagem contagem = contagens.get(chave);
        if (contagem != null) {
            return contagem.total() >= limite ? Math.ceilDiv(contagem.expiraEm() - agora, 1000) : 0;
        }
        if (contagens.size() == capacidade) {
            return Math.ceilDiv(contagens.firstEntry().getValue().expiraEm() - agora, 1000);
        }
        return 0;
    }

    synchronized void consumir(String chave) {
        conferirEspera(segundosDeEspera(chave));
        registrar(chave);
    }

    synchronized void registrar(String chave) {
        long agora = expirarContagens();
        Contagem atual = contagens.get(chave);
        if (atual != null) {
            contagens.put(chave, new Contagem(atual.total() + 1, atual.expiraEm()));
        } else if (contagens.size() < capacidade) {
            contagens.put(chave, new Contagem(1, agora + duracaoMillis));
        }
    }

    static void conferirEspera(long segundos) {
        if (segundos > 0) {
            throw new LimiteTentativasExcedidoException(segundos);
        }
    }

    private long expirarContagens() {
        // Mantém a ordem de expiração mesmo se o relógio do sistema recuar.
        ultimoInstante = Math.max(ultimoInstante, relogio.millis());
        while (!contagens.isEmpty() && contagens.firstEntry().getValue().expiraEm() <= ultimoInstante) {
            contagens.pollFirstEntry();
        }
        return ultimoInstante;
    }

    private record Contagem(int total, long expiraEm) {}
}
