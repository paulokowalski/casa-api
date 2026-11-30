package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.HomeAssistantIndisponivelException;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

class HistoricoHomeAssistant {

    private static final String ESTADOS = """
            SELECT s.last_updated_ts AS momento, s.state AS valor
              FROM states s
              JOIN states_meta m ON m.metadata_id = s.metadata_id
             WHERE m.entity_id = ? AND s.last_updated_ts >= ? AND s.last_updated_ts < ?
             ORDER BY s.last_updated_ts
            """;

    private static final String ESTADOS_POR_HORA = """
            SELECT st.start_ts AS momento, st.state AS valor
              FROM statistics st
              JOIN statistics_meta m ON m.id = st.metadata_id
             WHERE m.statistic_id = ? AND st.start_ts >= ? AND st.start_ts < ?
             ORDER BY st.start_ts
            """;

    private static final String MEDIAS_POR_HORA = """
            SELECT st.start_ts AS momento, st.mean AS valor
              FROM statistics st
              JOIN statistics_meta m ON m.id = st.metadata_id
             WHERE m.statistic_id = ? AND st.start_ts >= ? AND st.start_ts < ?
             ORDER BY st.start_ts
            """;

    private final JdbcTemplate jdbc;

    HistoricoHomeAssistant(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    List<Leitura> estados(String sensor, Instant inicio, Instant fim) {
        return consultar(ESTADOS, sensor, inicio, fim);
    }

    List<Leitura> estadosPorHora(String sensor, Instant inicio, Instant fim) {
        return consultar(ESTADOS_POR_HORA, sensor, inicio, fim);
    }

    List<Leitura> mediasPorHora(String sensor, Instant inicio, Instant fim) {
        return consultar(MEDIAS_POR_HORA, sensor, inicio, fim);
    }

    private List<Leitura> consultar(String sql, String sensor, Instant inicio, Instant fim) {
        try {
            return jdbc.query(sql, (rs, _) -> Leitura.de(rs.getDouble("momento"), rs.getString("valor")),
                            sensor, inicio.getEpochSecond(), fim.getEpochSecond()).stream()
                    .flatMap(Optional::stream)
                    .toList();
        } catch (DataAccessException | IllegalArgumentException e) {
            throw new HomeAssistantIndisponivelException("Histórico do Home Assistant indisponível", e);
        }
    }

    record Leitura(Instant momento, double valor) {

        static Optional<Leitura> de(double segundos, String valor) {
            if (valor == null) return Optional.empty();
            try {
                double numero = Double.parseDouble(valor.strip());
                return Double.isFinite(numero)
                        ? Optional.of(new Leitura(Instant.ofEpochMilli(Math.round(segundos * 1000)), numero))
                        : Optional.empty();
            } catch (NumberFormatException _) {
                return Optional.empty();
            }
        }
    }
}
