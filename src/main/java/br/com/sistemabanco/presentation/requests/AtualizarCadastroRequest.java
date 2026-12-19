package br.com.sistemabanco.presentation.requests;

import com.fasterxml.jackson.annotation.JsonCreator;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

@Schema(minProperties = 1, additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record AtualizarCadastroRequest(
        @Schema(example = "Marina Exemplo") @Size(max = 100) String titular,
        @Schema(example = "marina@example.com") @Email @Size(max = 100) String email,
        @Schema(example = "01001000") @Pattern(regexp = "\\d{5}-?\\d{3}") String cep
) {
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static AtualizarCadastroRequest ler(JsonNode corpo) {
        if (!corpo.isObject() || corpo.isEmpty()) {
            throw new IllegalArgumentException("Informe ao menos um campo cadastral.");
        }
        String titular = lerCampo(corpo, "titular");
        String email = lerCampo(corpo, "email");
        String cep = lerCampo(corpo, "cep");
        if (corpo.size() != (titular == null ? 0 : 1) + (email == null ? 0 : 1) + (cep == null ? 0 : 1)) {
            throw new IllegalArgumentException("Os campos editáveis são titular, email e cep.");
        }
        return new AtualizarCadastroRequest(titular, email, cep);
    }

    private static String lerCampo(JsonNode corpo, String campo) {
        JsonNode valor = corpo.get(campo);
        if (valor == null) {
            return null;
        }
        if (!valor.isString() || valor.asString().isBlank()) {
            throw new IllegalArgumentException("Informe um texto não vazio para " + campo + ".");
        }
        return valor.asString();
    }
}
