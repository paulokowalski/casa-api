package com.kowalski.casaapi.crescimento.crianca;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public final class Idade {
    public static final int DIAS_CORRECAO = 730;
    private static final double TERMO_SEMANAS = 40;

    private Idade() {
    }

    public static int dias(LocalDate nascimento, LocalDate data) {
        return (int) ChronoUnit.DAYS.between(nascimento, data);
    }

    public static boolean prematuro(Crianca c) {
        return c.getIdadeGestacionalSemanas() != null && c.getIdadeGestacionalSemanas() < 37;
    }

    public static int correcao(Crianca c) {
        return prematuro(c) ? (int) Math.round((TERMO_SEMANAS - c.getIdadeGestacionalSemanas()) * 7) : 0;
    }

    public static int diasCurva(Crianca c, LocalDate data) {
        int dias = dias(c.getNascimento(), data);
        return dias < DIAS_CORRECAO ? dias - correcao(c) : dias;
    }

    public static Integer diasCorrigidos(Crianca c, LocalDate data) {
        int dias = dias(c.getNascimento(), data);
        return prematuro(c) && dias < DIAS_CORRECAO ? dias - correcao(c) : null;
    }

    public static int mesesCompletos(LocalDate nascimento, LocalDate data) {
        if (data.isBefore(nascimento)) return 0;
        Period p = Period.between(nascimento, data);
        int m = p.getYears() * 12 + p.getMonths();
        while (!nascimento.plusMonths(m + 1L).isAfter(data)) m++;
        return m;
    }

    public static String texto(LocalDate nascimento, LocalDate data) {
        if (data.isBefore(nascimento)) return "antes do nascimento";
        int meses = mesesCompletos(nascimento, data);
        int anos = meses / 12;
        int mesesDoAno = meses % 12;
        int diasDoMes = dias(nascimento.plusMonths(meses), data);
        List<String> partes = new ArrayList<>();
        if (anos > 0) partes.add(anos + (anos == 1 ? " ano" : " anos"));
        if (mesesDoAno > 0) partes.add(mesesDoAno + (mesesDoAno == 1 ? " mês" : " meses"));
        if (diasDoMes > 0 || partes.isEmpty()) partes.add(diasDoMes + (diasDoMes == 1 ? " dia" : " dias"));
        if (partes.size() == 1) return partes.getFirst();
        return String.join(", ", partes.subList(0, partes.size() - 1)) + " e " + partes.getLast();
    }
}
