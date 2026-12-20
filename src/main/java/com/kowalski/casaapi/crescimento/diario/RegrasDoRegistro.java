package com.kowalski.casaapi.crescimento.diario;

import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.Idade;
import com.kowalski.casaapi.crescimento.diario.RegistroDtos.RegistroInput;
import com.kowalski.casaapi.crescimento.medida.Medicao;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class RegrasDoRegistro {

    private RegrasDoRegistro() {
    }

    static LocalDate retornoValidado(Crianca c, RegistroInput d) {
        if (d.data().isBefore(c.getNascimento())) throw new RegraDeNegocioException("A data é anterior ao nascimento");
        LocalDate retorno = d.tipo() == TipoRegistro.CONSULTA ? d.proximaConsulta() : null;
        if (retorno != null && (retorno.isBefore(d.data()) || retorno.isAfter(d.data().plusYears(2))))
            throw new RegraDeNegocioException("O retorno deve ser depois da consulta (até 2 anos)");
        return retorno;
    }

    static void exigirFotosOuMedidas(RegistroInput d, ConteudoDoRegistro conteudo, List<UUID> fotoIds) {
        boolean temMedida = d.pesoKg() != null || d.comprimentoCm() != null || d.perimetroCm() != null;
        if (conteudo.albumChave() != null && fotoIds.isEmpty())
            throw new RegraDeNegocioException("Escolha pelo menos uma foto para o álbum");
        if (d.tipo() == TipoRegistro.PESAGEM && !temMedida) throw new RegraDeNegocioException("Informe pelo menos uma medida");
        if (d.tipo() == TipoRegistro.MOMENTO && conteudo.texto() == null && fotoIds.isEmpty())
            throw new RegraDeNegocioException("Escreva algo ou escolha uma foto");
    }

    static Map<UUID, int[]> ganhos(List<Medicao> meds) {
        Map<UUID, int[]> r = new HashMap<>();
        Medicao ant = null;
        for (Medicao m : meds.stream().filter(x -> x.getPesoKg() != null).sorted(Comparator.comparing(Medicao::getData)).toList()) {
            if (ant != null) r.put(m.getId(), new int[]{(int) Math.round((m.getPesoKg() - ant.getPesoKg()) * 1000), Idade.dias(ant.getData(), m.getData())});
            ant = m;
        }
        return r;
    }

    static int mesDeVida(Crianca c, LocalDate data) {
        return Idade.mesesCompletos(c.getNascimento(), data);
    }

    static String vazioViraNulo(String s) {
        return s == null || s.isEmpty() ? null : s;
    }
}
