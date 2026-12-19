package br.com.sistemabanco.presentation.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

public record EncerrarContaRequest(
        @Schema(description = "Senha atual da conta, com até 72 bytes em UTF-8",
                format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @JsonDeserialize(using = SenhaJsonDeserializer.class)
        @NotBlank @Size(max = 64) String senhaAtual
) {
    @Override
    public String toString() {
        return "EncerrarContaRequest[senhaAtual=***]";
    }
}
