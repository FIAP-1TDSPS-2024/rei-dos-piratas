package br.com.fiap.rei_dos_piratas.interfaces.dto.negocio;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;

/** Lê o código do gênero escrito direto ({@code "ACAO"}) ou como a API o devolve ({@code {"codigo": "ACAO", ...}}). */
public class CodigoGeneroDeserializer extends JsonDeserializer<String> {

    @Override
    public String deserialize(JsonParser leitor, DeserializationContext contexto) throws IOException {
        JsonNode genero = leitor.readValueAsTree();
        return (genero.isObject() ? genero.path("codigo") : genero).asText(null);
    }
}
