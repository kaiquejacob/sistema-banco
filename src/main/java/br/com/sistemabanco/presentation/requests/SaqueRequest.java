package br.com.sistemabanco.presentation.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record SaqueRequest(
        @Schema(description = "Valor do saque", example = "250.00")
        @NotNull @Positive @Digits(integer = 13, fraction = 2)
        BigDecimal valor,

        @Schema(description = "Senha atual do Sistema Banco, obrigatória e não vazia, com até 64 caracteres e 72 bytes em UTF-8", format = "password",
                accessMode = Schema.AccessMode.WRITE_ONLY, requiredMode = Schema.RequiredMode.REQUIRED,
                maxLength = 64)
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        String senha
) {
    @Override
    public String toString() {
        return "SaqueRequest[valor=" + valor + ", senha=***]";
    }
}
