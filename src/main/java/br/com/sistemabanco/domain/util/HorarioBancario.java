package br.com.sistemabanco.domain.util;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

public final class HorarioBancario {
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private HorarioBancario() {
    }

    public static LocalDateTime agora(Clock relogio) {
        return LocalDateTime.ofInstant(relogio.instant(), FUSO);
    }
}
