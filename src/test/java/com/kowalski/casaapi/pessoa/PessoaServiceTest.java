package com.kowalski.casaapi.pessoa;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.support.Login;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PessoaServiceTest {

    private final PessoaRepository repository = mock(PessoaRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final PessoaService service = new PessoaService(repository, encoder, new UsuarioLogado());

    @BeforeEach
    void setUp() {
        Login.comoAdmin();
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(repository.findByEmailIgnoreCase(any())).thenReturn(Optional.empty());
        when(encoder.encode("segredo123")).thenReturn("HASH");
    }

    @AfterEach
    void tearDown() {
        Login.sair();
    }

    private Pessoa cadastrada(long id, String nome) {
        Pessoa pessoa = Login.pessoa(id, nome);
        when(repository.buscarParaAlterar(id)).thenReturn(Optional.of(pessoa));
        return pessoa;
    }

    @Test
    void telegramETarifaTravamAPessoaParaNaoDesfazerATrocaDeSenha() {
        Pessoa ana = cadastrada(Login.ANA_ID, "Ana");

        service.definirTelegram(Login.ANA_ID, "123456");
        service.definirTarifaEnergia(Login.ANA_ID, new BigDecimal("0.95"));

        assertThat(ana.getTelegramChatId()).isEqualTo("123456");
        assertThat(ana.getTarifaEnergia()).isEqualByComparingTo("0.95");
        assertThat(service.paraAlterar(Login.ANA_ID)).contains(ana);
        assertThatThrownBy(() -> service.definirTelegram(99L, "1")).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> service.definirTarifaEnergia(99L, BigDecimal.ONE)).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void listaEmOrdemAlfabeticaSemDiferenciarMaiusculas() {
        when(repository.findAll()).thenReturn(List.of(
                Login.pessoa(1, "bruno"), Login.pessoa(2, "Ana"), Login.pessoa(3, "CARLA")));

        assertThat(service.listar()).extracting(PessoaResponse::nome).containsExactly("Ana", "bruno", "CARLA");
    }

    @Test
    void rendaDoCadastroSoApareceParaAdminEParaAPropriaPessoa() {
        Pessoa ana = Login.pessoa(Login.ANA_ID, "Ana");
        ana.definirRenda(new BigDecimal("5000.00"));
        Pessoa bruno = Login.pessoa(2, "Bruno");
        bruno.definirRenda(new BigDecimal("7000.00"));
        when(repository.findAll()).thenReturn(List.of(ana, bruno));

        assertThat(service.listar()).extracting(PessoaResponse::renda)
                .containsExactly(new BigDecimal("5000.00"), new BigDecimal("7000.00"));

        Login.comoAna();
        assertThat(service.listar()).extracting(PessoaResponse::renda)
                .containsExactly(new BigDecimal("5000.00"), null);
    }

    @Test
    void senhaDeOutraPessoaSobeAVersaoDaSessaoEEditarSemSenhaNao() {
        Pessoa bruno = cadastrada(2, "Bruno");

        service.atualizar(2L, new PessoaInput("Bruno", "bruno@x.com", null, null, null, null, null));
        service.atualizar(2L, new PessoaInput("Bruno", "bruno@x.com", "", null, null, null, null));
        assertThat(bruno.getVersaoSessao()).isZero();

        service.atualizar(2L, new PessoaInput("Bruno", "bruno@x.com", "segredo123", null, null, null, null));
        assertThat(bruno.getVersaoSessao()).isEqualTo(1);
    }

    @Test
    void aPropriaSenhaNaoMudaPeloCadastro() {
        long eu = new UsuarioLogado().atual().getPessoaId();
        Pessoa admin = cadastrada(eu, "Admin");

        assertThatThrownBy(() -> service.atualizar(eu, new PessoaInput("Admin", "admin@x.com", "segredo123", null, null, null, null)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Para mudar a sua senha, use Trocar minha senha, no menu das suas iniciais.");
        assertThat(admin.getVersaoSessao()).isZero();
        service.atualizar(eu, new PessoaInput("Admin Novo", "admin@x.com", "", null, null, null, null));
        assertThat(admin.getNome()).isEqualTo("Admin Novo");
    }

    @Test
    void rendaNulaMantemAAtualEZeroRemove() {
        Pessoa ana = cadastrada(Login.ANA_ID, "Ana");
        ana.definirRenda(new BigDecimal("5000.00"));

        service.atualizar(Login.ANA_ID, new PessoaInput("Ana", "ana@x.com", null, null, null, null, null));
        assertThat(ana.getRenda()).isEqualByComparingTo("5000.00");

        service.atualizar(Login.ANA_ID, new PessoaInput("Ana", "ana@x.com", null, null, null, new BigDecimal("6000.00"), null));
        assertThat(ana.getRenda()).isEqualByComparingTo("6000.00");

        service.atualizar(Login.ANA_ID, new PessoaInput("Ana", "ana@x.com", null, null, null, BigDecimal.ZERO, null));
        assertThat(ana.getRenda()).isNull();
    }

    @Test
    void orcamentoDoCartaoNuloMantemOAtualEZeroRemove() {
        Pessoa ana = cadastrada(Login.ANA_ID, "Ana");

        service.atualizar(Login.ANA_ID, new PessoaInput("Ana", "ana@x.com", null, null, null, null, new BigDecimal("3000.00")));
        assertThat(ana.getOrcamentoCartao()).isEqualByComparingTo("3000.00");

        service.atualizar(Login.ANA_ID, new PessoaInput("Ana", "ana@x.com", null, null, null, null, null));
        assertThat(ana.getOrcamentoCartao()).isEqualByComparingTo("3000.00");

        service.atualizar(Login.ANA_ID, new PessoaInput("Ana", "ana@x.com", null, null, null, null, BigDecimal.ZERO));
        assertThat(ana.getOrcamentoCartao()).isNull();
    }

    @Test
    void usuarioComumVeSoIdENomeDasOutrasPessoasEOCadastroCompletoDeSi() {
        Pessoa ana = Login.pessoa(Login.ANA_ID, "Ana");
        Pessoa admin = Login.pessoa(Login.ADMIN_ID, "Admin");
        admin.definirPapel(Papel.ADMIN);
        when(repository.findAll()).thenReturn(List.of(ana, admin));

        Login.comoAna();
        List<PessoaResponse> pessoas = service.listar();

        assertThat(pessoas).containsExactly(
                new PessoaResponse(Login.ADMIN_ID, "Admin", null, null, null, null, null, null),
                PessoaResponse.de(ana));
        assertThat(pessoas.get(1).email()).isEqualTo("ana@exemplo.com");
    }

    @Test
    void adminVeOCadastroCompletoDeTodos() {
        Pessoa bruno = Login.pessoa(Login.BRUNO_ID, "Bruno");
        when(repository.findAll()).thenReturn(List.of(bruno));

        PessoaResponse p = service.listar().getFirst();

        assertThat(p.email()).isEqualTo("bruno@exemplo.com");
        assertThat(p.papel()).isNotNull();
        assertThat(p.ativo()).isNotNull();
    }

    @Test
    void orcamentoDoCartaoDeOutraPessoaNaoApareceParaUsuarioComum() {
        Pessoa bruno = Login.pessoa(2, "Bruno");
        bruno.definirOrcamentoCartao(new BigDecimal("2000.00"));
        when(repository.findAll()).thenReturn(List.of(bruno));

        Login.comoAna();
        assertThat(service.listar()).extracting(PessoaResponse::orcamentoCartao).containsExactly((BigDecimal) null);
    }

    @Test
    void criarComSenhaDaAcessoEPadraoUsuarioAtivo() {
        PessoaResponse p = service.criar(new PessoaInput(" Ana ", " ana@x.com ", "segredo123", null, null, null, null));

        assertThat(p.nome()).isEqualTo("Ana");
        assertThat(p.email()).isEqualTo("ana@x.com");
        assertThat(p.papel()).isEqualTo(Papel.USUARIO);
        assertThat(p.ativo()).isTrue();
        assertThat(p.temAcesso()).isTrue();
        verify(repository).save(argThat(salva -> "HASH".equals(salva.getSenhaHash())));
    }

    @Test
    void senhaEmBrancoMantemAAtual() {
        Pessoa ana = cadastrada(Login.ANA_ID, "ANA");
        com(ana, "senhaHash", "ANTIGA");

        service.atualizar(Login.ANA_ID, new PessoaInput("Ana", "ana@x.com", "", Papel.USUARIO, true, null, null));

        assertThat(ana.getSenhaHash()).isEqualTo("ANTIGA");
        verify(encoder, never()).encode(any());
    }

    @Test
    void nomeSemPessoaCadastradaERecusado() {
        when(repository.findByNomeIgnoreCase("ZECA")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscarPorNome(" ZECA "))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não existe pessoa cadastrada com o nome ZECA");
    }

    @Test
    void nomeDePessoaCadastradaPassaSemDiferenciarMaiusculas() {
        Pessoa ana = Login.pessoa(Login.ANA_ID, "ANA");
        when(repository.findByNomeIgnoreCase("ana")).thenReturn(Optional.of(ana));

        assertThat(service.buscarPorNome(" ana ")).isSameAs(ana);
    }

    @Test
    void nomeRepetidoNaoPode() {
        when(repository.findByNomeIgnoreCase("Ana")).thenReturn(Optional.of(Login.pessoa(9, "ANA")));

        assertThatThrownBy(() -> service.criar(new PessoaInput(" Ana ", "nova@x.com", null, null, null, null, null)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Já existe uma pessoa com este nome.");
        verify(repository, never()).save(any());
    }

    @Test
    void manterOProprioNomeNaEdicaoPode() {
        Pessoa ana = cadastrada(Login.ANA_ID, "ANA");
        when(repository.findByNomeIgnoreCase("ANA")).thenReturn(Optional.of(ana));

        service.atualizar(Login.ANA_ID, new PessoaInput("ANA", "ana@x.com", null, null, null, null, null));

        verify(repository).save(ana);
    }

    @Test
    void emailRepetidoNaoPode() {
        when(repository.findByEmailIgnoreCase("ana@x.com")).thenReturn(Optional.of(Login.pessoa(9, "OUTRA")));

        assertThatThrownBy(() -> service.criar(new PessoaInput("Ana", "ana@x.com", null, null, null, null, null)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Já existe uma pessoa com este e-mail.");
    }

    @Test
    void trocarParaOEmailDeOutraPessoaNaoAlteraNada() {
        Pessoa ana = cadastrada(Login.ANA_ID, "ANA");
        String emailDaAna = ana.getEmail();
        when(repository.findByEmailIgnoreCase("bruno@x.com")).thenReturn(Optional.of(Login.pessoa(Login.BRUNO_ID, "BRUNO")));

        assertThatThrownBy(() -> service.atualizar(Login.ANA_ID, new PessoaInput("Ana Nova", " bruno@x.com ", null, null, null, null, null)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Já existe uma pessoa com este e-mail.");

        assertThat(ana.getEmail()).isEqualTo(emailDaAna);
        assertThat(ana.getNome()).isEqualTo("ANA");
        verify(repository, never()).save(any());
    }

    @Test
    void manterOProprioEmailNaEdicaoPode() {
        Pessoa ana = cadastrada(Login.ANA_ID, "ANA");
        when(repository.findByEmailIgnoreCase("ana@x.com")).thenReturn(Optional.of(ana));

        service.atualizar(Login.ANA_ID, new PessoaInput("Ana", "ana@x.com", null, null, null, null, null));

        verify(repository).save(ana);
    }

    @Test
    void adminNaoTiraOProprioAcessoNemSeExclui() {
        cadastrada(Login.ADMIN_ID, "ADMIN");

        assertThatThrownBy(() -> service.atualizar(Login.ADMIN_ID, new PessoaInput("Admin", "a@x.com", null, Papel.USUARIO, null, null, null)))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.atualizar(Login.ADMIN_ID, new PessoaInput("Admin", "a@x.com", null, null, false, null, null)))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.excluir(Login.ADMIN_ID)).isInstanceOf(RegraDeNegocioException.class);
        verify(repository, never()).delete(any());
    }

    @Test
    void pessoaInexistenteDevolveNaoEncontrada() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.atualizar(99L, new PessoaInput("Ana", "a@x.com", null, null, null, null, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> service.excluir(99L)).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void garantirQueExisteDa404ComOId() {
        when(repository.existsById(1L)).thenReturn(true);

        service.garantirQueExiste(1L);
        assertThatThrownBy(() -> service.garantirQueExiste(99L))
                .isInstanceOf(RecursoNaoEncontradoException.class).hasMessage("Pessoa 99 não encontrada");
    }

    @Test
    void referenciaDevolveAPessoaOuDa404ComOId() {
        Pessoa ana = Login.pessoa(Login.ANA_ID, "ANA");
        when(repository.findById(Login.ANA_ID)).thenReturn(Optional.of(ana));
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThat(service.referencia(Login.ANA_ID)).isSameAs(ana);
        assertThatThrownBy(() -> service.referencia(99L))
                .isInstanceOf(RecursoNaoEncontradoException.class).hasMessage("Pessoa 99 não encontrada");
    }

    @Test
    void estaAtivaSoQuemExisteENaoFoiBloqueado() {
        Pessoa ativa = new Pessoa();
        Pessoa bloqueada = new Pessoa();
        bloqueada.desativar();
        when(repository.findById(1L)).thenReturn(Optional.of(ativa));
        when(repository.findById(2L)).thenReturn(Optional.of(bloqueada));
        when(repository.findById(3L)).thenReturn(Optional.empty());

        assertThat(service.estaAtiva(1L)).isTrue();
        assertThat(service.estaAtiva(2L)).isFalse();
        assertThat(service.estaAtiva(3L)).isFalse();
    }

    @Test
    void porEmailIgnoraEspacos() {
        Pessoa ana = Login.pessoa(Login.ANA_ID, "ANA");
        when(repository.findByEmailIgnoreCase("ana@x.com")).thenReturn(Optional.of(ana));

        assertThat(service.porEmail("  ana@x.com ")).containsSame(ana);
    }

    @Test
    void excluiOutraPessoa() {
        Pessoa ana = cadastrada(Login.ANA_ID, "ANA");

        service.excluir(Login.ANA_ID);

        verify(repository).delete(ana);
    }
}
