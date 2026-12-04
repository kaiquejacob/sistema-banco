package br.com.sistemabanco.domain.util;

import java.nio.charset.StandardCharsets;

public final class LimiteSenhaBcrypt {

    private static final int MAXIMO_BYTES = 72;

    private LimiteSenhaBcrypt() {}

    public static boolean excedido(String senha) {
        return senha != null && senha.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES;
    }

    public static void validar(String senha) {
        if (excedido(senha)) {
            throw new IllegalArgumentException("A senha deve ter no máximo " + MAXIMO_BYTES + " bytes em UTF-8.");
        }
    }
}
