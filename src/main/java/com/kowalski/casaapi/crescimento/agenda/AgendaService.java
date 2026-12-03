package com.kowalski.casaapi.crescimento.agenda;

import com.kowalski.casaapi.crescimento.album.CatalogoAlbum;
import com.kowalski.casaapi.crescimento.album.CatalogoAlbum.Lugar;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.crianca.Idade;
import com.kowalski.casaapi.crescimento.diario.Registro;
import com.kowalski.casaapi.crescimento.diario.RegistroRepository;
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
import java.util.*;

@Service
@RequiredArgsConstructor
public class AgendaService {

    static final int DIAS_A_FRENTE = 60;

    public enum TipoCompromisso { VACINA, CONSULTA, MESVERSARIO }

    @Schema(description = "Compromisso da agenda")
    public record Compromisso(TipoCompromisso tipo, LocalDate data,
                              @Schema(description = "Dias até a data (negativo = atrasado)") int dias,
                              boolean atrasado, String titulo, String detalhe,
                              @Schema(description = "Ids das vacinas ou a chave do álbum") List<String> referencias) {
    }

    @Schema(description = "Compromisso de uma criança, para a agenda do usuário")
    public record CompromissoDaCrianca(UUID criancaId, String crianca, Compromisso compromisso) {
    }

    private final CriancaService criancas;
    private final FamiliaService familias;
    private final VacinaAplicadaRepository vacinas;
    private final RegistroRepository registros;
    private final Clock relogio;

    @Transactional(readOnly = true)
    public List<CompromissoDaCrianca> doUsuario(long usuarioId, LocalDate de, LocalDate ate) {
        LocalDate hoje = LocalDate.now(relogio);
        List<CompromissoDaCrianca> r = new ArrayList<>();
        for (Crianca c : criancas.dasFamiliasSemVerificarAcesso(familias.idsDoUsuarioSemVerificarAcesso(usuarioId))) {
            List<DoseResponse> doses = VacinaService.montar(c, vacinas.findByCriancaId(c.getId()), hoje).grupos().stream()
                    .flatMap(g -> g.doses().stream()).toList();
            List<LocalDate> retornos = registros.findByCriancaIdAndProximaConsultaBetweenAndRetornoRealizadoFalse(c.getId(), de, ate)
                    .stream().map(Registro::getProximaConsulta).distinct().toList();
            noPeriodo(c, doses, retornos, de, ate, hoje).forEach(x -> r.add(new CompromissoDaCrianca(c.getId(), c.getNome(), x)));
        }
        return r;
    }

    static List<Compromisso> noPeriodo(Crianca c, List<DoseResponse> doses, List<LocalDate> retornos, LocalDate de, LocalDate ate,
                                       LocalDate hoje) {
        List<Compromisso> r = new ArrayList<>();
        Map<LocalDate, List<DoseResponse>> porData = new TreeMap<>();
        for (DoseResponse d : doses) {
            boolean pendente = d.situacao() == SituacaoVacina.ATRASADA || d.situacao() == SituacaoVacina.TOMAR_AGORA
                    || d.situacao() == SituacaoVacina.PROXIMA || d.situacao() == SituacaoVacina.FUTURA;
            if (pendente && !d.dataPrevista().isBefore(de) && !d.dataPrevista().isAfter(ate))
                porData.computeIfAbsent(d.dataPrevista(), k -> new ArrayList<>()).add(d);
        }
        porData.forEach((data, ds) -> r.add(new Compromisso(TipoCompromisso.VACINA, data, Idade.dias(hoje, data), data.isBefore(hoje),
                ds.size() == 1 ? "Vacina: " + ds.getFirst().vacina() : ds.size() + " vacinas",
                String.join(", ", ds.stream().map(d -> d.vacina() + " (" + d.dose() + ")").toList()),
                ds.stream().map(DoseResponse::id).toList())));
        retornos.forEach(data -> r.add(new Compromisso(TipoCompromisso.CONSULTA, data, Idade.dias(hoje, data), false,
                "Consulta de retorno", null, List.of())));
        CatalogoAlbum.mesversarios(c.getNascimento(), ate).stream()
                .filter(l -> l.meses() != null && l.meses() > 0)
                .filter(l -> !l.data(c.getNascimento()).isBefore(de) && !l.data(c.getNascimento()).isAfter(ate))
                .forEach(l -> r.add(new Compromisso(TipoCompromisso.MESVERSARIO, l.data(c.getNascimento()),
                        Idade.dias(hoje, l.data(c.getNascimento())), false, CatalogoAlbum.rotulo(l), "Hora da foto do álbum",
                        List.of(l.chave()))));
        r.sort(Comparator.comparing(Compromisso::data).thenComparing(Compromisso::tipo));
        return r;
    }

