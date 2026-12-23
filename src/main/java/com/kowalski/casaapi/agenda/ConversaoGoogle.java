package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.agenda.GoogleDtos.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.NumberFormat;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class ConversaoGoogle {

    static final String FERIADOS_DO_BRASIL = "pt-br.brazilian#holiday@group.v.calendar.google.com";
    static final String CHAVE_CASA = "casaChave";
    static final DateTimeFormatter RFC3339 = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");
    private static final Map<TipoItem, String> COR = Map.of(TipoItem.COMPROMISSO, "9", TipoItem.CONTA, "5",
            TipoItem.FATURA, "11", TipoItem.CONSULTA, "7", TipoItem.VACINA, "10", TipoItem.MESVERSARIO, "4",
            TipoItem.CUIDADO, "6");

    private ConversaoGoogle() {
    }

    static boolean ehFeriados(String calendarioId) {
        return calendarioId != null && calendarioId.contains("#holiday@");
    }

    static Optional<EventoGoogleSalvo> deGoogle(Long pessoaId, String calendarioId, String calendario, boolean feriado,
                                                Evento e, ZoneId fuso) {
        if (e == null || e.id() == null || e.start() == null || "cancelled".equals(e.status())) return Optional.empty();
        LocalDate data;
        LocalTime hora = null;
        LocalDate ultimoDia;
        if (e.start().dateTime() != null) {
            ZonedDateTime inicio = OffsetDateTime.parse(e.start().dateTime()).atZoneSameInstant(fuso);
            data = inicio.toLocalDate();
            hora = inicio.toLocalTime().withSecond(0).withNano(0);
            ultimoDia = e.end() != null && e.end().dateTime() != null
                    ? OffsetDateTime.parse(e.end().dateTime()).atZoneSameInstant(fuso).toLocalDate() : data;
        } else if (e.start().date() != null) {
            data = LocalDate.parse(e.start().date());
            ultimoDia = e.end() != null && e.end().date() != null ? LocalDate.parse(e.end().date()).minusDays(1) : data;
        } else {
            return Optional.empty();
        }
        String titulo = e.summary() == null || e.summary().isBlank() ? "(sem título)" : e.summary().strip();
        return Optional.of(new EventoGoogleSalvo(new EventoGoogleSalvo.Id(pessoaId, calendarioId, e.id()), calendario, titulo,
                data, hora, ultimoDia.isAfter(data) ? ultimoDia : null, e.location(), e.htmlLink(), feriado));
    }

    static ItemAgenda item(EventoGoogleSalvo e) {
        List<String> detalhe = new ArrayList<>();
        if (e.getDataFim() != null) detalhe.add("até " + DIA_MES.format(e.getDataFim()));
        if (!e.isFeriado() && e.getCalendario() != null) detalhe.add(e.getCalendario());
        Alerta alerta = e.isFeriado() ? null : e.getHora() != null ? Alerta.UMA_HORA_ANTES : Alerta.NO_DIA;
        return new ItemAgenda("google:" + resumo(e.getId().calendarioId() + ":" + e.getId().eventoId()),
                e.isFeriado() ? TipoItem.FERIADO : TipoItem.GOOGLE, e.getData(), e.getHora(), e.getTitulo(),
                detalhe.isEmpty() ? null : String.join(" · ", detalhe), e.getLocal(), null, false, null, alerta, e.getLink());
    }

    static boolean vaiParaOGoogle(ItemAgenda i) {
        return i.tipo() != TipoItem.GOOGLE && i.tipo() != TipoItem.FERIADO;
    }

    static CorpoEvento paraGoogle(ItemAgenda i, ZoneId fuso) {
        String titulo = (i.concluido() ? "✓ " : "") + i.titulo() + (i.valor() != null ? " · " + reais(i.valor()) : "");
        List<String> descricao = new ArrayList<>();
        if (i.detalhe() != null) descricao.add(i.detalhe());
        descricao.add("Da agenda da casa.");
        Momento inicio;
        Momento fim;
        if (i.hora() != null) {
            ZonedDateTime z = i.data().atTime(i.hora()).atZone(fuso);
            inicio = new Momento(null, RFC3339.format(z), fuso.getId());
            fim = new Momento(null, RFC3339.format(z.plusHours(1)), fuso.getId());
        } else {
            LocalDate ultimoDia = i.dataFim() != null ? i.dataFim() : i.data();
            inicio = new Momento(i.data().toString(), null, null);
            fim = new Momento(ultimoDia.plusDays(1).toString(), null, null);
        }
        return new CorpoEvento(titulo, String.join("\n\n", descricao), i.local(), inicio, fim, COR.get(i.tipo()),
                i.tipo() == TipoItem.COMPROMISSO ? "opaque" : "transparent", new Lembretes(false, List.of()),
                new Propriedades(Map.of(CHAVE_CASA, i.chave())));
    }

    static String hash(CorpoEvento corpo) {
        return resumoCompleto(corpo.toString());
    }

    static String reais(BigDecimal v) {
        return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(v).replace(' ', ' ');
    }

    private static String resumo(String texto) {
        return resumoCompleto(texto).substring(0, 32);
    }

    private static String resumoCompleto(String texto) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
