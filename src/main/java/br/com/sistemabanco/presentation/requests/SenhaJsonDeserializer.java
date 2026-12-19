package br.com.sistemabanco.presentation.requests;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

public class SenhaJsonDeserializer extends ValueDeserializer<String> {
    @Override
    public String deserialize(JsonParser parser, DeserializationContext contexto) {
        if (parser.currentToken() != JsonToken.VALUE_STRING) {
            return contexto.reportInputMismatch(String.class, "Informe a senha como texto.");
        }
        return parser.getString();
    }
}