    @Transactional(readOnly = true)
    public List<Compromisso> agenda(UUID criancaId) {
        Crianca c = criancas.carregar(criancaId, false);
        LocalDate hoje = LocalDate.now(relogio);
        return montar(c, VacinaService.montar(c, vacinas.findByCriancaId(criancaId), hoje).grupos().stream()
                .flatMap(g -> g.doses().stream()).toList(), registros.proximaConsulta(criancaId, hoje), hoje);
    }

    public static List<Compromisso> montar(Crianca c, List<DoseResponse> doses, LocalDate proximaConsulta, LocalDate hoje) {
        List<Compromisso> r = new ArrayList<>();
        Map<LocalDate, List<DoseResponse>> porData = new TreeMap<>();
        for (DoseResponse d : doses) {
            boolean pendente = d.situacao() == SituacaoVacina.ATRASADA || d.situacao() == SituacaoVacina.TOMAR_AGORA
                    || (d.situacao() == SituacaoVacina.PROXIMA || d.situacao() == SituacaoVacina.FUTURA) && !d.dataPrevista().isAfter(hoje.plusDays(DIAS_A_FRENTE));
            if (pendente) porData.computeIfAbsent(d.dataPrevista().isBefore(hoje) ? hoje : d.dataPrevista(), k -> new ArrayList<>()).add(d);
        }
        porData.forEach((data, ds) -> {
            boolean atrasado = ds.stream().anyMatch(d -> d.dataPrevista().isBefore(hoje));
            LocalDate mais = ds.stream().map(DoseResponse::dataPrevista).min(Comparator.naturalOrder()).orElse(data);
            r.add(new Compromisso(TipoCompromisso.VACINA, atrasado ? mais : data, Idade.dias(hoje, atrasado ? mais : data), atrasado,
                    ds.size() == 1 ? "Vacina: " + ds.getFirst().vacina() : ds.size() + " vacinas",
                    String.join(", ", ds.stream().map(d -> d.vacina() + " (" + d.dose() + ")").toList()),
                    ds.stream().map(DoseResponse::id).toList()));
        });
        if (proximaConsulta != null)
            r.add(new Compromisso(TipoCompromisso.CONSULTA, proximaConsulta, Idade.dias(hoje, proximaConsulta), false,
                    "Consulta de retorno", null, List.of()));
        CatalogoAlbum.mesversarios(c.getNascimento(), hoje).stream()
                .filter(l -> l.data(c.getNascimento()).isAfter(hoje.minusDays(1)))
                .min(Comparator.comparing((Lugar l) -> l.data(c.getNascimento())))
                .filter(l -> !l.data(c.getNascimento()).isAfter(hoje.plusDays(DIAS_A_FRENTE)))
                .ifPresent(l -> r.add(new Compromisso(TipoCompromisso.MESVERSARIO, l.data(c.getNascimento()),
                        Idade.dias(hoje, l.data(c.getNascimento())), false, CatalogoAlbum.rotulo(l), "Hora da foto do álbum", List.of(l.chave()))));
        r.sort(Comparator.comparing(Compromisso::data).thenComparing(Compromisso::tipo));
        return r;
    }
}
