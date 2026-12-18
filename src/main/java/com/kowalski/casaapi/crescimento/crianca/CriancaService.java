package com.kowalski.casaapi.crescimento.crianca;

import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.crianca.CriancaDtos.*;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import com.kowalski.casaapi.crescimento.exame.ExameService;
import com.kowalski.casaapi.crescimento.foto.FotoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CriancaService {

    private final CriancaRepository criancas;
    private final AcessoFamilia acesso;
    private final FotoService fotos;
    private final ExameService exames;
    private final Clock relogio;

    @Transactional(readOnly = true)
    public Crianca carregar(UUID id, boolean escrita) {
        Crianca c = criancas.findById(id).orElseThrow(() -> new NaoEncontradoException("Criança não encontrada"));
        if (escrita) acesso.exigirEscrita(c.getFamiliaId());
        else acesso.exigirLeitura(c.getFamiliaId());
        return c;
    }

    @Transactional(readOnly = true)
    public List<Crianca> dasFamiliasSemVerificarAcesso(Collection<UUID> familiaIds) {
        return familiaIds.isEmpty() ? List.of() : criancas.findByFamiliaIdInOrderByNascimento(familiaIds);
    }

    @Transactional(readOnly = true)
    public List<CriancaResponse> listar(UUID familiaId) {
        acesso.exigirLeitura(familiaId);
        boolean escrita = acesso.podeEscrever(familiaId);
        return criancas.findByFamiliaIdOrderByNascimento(familiaId).stream().map(c -> resposta(c, escrita)).toList();
    }

    @Transactional(readOnly = true)
    public CriancaResponse buscar(UUID id) {
        Crianca c = carregar(id, false);
        return resposta(c, acesso.podeEscrever(c.getFamiliaId()));
    }

    @Transactional
    public CriancaResponse criar(UUID familiaId, CriancaInput dados) {
        acesso.exigirEscrita(familiaId);
        Crianca c = new Crianca();
        c.setFamiliaId(familiaId);
        c.setCriadoEm(relogio.instant());
        c.setAtualizadoEm(c.getCriadoEm());
        aplicar(c, dados);
        if (dados.fotoId() != null) throw new RegraDeNegocioException("Envie a foto de perfil depois de cadastrar a criança");
        return resposta(criancas.save(c), true);
    }

    @Transactional
    public CriancaResponse atualizar(UUID id, CriancaInput dados) {
        Crianca c = carregar(id, true);
        aplicar(c, dados);
        if (dados.fotoId() != null) fotos.exigirDaCrianca(dados.fotoId(), c.getId());
        c.setFotoId(dados.fotoId());
        c.setAtualizadoEm(relogio.instant());
        return resposta(criancas.save(c), true);
    }

    @Transactional
    public void excluir(UUID id) {
        Crianca c = carregar(id, true);
        c.setFotoId(null);
        criancas.saveAndFlush(c);
        fotos.excluirTodasDaCrianca(c.getId());
        exames.excluirTodosDaCrianca(c.getId());
        criancas.delete(c);
    }

    private void aplicar(Crianca c, CriancaInput d) {
        c.setNome(d.nome());
        c.setNascimento(d.nascimento());
        c.setSexo(d.sexo());
        c.setIdadeGestacionalSemanas(d.idadeGestacionalSemanas());
        c.setPesoNascerKg(d.pesoNascerKg());
        c.setComprimentoNascerCm(d.comprimentoNascerCm());
        c.setPerimetroNascerCm(d.perimetroNascerCm());
    }

    private CriancaResponse resposta(Crianca c, boolean podeEditar) {
        LocalDate hoje = LocalDate.now(relogio);
        return new CriancaResponse(c.getId(), c.getFamiliaId(), c.getNome(), c.getNascimento(), c.getSexo(),
                c.getIdadeGestacionalSemanas(), c.getPesoNascerKg(), c.getComprimentoNascerCm(), c.getPerimetroNascerCm(),
                Idade.prematuro(c), Idade.dias(c.getNascimento(), hoje), Idade.diasCorrigidos(c, hoje),
                Idade.texto(c.getNascimento(), hoje), c.getFotoId() == null ? null : fotos.resposta(c.getFotoId()), podeEditar);
    }
}
