package com.kowalski.casaapi.servidor;

import java.sql.ResultSet;
import java.sql.SQLException;

final class ColunasDoMonitor {

    private ColunasDoMonitor() {
    }

    static Double numero(ResultSet rs, String coluna) throws SQLException {
        double v = rs.getDouble(coluna);
        return rs.wasNull() ? null : v;
    }

    static Long inteiro(ResultSet rs, String coluna) throws SQLException {
        Double v = numero(rs, coluna);
        return v == null ? null : Math.round(v);
    }

    static String corte(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
