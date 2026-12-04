package br.com.sistemabanco.infrastructure.security;

import org.springframework.security.core.AuthenticationException;

public class LimiteTentativasExcedidoException extends AuthenticationException {

    private final long segundosDeEspera;

    LimiteTentativasExcedidoException(long segundosDeEspera) {
        super("Limite de tentativas atingido.");
        this.segundosDeEspera = segundosDeEspera;
    }

    long segundosDeEspera() {
        return segundosDeEspera;
    }
}
