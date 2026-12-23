package com.kowalski.casaapi.crescimento.agenda;

import com.kowalski.casaapi.crescimento.album.CatalogoAlbum;
import com.kowalski.casaapi.crescimento.album.CatalogoAlbum.Lugar;
import com.kowalski.casaapi.crescimento.consulta.ConsultaMarcada;
import com.kowalski.casaapi.crescimento.consulta.ConsultaMarcadaRepository;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.crianca.Idade;
import com.kowalski.casaapi.crescimento.familia.FamiliaService;
import com.kowalski.casaapi.crescimento.vacina.VacinaAplicadaRepository;
import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.DoseResponse;
import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.SituacaoVacina;
import com.kowalski.casaapi.crescimento.vacina.VacinaService;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AgendaService {

    static final int DIAS_A_FRENTE = 60;
    private static final Set<SituacaoVacina> PENDENTES = EnumSet.of(SituacaoVacina.ATRASADA, SituacaoVacina.TOMAR_AGORA,
            SituacaoVacina.PROXIMA, SituacaoVacina.FUTURA);
    private static final Comparator<Compromisso> ORDEM = Comparator.comparing(Compromisso::data).thenComparing(Compromisso::tipo)
            .thenComparing(Compromisso::hora, Comparator.nullsFirst(Comparator.naturalOrder()));

    public enum TipoCompromisso { VACINA, CONSULTA, MESVERSARIO }

    @Schema(description = "Compromisso da agenda")
    public record Compromisso(TipoCompromisso tipo, LocalDate data,
                              @Schema(description = "Dias até a data (negativo = já passou)") int dias,
                              @Schema(description = "Vacina: só depois de 30 dias da data") boolean atrasado, String titulo, String detalhe,
                              @Schema(description = "Ids das vacinas, da consulta marcada ou a chave do álbum") List<String> referencias,
                              @Schema(description = "Só em CONSULTA, se foi marcada com hora") LocalTime hora,
                              @Schema(description = "Só em CONSULTA: já tem registro no diário") boolean realizada) {

        public Compromisso(TipoCompromisso tipo, LocalDate data, int dias, boolean atrasado, String titulo, String detalhe,
                           List<String> referencias) {
            this(tipo, data, dias, atrasado, titulo, detalhe, referencias, null, false);
        }
    }

    @Schema(description = "Compromisso de uma criança, para a agenda do usuário")
    public record CompromissoDaCrianca(UUID criancaId, String crianca, Compromisso compromisso) {
    }

    private final CriancaService criancas;
    private final FamiliaService familias;
    private final VacinaAplicadaRepository vacinas;
    private final ConsultaMarcadaRepository consultas;
    private final Clock relogio;

    @Transactional(readOnly = true)
    public List<CompromissoDaCrianca> doUsuario(long usuarioId, LocalDate de, LocalDate ate) {
        LocalDate hoje = LocalDate.now(relogio);
        List<CompromissoDaCrianca> r = new ArrayList<>();
        for (Crianca c : criancas.dasFamiliasSemVerificarAcesso(familias.idsDoUsuarioSemVerificarAcesso(usuarioId))) {
            List<DoseResponse> doses = VacinaService.montar(c, vacinas.findByCriancaId(c.getId()), hoje).grupos().stream()
                    .flatMap(g -> g.doses().stream()).toList();
            List<ConsultaMarcada> marcadas = consultas.findByCriancaIdAndDataBetweenOrderByDataAscHoraAsc(c.getId(), de, ate);
            noPeriodo(c, doses, marcadas, de, ate, hoje).forEach(x -> r.add(new CompromissoDaCrianca(c.getId(), c.getNome(), x)));
        }
        return r;
    }

    static List<Compromisso> noPeriodo(Crianca c, List<DoseResponse> doses, List<ConsultaMarcada> marcadas, LocalDate de,
                                       LocalDate ate, LocalDate hoje) {
        List<Compromisso> r = new ArrayList<>();
        Map<LocalDate, List<DoseResponse>> porData = new TreeMap<>();
        for (DoseResponse d : doses) {
            if (podeEntrar(d) && !d.dataPrevista().isBefore(de) && !d.dataPrevista().isAfter(ate))
                porData.computeIfAbsent(d.dataPrevista(), _ -> new ArrayList<>()).add(d);
        }
        porData.values().forEach(ds -> r.add(compromisso(ds, hoje)));
        CatalogoAlbum.mesversarios(c.getNascimento(), ate).stream()
                .filter(l -> l.meses() != null && l.meses() > 0)
                .filter(l -> !l.data(c.getNascimento()).isBefore(de) && !l.data(c.getNascimento()).isAfter(ate))
                .forEach(l -> r.add(new Compromisso(TipoCompromisso.MESVERSARIO, l.data(c.getNascimento()),
                        Idade.dias(hoje, l.data(c.getNascimento())), false, CatalogoAlbum.rotulo(l), "Hora da foto do álbum",
                        List.of(l.chave()))));
        marcadas.forEach(m -> r.add(compromisso(m, hoje)));
        r.sort(ORDEM);
        return r;
    }

    @Transactional(readOnly = true)
    public List<Compromisso> agenda(UUID criancaId) {
        Crianca c = criancas.carregar(criancaId, false);
        LocalDate hoje = LocalDate.now(relogio);
        return montar(c, VacinaService.montar(c, vacinas.findByCriancaId(criancaId), hoje).grupos().stream()
                .flatMap(g -> g.doses().stream()).toList(), consultas.findByCriancaIdAndRegistroIdIsNullOrderByDataAscHoraAsc(criancaId), hoje);
    }

    public static List<Compromisso> montar(Crianca c, List<DoseResponse> doses, List<ConsultaMarcada> abertas, LocalDate hoje) {
        List<Compromisso> r = new ArrayList<>();
        juntas(doses, SituacaoVacina.ATRASADA).ifPresent(ds -> r.add(compromisso(ds, hoje)));
        juntas(doses, SituacaoVacina.TOMAR_AGORA).ifPresent(ds -> r.add(compromisso(ds, hoje)));
        doses.stream().filter(AgendaService::podeEntrar)
                .filter(d -> d.dataPrevista().isAfter(hoje) && !d.dataPrevista().isAfter(hoje.plusDays(DIAS_A_FRENTE)))
                .collect(Collectors.groupingBy(DoseResponse::dataPrevista)).values().forEach(ds -> r.add(compromisso(ds, hoje)));
        CatalogoAlbum.mesversarios(c.getNascimento(), hoje).stream()
                .filter(l -> l.data(c.getNascimento()).isAfter(hoje.minusDays(1)))
                .min(Comparator.comparing((Lugar l) -> l.data(c.getNascimento())))
                .filter(l -> !l.data(c.getNascimento()).isAfter(hoje.plusDays(DIAS_A_FRENTE)))
                .ifPresent(l -> r.add(new Compromisso(TipoCompromisso.MESVERSARIO, l.data(c.getNascimento()),
                        Idade.dias(hoje, l.data(c.getNascimento())), false, CatalogoAlbum.rotulo(l), "Hora da foto do álbum", List.of(l.chave()))));
        abertas.stream().filter(m -> !m.getData().isBefore(hoje)).forEach(m -> r.add(compromisso(m, hoje)));
        r.sort(ORDEM);
        return r;
    }

    private static boolean podeEntrar(DoseResponse d) {
        return PENDENTES.contains(d.situacao()) && !d.aguardaAnterior();
    }

    private static Optional<List<DoseResponse>> juntas(List<DoseResponse> doses, SituacaoVacina situacao) {
        return Optional.of(doses.stream().filter(d -> d.situacao() == situacao).toList()).filter(ds -> !ds.isEmpty());
    }

    private static Compromisso compromisso(ConsultaMarcada m, LocalDate hoje) {
        return new Compromisso(TipoCompromisso.CONSULTA, m.getData(), Idade.dias(hoje, m.getData()), false,
                m.ehRetorno() ? "Consulta de retorno" : "Consulta", m.getProfissional(), List.of(m.getId().toString()), m.getHora(),
                !m.aberta());
    }

    private static Compromisso compromisso(List<DoseResponse> doses, LocalDate hoje) {
        LocalDate data = doses.stream().map(DoseResponse::dataPrevista).min(Comparator.naturalOrder()).orElseThrow();
        return new Compromisso(TipoCompromisso.VACINA, data, Idade.dias(hoje, data),
                doses.stream().anyMatch(d -> d.situacao() == SituacaoVacina.ATRASADA),
                doses.size() == 1 ? "Vacina: " + doses.getFirst().vacina() : doses.size() + " vacinas",
                doses.stream().map(d -> d.vacina() + " (" + d.dose() + ")").collect(Collectors.joining(", ")),
                doses.stream().map(DoseResponse::id).toList());
    }
}
