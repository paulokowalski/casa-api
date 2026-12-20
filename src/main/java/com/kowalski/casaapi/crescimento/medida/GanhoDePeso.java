package com.kowalski.casaapi.crescimento.medida;

import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.Idade;
import com.kowalski.casaapi.crescimento.medida.MedidaDtos.*;

import java.util.List;
import java.util.Optional;

final class GanhoDePeso {

    private GanhoDePeso() {
    }

    static Optional<GanhoPeso> calcular(Crianca c, List<Medicao> pesos) {
        if (pesos.size() < 2) return Optional.empty();
        Medicao b = pesos.getLast();
        Medicao a = null;
        for (int i = pesos.size() - 2; i >= 0; i--) {
            if (Idade.dias(pesos.get(i).getData(), b.getData()) >= 21) { a = pesos.get(i); break; }
        }
        if (a == null) a = pesos.get(pesos.size() - 2);
        int dias = Idade.dias(a.getData(), b.getData());
        if (dias <= 0) return Optional.empty();
        int gramas = (int) Math.round((b.getPesoKg() - a.getPesoKg()) * 1000);
        double porDia = (double) gramas / dias;
        int[] esperado = ganhoEsperado(Idade.diasCurva(c, b.getData()));
        String situacao = porDia < esperado[0] * 0.6 ? "ABAIXO" : porDia > esperado[1] * 1.6 ? "ACIMA" : "ESPERADO";
        return Optional.of(new GanhoPeso(gramas, dias, AvaliacaoCrescimento.arred(porDia, 1), esperado[0], esperado[1], situacao));
    }

    private static int[] ganhoEsperado(int dias) {
        double meses = dias / AvaliacaoCrescimento.DIAS_MES;
        if (meses < 3) return new int[]{25, 35};
        if (meses < 6) return new int[]{15, 25};
        if (meses < 12) return new int[]{10, 15};
        return new int[]{5, 10};
    }
}
