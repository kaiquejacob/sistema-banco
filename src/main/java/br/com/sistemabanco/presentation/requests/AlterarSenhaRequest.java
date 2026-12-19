package br.com.sistemabanco.presentation.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

public record AlterarSenhaRequest(
        @Schema(format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @JsonDeserialize(using = SenhaJsonDeserializer.class)
        @NotBlank @Size(max = 64) String senhaAtual,
        @Schema(description = "De 8 a 64 caracteres e até 72 bytes em UTF-8",
                format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @JsonDeserialize(using = SenhaJsonDeserializer.class)
        @NotBlank @Size(min = 8, max = 64) String novaSenha
) {
    @Override
    public String toString() {
        return "AlterarSenhaRequest[senhaAtual=***, novaSenha=***]";
    }
}
