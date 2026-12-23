package com.kowalski.casaapi.crescimento.vacina;

import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class CatalogoVacinas {

    public static final String VERSAO = "pni-2026.10";
    public static final String AVISO = "Calendário Nacional de Vacinação do SUS de 2026 para crianças até 6 anos (Ministério da Saúde, atualizado "
            + "em 08/10/2026). Confira sempre com a caderneta e a unidade de saúde: o esquema pode mudar por estado, campanha "
            + "ou indicação médica. A vacina da gripe é anual.";

    private static final String PENTA = "Pentavalente";
    private static final String VIP = "VIP (poliomielite)";
    private static final String ROTAVIRUS = "Rotavírus";
    private static final String PNEUMO = "Pneumocócica (10 ou 20-valente)";
    private static final String MENINGO_C = "Meningocócica C";
    private static final String COVID = "Covid-19";
    private static final String GRIPE = "Influenza (gripe)";
    private static final String FEBRE_AMARELA = "Febre amarela";
    private static final String DTP = "DTP (tríplice bacteriana)";
    private static final String PRIMEIRA = "1ª dose";
    private static final String SEGUNDA = "2ª dose";
    private static final String TERCEIRA = "3ª dose";
    private static final String ANUAL = "dose anual";

    private static final int UM_ANO = 12;
    private static final int DOIS_ANOS = 24;
    private static final int CINCO_ANOS = 60;
    private static final int SEIS_ANOS = 72;
    private static final int SETE_ANOS = 84;

    private static final Period DIAS_60 = Period.ofDays(60);
    private static final Period DIAS_30 = Period.ofDays(30);
    private static final Period MESES_6 = Period.ofMonths(6);
    private static final Period MESES_12 = Period.ofMonths(12);

    public record Dose(String id, String vacina, String dose, int meses, Integer mesesLimite, String anterior, Period intervalo) {

        Dose ate(int mesesLimite) {
            return new Dose(id, vacina, dose, meses, mesesLimite, anterior, intervalo);
        }

        Dose depoisDe(String anterior, Period intervalo) {
            return new Dose(id, vacina, dose, meses, mesesLimite, anterior, intervalo);
        }

        boolean ehGripe() {
            return vacina.equals(GRIPE);
        }
    }

    public static final List<Dose> DOSES = List.of(
            d("bcg", "BCG", "dose única", 0).ate(CINCO_ANOS),
            d("hepb", "Hepatite B", "ao nascer", 0).ate(1),
            d("penta1", PENTA, PRIMEIRA, 2).ate(SETE_ANOS),
            d("vip1", VIP, PRIMEIRA, 2).ate(CINCO_ANOS),
            d("pneumo1", PNEUMO, PRIMEIRA, 2).ate(UM_ANO),
            d("rota1", ROTAVIRUS, PRIMEIRA, 2).ate(UM_ANO),
            d("menc1", MENINGO_C, PRIMEIRA, 3).ate(UM_ANO),
            d("penta2", PENTA, SEGUNDA, 4).ate(SETE_ANOS).depoisDe("penta1", DIAS_60),
            d("vip2", VIP, SEGUNDA, 4).ate(CINCO_ANOS).depoisDe("vip1", DIAS_60),
            d("pneumo2", PNEUMO, SEGUNDA, 4).ate(UM_ANO).depoisDe("pneumo1", DIAS_60),
            d("rota2", ROTAVIRUS, SEGUNDA, 4).ate(DOIS_ANOS).depoisDe("rota1", DIAS_60),
            d("menc2", MENINGO_C, SEGUNDA, 5).ate(UM_ANO).depoisDe("menc1", DIAS_60),
            d("penta3", PENTA, TERCEIRA, 6).ate(SETE_ANOS).depoisDe("penta2", DIAS_60),
            d("vip3", VIP, TERCEIRA, 6).ate(CINCO_ANOS).depoisDe("vip2", DIAS_60),
            d("covid1", COVID, PRIMEIRA, 6).ate(CINCO_ANOS),
            d("flu1", GRIPE, "1ª dose (anual)", 6).ate(SEIS_ANOS),
            d("covid2", COVID, SEGUNDA, 7).ate(CINCO_ANOS).depoisDe("covid1", Period.ofDays(28)),
            d("flu2", GRIPE, "2ª dose (só na primeira vez)", 7).ate(SEIS_ANOS).depoisDe("flu1", DIAS_30),
            d("fa1", FEBRE_AMARELA, PRIMEIRA, 9),
            d("covid3", COVID, "3ª dose (conforme a vacina usada)", 9).ate(CINCO_ANOS).depoisDe("covid2", Period.ofDays(56)),
            d("pneumoR", PNEUMO, "reforço", 12).ate(CINCO_ANOS).depoisDe("pneumo2", DIAS_60),
            d("acwy", "Meningocócica ACWY", "reforço", 12).ate(CINCO_ANOS).depoisDe("menc2", DIAS_60),
            d("scr1", "Tríplice viral (sarampo, caxumba, rubéola)", PRIMEIRA, 12),
            d("dtp1", DTP, "1º reforço", 15).ate(SETE_ANOS).depoisDe("penta3", MESES_6),
            d("vipR", VIP, "1º reforço", 15).ate(CINCO_ANOS).depoisDe("vip3", MESES_6),
            d("hepa", "Hepatite A", "dose única", 15).ate(CINCO_ANOS),
            d("tetra", "Tríplice viral e varicela", "2ª dose da tríplice e 1ª da varicela", 15).depoisDe("scr1", DIAS_30),
            d("flu3", GRIPE, ANUAL, 18).ate(SEIS_ANOS).depoisDe("flu2", MESES_12),
            d("flu4", GRIPE, ANUAL, 30).ate(SEIS_ANOS).depoisDe("flu3", MESES_12),
            d("flu5", GRIPE, ANUAL, 42).ate(SEIS_ANOS).depoisDe("flu4", MESES_12),
            d("dtp2", DTP, "2º reforço", 48).ate(SETE_ANOS).depoisDe("dtp1", MESES_6),
            d("vipR2", VIP, "2º reforço", 48).ate(CINCO_ANOS).depoisDe("vipR", MESES_6),
            d("faR", FEBRE_AMARELA, "reforço", 48).depoisDe("fa1", DIAS_30),
            d("vari2", "Varicela", SEGUNDA, 48).ate(SETE_ANOS).depoisDe("tetra", Period.ofMonths(3)),
            d("flu6", GRIPE, ANUAL, 54).ate(SEIS_ANOS).depoisDe("flu5", MESES_12),
            d("flu7", GRIPE, ANUAL, 66).ate(SEIS_ANOS).depoisDe("flu6", MESES_12));

    private static final Map<String, Dose> POR_ID = DOSES.stream().collect(Collectors.toMap(Dose::id, Function.identity()));

    private CatalogoVacinas() {
    }

    private static Dose d(String id, String vacina, String dose, int meses) {
        return new Dose(id, vacina, dose, meses, null, null, null);
    }

    public static Optional<Dose> dose(String id) {
        return Optional.ofNullable(POR_ID.get(id));
    }
}
