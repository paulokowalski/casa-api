package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.config.monitor.MonitorConfig;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class ProgramacaoDoArRepository {

    private static final String TABELA = """
            CREATE TABLE IF NOT EXISTS ar_condicionado_programacao (
                aparelho       VARCHAR(100) NOT NULL PRIMARY KEY,
                desligar_em    DATETIME     NULL,
                tentando_desde DATETIME     NULL,
                nao_desligou   BOOLEAN      NOT NULL DEFAULT FALSE,
                limite_horas   INT          NULL
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """;

    private final JdbcTemplate jdbc;

    public ProgramacaoDoArRepository(@Qualifier(MonitorConfig.MONITOR) DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    public void criarTabela() {
        jdbc.execute(TABELA);
    }

    public List<Programacao> todas() {
        return jdbc.query("SELECT * FROM ar_condicionado_programacao", (rs, _) -> new Programacao(rs.getString("aparelho"),
                rs.getObject("desligar_em", LocalDateTime.class), rs.getObject("tentando_desde", LocalDateTime.class),
                rs.getBoolean("nao_desligou"), rs.getObject("limite_horas", Integer.class)));
    }

    public void programar(String aparelho, LocalDateTime desligarEm) {
        jdbc.update("""
                INSERT INTO ar_condicionado_programacao (aparelho, desligar_em) VALUES (?, ?)
                ON DUPLICATE KEY UPDATE desligar_em = VALUES(desligar_em), tentando_desde = NULL, nao_desligou = FALSE
                """, aparelho, desligarEm);
    }

    public void definirLimite(String aparelho, Integer horas) {
        jdbc.update("""
                INSERT INTO ar_condicionado_programacao (aparelho, limite_horas) VALUES (?, ?)
                ON DUPLICATE KEY UPDATE limite_horas = VALUES(limite_horas)
                """, aparelho, horas);
    }

    public boolean confirmarTentativa(Programacao p, LocalDateTime agora) {
        return jdbc.update("""
                UPDATE ar_condicionado_programacao SET tentando_desde = COALESCE(tentando_desde, ?)
                 WHERE aparelho = ? AND desligar_em = ?
                """, agora, p.aparelho(), p.desligarEm()) > 0;
    }

    public void desistir(Programacao p) {
        jdbc.update("UPDATE ar_condicionado_programacao SET nao_desligou = TRUE WHERE aparelho = ? AND desligar_em = ?",
                p.aparelho(), p.desligarEm());
    }

    public void esquecer(Programacao p) {
        jdbc.update("""
                UPDATE ar_condicionado_programacao SET desligar_em = NULL, tentando_desde = NULL, nao_desligou = FALSE
                 WHERE aparelho = ? AND desligar_em = ?
                """, p.aparelho(), p.desligarEm());
    }
}
