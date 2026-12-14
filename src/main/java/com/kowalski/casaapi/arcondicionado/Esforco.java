package com.kowalski.casaapi.arcondicionado;

import java.util.Set;

public enum Esforco {
    SEM_DADOS, DESLIGADO, BAIXO, MEDIO, MAXIMO;

    static final double DIFERENCA_MAXIMO = 1.5;
    static final double DIFERENCA_MEDIO = 0.5;
    static final double PARTE_MAXIMO = 0.8;
    static final double PARTE_MEDIO = 0.4;
    static final Set<String> MODOS_LIGADO = Set.of("cool", "heat", "heat_cool", "auto", "dry", "fan_only");
    static final Set<String> MODOS = Set.of("off", "cool", "heat", "heat_cool", "auto", "dry", "fan_only",
            "unavailable", "unknown");

    public static boolean ligado(String modo) {
        return modo != null && MODOS_LIGADO.contains(modo);
    }

    public static Esforco de(String modo, Double ajustado, Double ambiente) {
        if ("off".equals(modo)) return DESLIGADO;
        if (!ligado(modo)) return SEM_DADOS;
        if ("fan_only".equals(modo)) return BAIXO;
        if (ajustado == null || ambiente == null) return SEM_DADOS;
        double diferenca = Math.round(falta(modo, ajustado, ambiente) * 10) / 10.0;
        if (diferenca >= DIFERENCA_MAXIMO) return MAXIMO;
        if (diferenca >= DIFERENCA_MEDIO) return MEDIO;
        return BAIXO;
    }

    public static Esforco de(String modo, Double ajustado, Double ambiente, Double potencia, Double referencia) {
        if (potencia == null || referencia == null || !ligado(modo) || "fan_only".equals(modo)) {
            return de(modo, ajustado, ambiente);
        }
        double parte = potencia / referencia;
        if (parte >= PARTE_MAXIMO) return MAXIMO;
        if (parte >= PARTE_MEDIO) return MEDIO;
        return BAIXO;
    }

    private static double falta(String modo, double ajustado, double ambiente) {
        return switch (modo) {
            case "heat" -> ajustado - ambiente;
            case "auto", "heat_cool" -> Math.abs(ambiente - ajustado);
            default -> ambiente - ajustado;
        };
    }
}
