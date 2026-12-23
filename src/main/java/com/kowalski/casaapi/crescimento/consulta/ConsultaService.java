package com.kowalski.casaapi.crescimento.consulta;

import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.ConsultaInput;
import com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.ConsultaResponse;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.crianca.Idade;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ConsultaService {

    private static final int ANOS_A_FRENTE = 2;

    private final ConsultaMarcadaRepository consultas;
    private final CriancaService criancas;
    private final AcessoFamilia acesso;
    private final Clock relogio;

    @Transactional(readOnly = true)
    public List<ConsultaResponse> abertas(UUID criancaId) {
        criancas.carregar(criancaId, false);
        return abertasDa(criancaId).stream().map(this::resposta).toList();
    }

    @Transactional
    public ConsultaResponse marcar(UUID criancaId, ConsultaInput dados) {
        criancas.carregar(criancaId, true);
        exigirHorarioLivre(criancaId, null, dados);
        ConsultaMarcada nova = ConsultaMarcada.nova(criancaId, null, acesso.usuarioId(), relogio.instant());
        nova.marcarPara(dados.data(), dados.hora(), dados.profissional(), relogio.instant());
        return resposta(consultas.save(nova));
    }

    @Transactional
    public ConsultaResponse remarcar(UUID criancaId, UUID id, ConsultaInput dados) {
        criancas.carregar(criancaId, true);
        ConsultaMarcada marcada = abertaDaCrianca(criancaId, id);
        exigirHorarioLivre(criancaId, id, dados);
        marcada.marcarPara(dados.data(), dados.hora(), dados.profissional(), relogio.instant());
        return resposta(marcada);
    }

    @Transactional
    public void desmarcar(UUID criancaId, UUID id) {
        criancas.carregar(criancaId, true);
        consultas.delete(abertaDaCrianca(criancaId, id));
    }

    @Transactional
    public void definirRetorno(UUID criancaId, UUID origemId, LocalDate retorno, String profissional) {
        Optional<ConsultaMarcada> atual = consultas.findFirstByOrigemIdAndRegistroIdIsNull(origemId);
        if (retorno == null || retorno.isBefore(LocalDate.now(relogio))) {
            atual.ifPresent(consultas::delete);
            return;
        }
        if (atual.isPresent()) {
            ConsultaMarcada marcada = atual.get();
            if (horarioOcupado(criancaId, marcada.getId(), retorno, marcada.getHora())) {
                consultas.delete(marcada);
                return;
            }
            marcada.marcarPara(retorno, marcada.getHora(), marcada.getProfissional(), relogio.instant());
            return;
        }
        if (abertasDa(criancaId).stream().anyMatch(m -> m.getData().equals(retorno))) return;
        ConsultaMarcada nova = ConsultaMarcada.nova(criancaId, origemId, acesso.usuarioId(), relogio.instant());
        nova.marcarPara(retorno, null, profissional, relogio.instant());
        consultas.save(nova);
    }

    @Transactional
    public void realizar(UUID criancaId, UUID id, UUID registroId) {
        ConsultaMarcada marcada = daCrianca(criancaId, id);
        if (registroId.equals(marcada.getRegistroId())) return;
        exigirAberta(marcada);
        if (registroId.equals(marcada.getOrigemId()))
            throw new RegraDeNegocioException("Esta consulta é o retorno marcado por este mesmo registro");
        reabrirDo(registroId);
        marcada.realizadaEm(registroId, relogio.instant());
    }

    @Transactional
    public void reabrirDo(UUID registroId) {
        consultas.findByRegistroId(registroId).forEach(m -> m.reabrir(relogio.instant()));
    }

    private List<ConsultaMarcada> abertasDa(UUID criancaId) {
        return consultas.findByCriancaIdAndRegistroIdIsNullOrderByDataAscHoraAsc(criancaId);
    }

    private void exigirHorarioLivre(UUID criancaId, UUID id, ConsultaInput dados) {
        if (dados.data().isAfter(LocalDate.now(relogio).plusYears(ANOS_A_FRENTE)))
            throw new RegraDeNegocioException("Marque a consulta para até " + ANOS_A_FRENTE + " anos à frente");
        if (horarioOcupado(criancaId, id, dados.data(), dados.hora()))
            throw new RegraDeNegocioException("Já existe uma consulta marcada para esse dia e horário");
    }

    private boolean horarioOcupado(UUID criancaId, UUID id, LocalDate data, LocalTime hora) {
        return abertasDa(criancaId).stream().filter(m -> !m.getId().equals(id))
                .anyMatch(m -> m.getData().equals(data) && Objects.equals(m.getHora(), hora));
    }

    private ConsultaMarcada abertaDaCrianca(UUID criancaId, UUID id) {
        return exigirAberta(daCrianca(criancaId, id));
    }

    private static ConsultaMarcada exigirAberta(ConsultaMarcada marcada) {
        if (!marcada.aberta()) throw new RegraDeNegocioException("Esta consulta já foi registrada");
        return marcada;
    }

    private ConsultaMarcada daCrianca(UUID criancaId, UUID id) {
        return consultas.findById(id).filter(m -> m.getCriancaId().equals(criancaId))
                .orElseThrow(() -> new NaoEncontradoException("Consulta marcada não encontrada"));
    }

    private ConsultaResponse resposta(ConsultaMarcada m) {
        return new ConsultaResponse(m.getId(), m.getData(), m.getHora(), m.getProfissional(), m.ehRetorno(),
                Idade.dias(LocalDate.now(relogio), m.getData()));
    }
}
