package com.kowalski.casaapi.pessoa;

import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PessoaService {

    private final PessoaRepository pessoaRepository;
    private final PasswordEncoder passwordEncoder;
    private final UsuarioLogado usuarioLogado;

    @Transactional(readOnly = true)
    public List<PessoaResponse> listar() {
        return pessoaRepository.findAll().stream()
                .sorted(Comparator.comparing(Pessoa::getNome, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .map(pessoa -> usuarioLogado.podeAcessar(pessoa.getId()) ? PessoaResponse.de(pessoa) : PessoaResponse.soIdENome(pessoa))
                .toList();
    }

    @Transactional
    public PessoaResponse criar(PessoaInput input) {
        Pessoa pessoa = new Pessoa();
        aplicar(pessoa, input);
        return PessoaResponse.de(pessoaRepository.save(pessoa));
    }

    @Transactional
    public PessoaResponse atualizar(Long id, PessoaInput input) {
        Pessoa pessoa = buscarParaAlterar(id);
        if (ehVoceMesmo(pessoa)) {
            Regra.exigir(input.papel() == null || input.papel() == Papel.ADMIN,
                    "Você não pode remover o seu próprio acesso de admin.");
            Regra.exigir(input.senha() == null || input.senha().isEmpty(),
                    "Para mudar a sua senha, use Trocar minha senha, no menu das suas iniciais.");
            Regra.exigir(input.ativo() == null || input.ativo(), "Você não pode desativar a si mesmo.");
        }
        aplicar(pessoa, input);
        return PessoaResponse.de(pessoaRepository.save(pessoa));
    }

    @Transactional
    public void excluir(Long id) {
        Pessoa pessoa = buscarParaAlterar(id);
        Regra.exigir(!ehVoceMesmo(pessoa), "Você não pode excluir a si mesmo.");
        pessoaRepository.delete(pessoa);
    }

    @Transactional(readOnly = true)
    public void garantirQueExiste(Long id) {
        if (!pessoaRepository.existsById(id)) {
            throw new RecursoNaoEncontradoException("Pessoa " + id + " não encontrada");
        }
    }

    @Transactional(readOnly = true)
    public Pessoa buscarPorNome(String nome) {
        Regra.exigirTexto(nome, "O nome da pessoa é obrigatório");
        return pessoaRepository.findByNomeIgnoreCase(nome.trim())
                .orElseThrow(() -> new RegraDeNegocioException("Não existe pessoa cadastrada com o nome " + nome.trim()));
    }

    @Transactional(readOnly = true)
    public Pessoa referencia(Long id) {
        return pessoaRepository.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Pessoa " + id + " não encontrada"));
    }

    @Transactional(readOnly = true)
    public Optional<BigDecimal> rendaDoCadastro(Long id) {
        return pessoaRepository.findById(id).map(Pessoa::getRenda);
    }

    @Transactional(readOnly = true)
    public Optional<BigDecimal> orcamentoCartaoDoCadastro(Long id) {
        return pessoaRepository.findById(id).map(Pessoa::getOrcamentoCartao);
    }

    @Transactional(readOnly = true)
    public Optional<Pessoa> porEmail(String email) {
        return pessoaRepository.findByEmailIgnoreCase(email.trim());
    }

    @Transactional
    public Pessoa definirTelegram(Long id, String telegramChatId) {
        Pessoa p = buscarParaAlterar(id);
        p.definirTelegram(telegramChatId);
        return p;
    }

    @Transactional
    public Pessoa definirTarifaEnergia(Long id, BigDecimal reaisPorKwh) {
        Pessoa p = buscarParaAlterar(id);
        p.definirTarifaEnergia(reaisPorKwh);
        return p;
    }

    @Transactional(readOnly = true)
    public List<Pessoa> comTelegram() {
        return pessoaRepository.findByAtivoTrueAndTelegramChatIdNotNull();
    }

    @Transactional(readOnly = true)
    public Optional<Pessoa> porId(Long id) {
        return pessoaRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public boolean estaAtiva(Long id) {
        return pessoaRepository.findById(id).map(Pessoa::isAtivo).orElse(false);
    }

    @Transactional
    public Optional<Pessoa> paraAlterar(Long id) {
        return pessoaRepository.buscarParaAlterar(id);
    }

    @Transactional(readOnly = true)
    public List<Pessoa> porIds(Collection<Long> ids) {
        return pessoaRepository.findAllById(ids);
    }

    private Pessoa buscarParaAlterar(Long id) {
        return pessoaRepository.buscarParaAlterar(id).orElseThrow(() -> new RecursoNaoEncontradoException("Pessoa não encontrada"));
    }

    private boolean ehVoceMesmo(Pessoa pessoa) {
        return pessoa.getId().equals(usuarioLogado.atual().getPessoaId());
    }

    private void aplicar(Pessoa pessoa, PessoaInput in) {
        pessoaRepository.findByEmailIgnoreCase(in.email().trim())
                .filter(outra -> !outra.getId().equals(pessoa.getId()))
                .ifPresent(_ -> {
                    throw new RegraDeNegocioException("Já existe uma pessoa com este e-mail.");
                });
        pessoaRepository.findByNomeIgnoreCase(in.nome().trim())
                .filter(outra -> !outra.getId().equals(pessoa.getId()))
                .ifPresent(_ -> {
                    throw new RegraDeNegocioException("Já existe uma pessoa com este nome.");
                });
        pessoa.alterarDados(in.nome(), in.email());
        if (in.papel() != null) pessoa.definirPapel(in.papel());
        if (Boolean.TRUE.equals(in.ativo())) pessoa.ativar();
        if (Boolean.FALSE.equals(in.ativo())) pessoa.desativar();
        if (in.renda() != null) pessoa.definirRenda(in.renda());
        if (in.orcamentoCartao() != null) pessoa.definirOrcamentoCartao(in.orcamentoCartao());
        if (in.senha() != null && !in.senha().isEmpty()) pessoa.definirSenha(in.senha(), passwordEncoder);
    }
}
