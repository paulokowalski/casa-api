package com.kowalski.casaapi.crescimento.consulta;

import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.PerguntaInput;
import com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.PerguntaResponse;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PerguntaService {

    private final PerguntaDaConsultaRepository perguntas;
    private final CriancaService criancas;
    private final AcessoFamilia acesso;
    private final Clock relogio;

    @Transactional(readOnly = true)
    public List<PerguntaResponse> listar(UUID criancaId) {
        criancas.carregar(criancaId, false);
        return perguntas.findByCriancaIdOrderByCriadoEm(criancaId).stream().map(PerguntaResponse::de).toList();
    }

    @Transactional
    public PerguntaResponse criar(UUID criancaId, PerguntaInput dados) {
        criancas.carregar(criancaId, true);
        PerguntaDaConsulta nova = PerguntaDaConsulta.nova(criancaId, acesso.usuarioId(), relogio.instant());
        nova.escrever(dados.texto(), dados.feita());
        return PerguntaResponse.de(perguntas.save(nova));
    }

    @Transactional
    public PerguntaResponse alterar(UUID criancaId, UUID id, PerguntaInput dados) {
        criancas.carregar(criancaId, true);
        PerguntaDaConsulta pergunta = daCrianca(criancaId, id);
        pergunta.escrever(dados.texto(), dados.feita());
        return PerguntaResponse.de(pergunta);
    }

    @Transactional
    public void excluir(UUID criancaId, UUID id) {
        criancas.carregar(criancaId, true);
        perguntas.delete(daCrianca(criancaId, id));
    }

    private PerguntaDaConsulta daCrianca(UUID criancaId, UUID id) {
        return perguntas.findById(id).filter(p -> p.getCriancaId().equals(criancaId))
                .orElseThrow(() -> new NaoEncontradoException("Pergunta não encontrada"));
    }
}
