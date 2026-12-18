package com.kowalski.casaapi.servidor;

import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class LeituraSmart {

    static final Duration SMART_VALIDADE = Duration.ofMinutes(5);

    private LeituraSmart() {
    }

    public record DiscoSmart(String dispositivo, String modelo, String tipo, Double temperatura, String estado,
                             List<String> dispositivos, SaudeSmart saude) {
    }

    public record MontagemHost(String ponto, String dispositivo, long total, long usado, long disponivel) {
    }

    public record ArquivoSmart(List<DiscoSmart> discos, List<MontagemHost> montagens) {
        static final ArquivoSmart VAZIO = new ArquivoSmart(List.of(), List.of());
    }

    static List<DiscoSmart> lerDiscos(Path arquivo, OffsetDateTime agora) {
        return lerArquivo(arquivo, agora).discos();
    }

    static ArquivoSmart lerArquivo(Path arquivo, OffsetDateTime agora) {
        if (arquivo == null || !Files.isReadable(arquivo)) return ArquivoSmart.VAZIO;
        try {
            Map<?, ?> json = JsonMapper.shared().readValue(arquivo, Map.class);
            OffsetDateTime lidoEm = OffsetDateTime.parse(String.valueOf(json.get("lidoEm")));
            if (lidoEm.isBefore(agora.minus(SMART_VALIDADE))) return ArquivoSmart.VAZIO;
            List<MontagemHost> montagens = new ArrayList<>();
            if (json.get("montagens") instanceof List<?> ms) {
                for (Object o : ms) {
                    if (!(o instanceof Map<?, ?> m) || m.get("ponto") == null) continue;
                    Long total = inteiro(m.get("total")), usado = inteiro(m.get("usado")), disp = inteiro(m.get("disponivel"));
                    if (total == null || usado == null || disp == null) continue;
                    montagens.add(new MontagemHost(textoDe(m.get("ponto")), textoDe(m.get("dispositivo")), total, usado, disp));
                }
            }
            List<DiscoSmart> lista = new ArrayList<>();
            if (json.get("discos") instanceof List<?> discos) {
                for (Object o : discos) {
                    if (!(o instanceof Map<?, ?> d)) continue;
                    List<String> devs = d.get("dispositivos") instanceof List<?> l
                            ? l.stream().map(String::valueOf).toList() : List.of();
                    lista.add(new DiscoSmart(textoDe(d.get("dispositivo")), textoDe(d.get("modelo")),
                            textoDe(d.get("tipo")), decimal(d.get("temperatura")), textoDe(d.get("estado")), devs,
                            d.get("saude") instanceof Map<?, ?> saude ? lerSaude(saude) : null));
                }
            }
            return new ArquivoSmart(List.copyOf(lista), List.copyOf(montagens));
        } catch (RuntimeException _) {
            return ArquivoSmart.VAZIO;
        }
    }

    static SaudeSmart lerSaude(Map<?, ?> s) {
        OffsetDateTime lidoEm;
        try {
            lidoEm = s.get("lidoEm") == null ? null : OffsetDateTime.parse(String.valueOf(s.get("lidoEm")));
        } catch (DateTimeParseException _) {
            lidoEm = null;
        }
        Map<Integer, Long> atributos = new LinkedHashMap<>();
        if (s.get("atributos") instanceof Map<?, ?> m) {
            m.forEach((id, valor) -> {
                try {
                    Long v = inteiro(valor);
                    if (v != null) atributos.put(Integer.parseInt(String.valueOf(id)), v);
                } catch (NumberFormatException _) {
                }
            });
        }
        List<SaudeSmart.Falha> falhas = new ArrayList<>();
        if (s.get("falhas") instanceof List<?> l) {
            for (Object o : l) {
                if (o instanceof Map<?, ?> f) falhas.add(new SaudeSmart.Falha(textoDe(f.get("atributo")), textoDe(f.get("quando"))));
            }
        }
        SaudeSmart.Nvme nvme = s.get("nvme") instanceof Map<?, ?> n ? new SaudeSmart.Nvme(inteiro(n.get("avisoCritico")),
                inteiro(n.get("reservaDisponivel")), inteiro(n.get("reservaMinima")), inteiro(n.get("desgaste")),
                inteiro(n.get("errosMidia")), inteiro(n.get("errosRegistrados")), inteiro(n.get("desligamentosInesperados")),
                inteiro(n.get("minutosAcimaAviso")), inteiro(n.get("minutosAcimaCritico")), inteiro(n.get("bytesEscritos")),
                inteiro(n.get("bytesLidos"))) : null;
        return new SaudeSmart(lidoEm, s.get("aprovado") instanceof Boolean b ? b : null, inteiro(s.get("horasLigado")),
                inteiro(s.get("vezesLigado")), decimal(s.get("temperaturaMinVida")), decimal(s.get("temperaturaMaxVida")),
                decimal(s.get("temperaturaLimite")), decimal(s.get("temperaturaLimiteAbsoluto")),
                inteiro(s.get("vezesAcimaLimite")), Map.copyOf(atributos), List.copyOf(falhas), nvme);
    }

    private static Double decimal(Object o) {
        return o instanceof Number n ? n.doubleValue() : null;
    }

    private static Long inteiro(Object o) {
        return o instanceof Number n ? n.longValue() : null;
    }

    private static String textoDe(Object o) {
        return o == null ? null : o.toString();
    }
}
