package com.kowalski.casaapi.pihole;

import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.JsonNode;

final class CorposDoPihole {

    private CorposDoPihole() {
    }

    record Bloqueio(@JsonProperty("blocking") boolean ligado, @JsonProperty("timer") Integer segundos) {
    }

    record DominioNovo(@JsonProperty("domain") String dominio, @JsonProperty("comment") String comentario,
                       @JsonProperty("enabled") boolean ativo) {
    }

    record DominioAlterado(@JsonProperty("type") String tipo, @JsonProperty("kind") String forma,
                           @JsonProperty("comment") String comentario, @JsonProperty("groups") JsonNode grupos,
                           @JsonProperty("enabled") boolean ativo) {
    }

    record ListaNova(@JsonProperty("address") String endereco, @JsonProperty("comment") String comentario,
                     @JsonProperty("enabled") boolean ativa) {
    }

    record ListaAlterada(@JsonProperty("type") String tipo, @JsonProperty("comment") String comentario,
                         @JsonProperty("groups") JsonNode grupos, @JsonProperty("enabled") boolean ativa) {
    }
}
