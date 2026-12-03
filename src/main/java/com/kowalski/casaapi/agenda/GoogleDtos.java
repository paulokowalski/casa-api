package com.kowalski.casaapi.agenda;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class GoogleDtos {

    private GoogleDtos() {
    }

    @Schema(description = "Ligação do usuário com o Google Agenda")
    public record EstadoGoogle(@Schema(description = "O servidor tem a credencial do Google configurada") boolean disponivel,
                               boolean conectado, String email, Instant sincronizadoEm,
                               @Schema(description = "Último erro da sincronização, se houver") String erro) {
    }

    @Schema(description = "Endereço do Google para autorizar o acesso")
    public record InicioConexao(String url) {
    }

    @Schema(description = "Endereço da página de erro (127.0.0.1) depois de autorizar, ou só o código")
    public record ConclusaoConexao(String endereco) {
    }

    record Token(@JsonProperty("access_token") String accessToken, @JsonProperty("refresh_token") String refreshToken) {
    }

    record Calendario(String id, String summary, Boolean selected, Boolean primary, String accessRole) {
        boolean visivel() {
            return Boolean.TRUE.equals(primary) || Boolean.TRUE.equals(selected);
        }
    }

    record ListaCalendarios(List<Calendario> items, String nextPageToken) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Momento(String date, String dateTime, String timeZone) {
    }

    record Evento(String id, String status, String summary, String location, String htmlLink, Momento start, Momento end) {
    }

    record ListaEventos(List<Evento> items, String nextPageToken) {
    }

    record CalendarioCriado(String id) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Lembretes(boolean useDefault, List<Object> overrides) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Propriedades(@JsonProperty("private") Map<String, String> privadas) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record CorpoEvento(String summary, String description, String location, Momento start, Momento end, String colorId,
                       String transparency, Lembretes reminders, Propriedades extendedProperties) {
    }
}
