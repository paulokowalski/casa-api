package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.GoogleDtos.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@EnableConfigurationProperties(GoogleProperties.class)
public class GoogleApi {

    static final String ESCOPOS = "https://www.googleapis.com/auth/calendar.readonly https://www.googleapis.com/auth/calendar.app.created";
    private static final String AUTORIZACAO = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String AGENDA = "https://www.googleapis.com/calendar/v3";
    private static final int POR_PAGINA = 2500;
    private static final Duration ESPERA = Duration.ofSeconds(20);

    public static class AcessoNegado extends RuntimeException {
        AcessoNegado() {
            super("O Google recusou o acesso");
        }
    }

    private final GoogleProperties props;
    private final RestClient http;

    public GoogleApi(GoogleProperties props) {
        this.props = props;
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(ESPERA);
        fabrica.setReadTimeout(ESPERA);
        this.http = RestClient.builder().requestFactory(fabrica).build();
    }

    public String urlDeAutorizacao(String estado, String desafio) {
        return UriComponentsBuilder.fromUriString(AUTORIZACAO)
                .queryParam("client_id", props.clientId())
                .queryParam("redirect_uri", props.redirect())
                .queryParam("response_type", "code")
                .queryParam("scope", ESCOPOS)
                .queryParam("access_type", "offline")
                .queryParam("prompt", "consent")
                .queryParam("state", estado)
                .queryParam("code_challenge", desafio)
                .queryParam("code_challenge_method", "S256")
                .encode().build().toUriString();
    }

    public Token trocarCodigo(String codigo, String verificador) {
        var form = formulario();
        form.add("code", codigo);
        form.add("code_verifier", verificador);
        form.add("redirect_uri", props.redirect());
        form.add("grant_type", "authorization_code");
        return token(form);
    }

    public String acesso(String refreshToken) {
        var form = formulario();
        form.add("refresh_token", refreshToken);
        form.add("grant_type", "refresh_token");
        return token(form).accessToken();
    }

    public void revogar(String token) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("token", token);
        http.post().uri("https://oauth2.googleapis.com/revoke").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form).retrieve().toBodilessEntity();
    }

    public List<Calendario> calendarios(String acesso) {
        List<Calendario> r = new ArrayList<>();
        String pagina = null;
        do {
            var uri = UriComponentsBuilder.fromUriString(AGENDA + "/users/me/calendarList").queryParam("maxResults", 250);
            if (pagina != null) uri.queryParam("pageToken", pagina);
            ListaCalendarios l = http.get().uri(uri.encode().build().toUri())
                    .headers(h -> h.setBearerAuth(acesso)).retrieve().body(ListaCalendarios.class);
            if (l == null) break;
            if (l.items() != null) r.addAll(l.items());
            pagina = l.nextPageToken();
        } while (pagina != null);
        return r;
    }

    public List<Evento> eventos(String acesso, String calendarioId, OffsetDateTime de, OffsetDateTime ate) {
        List<Evento> r = new ArrayList<>();
        String pagina = null;
        do {
            var uri = UriComponentsBuilder.fromUriString(AGENDA + "/calendars/{cal}/events")
                    .queryParam("singleEvents", true).queryParam("orderBy", "startTime")
                    .queryParam("timeMin", DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(de))
                    .queryParam("timeMax", DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(ate))
                    .queryParam("maxResults", POR_PAGINA);
            if (pagina != null) uri.queryParam("pageToken", pagina);
            ListaEventos l = http.get().uri(uri.encode().buildAndExpand(calendarioId).toUri())
                    .headers(h -> h.setBearerAuth(acesso)).retrieve().body(ListaEventos.class);
            if (l == null) break;
            if (l.items() != null) r.addAll(l.items());
            pagina = l.nextPageToken();
        } while (pagina != null);
        return r;
    }

    public String criarCalendario(String acesso, String nome, String fuso) {
        CalendarioCriado c = http.post().uri(AGENDA + "/calendars").headers(h -> h.setBearerAuth(acesso))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("summary", nome, "timeZone", fuso))
                .retrieve().body(CalendarioCriado.class);
        if (c == null || c.id() == null) throw new IllegalStateException("O Google não devolveu o id da agenda criada");
        return c.id();
    }

    public void excluirCalendario(String acesso, String calendarioId) {
        semSeNaoExiste(() -> http.delete().uri(AGENDA + "/calendars/{cal}", calendarioId)
                .headers(h -> h.setBearerAuth(acesso)).retrieve().toBodilessEntity());
    }

    public String criarEvento(String acesso, String calendarioId, CorpoEvento corpo) {
        Evento e = http.post().uri(AGENDA + "/calendars/{cal}/events", calendarioId).headers(h -> h.setBearerAuth(acesso))
                .contentType(MediaType.APPLICATION_JSON).body(corpo).retrieve().body(Evento.class);
        if (e == null || e.id() == null) throw new IllegalStateException("O Google não devolveu o id do evento criado");
        return e.id();
    }

    public boolean atualizarEvento(String acesso, String calendarioId, String eventoId, CorpoEvento corpo) {
        try {
            http.put().uri(AGENDA + "/calendars/{cal}/events/{ev}", calendarioId, eventoId).headers(h -> h.setBearerAuth(acesso))
                    .contentType(MediaType.APPLICATION_JSON).body(corpo).retrieve().toBodilessEntity();
            return true;
        } catch (HttpClientErrorException e) {
            if (naoExiste(e)) return false;
            throw e;
        }
    }

    public void excluirEvento(String acesso, String calendarioId, String eventoId) {
        semSeNaoExiste(() -> http.delete().uri(AGENDA + "/calendars/{cal}/events/{ev}", calendarioId, eventoId)
                .headers(h -> h.setBearerAuth(acesso)).retrieve().toBodilessEntity());
    }

    public static boolean naoExiste(HttpClientErrorException e) {
        return e.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND) || e.getStatusCode().isSameCodeAs(HttpStatus.GONE);
    }

    private Token token(LinkedMultiValueMap<String, String> form) {
        try {
            Token t = http.post().uri("https://oauth2.googleapis.com/token").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().body(Token.class);
            if (t == null || t.accessToken() == null) throw new AcessoNegado();
            return t;
        } catch (HttpClientErrorException e) {
            throw new AcessoNegado();
        }
    }

    private LinkedMultiValueMap<String, String> formulario() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("client_id", props.clientId());
        form.add("client_secret", props.clientSecret());
        return form;
    }

    private static void semSeNaoExiste(Runnable chamada) {
        try {
            chamada.run();
        } catch (HttpClientErrorException e) {
            if (!naoExiste(e)) throw e;
        }
    }
}
