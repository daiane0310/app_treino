package com.apptreino.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.deser.std.StdScalarDeserializer;

import java.io.IOException;

public record CadastroUsuarioRequest(
        @JsonDeserialize(using = CampoTexto.class) String nome,
        @JsonDeserialize(using = CampoTexto.class) String email,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @JsonDeserialize(using = CampoTexto.class) String senha,
        @JsonDeserialize(using = CampoTexto.class) String cpf,
        @JsonDeserialize(using = CampoTexto.class) String nascimento,
        @JsonDeserialize(using = CampoTexto.class) String tipo
) {
    @Override
    public String toString() {
        return "CadastroUsuarioRequest";
    }

    static final class CampoTexto extends StdScalarDeserializer<String> {

        CampoTexto() {
            super(String.class);
        }

        @Override
        public String deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (!parser.hasToken(JsonToken.VALUE_STRING)) {
                return (String) context.handleUnexpectedToken(String.class, parser);
            }
            return parser.getText();
        }
    }
}
