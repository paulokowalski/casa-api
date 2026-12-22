package com.kowalski.casaapi.categoria;

import com.kowalski.casaapi.categoria.CategoriaDtos.CategoriaResponse;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CategoriaServiceTest {

    private final CategoriaRepository repository = mock(CategoriaRepository.class);
    private final CategoriaService service = new CategoriaService(repository);

    @Test
    void buscaPeloId() {
        UUID id = UUID.randomUUID();
        Categorias mercado = Categorias.builder().id(id).nome("Mercado").build();
        when(repository.findById(id)).thenReturn(Optional.of(mercado));

        assertThat(service.buscar(id)).isSameAs(mercado);
    }

    @Test
    void categoriaInexistenteDevolveNaoEncontrada() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscar(id))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Categoria com uuid: " + id + " não encontrado!");
    }

    @Test
    void listaEmOrdemDeNomeComOGrupoDeCadaUma() {
        Categorias mercado = Categorias.builder().id(UUID.randomUUID()).nome("Mercado").grupoOrcamento(GrupoDeOrcamento.ESSENCIAL).build();
        Categorias viagem = Categorias.builder().id(UUID.randomUUID()).nome("Viagem").build();
        when(repository.findAllByOrderByNome()).thenReturn(List.of(mercado, viagem));

        assertThat(service.listar()).containsExactly(
                new CategoriaResponse(mercado.getId(), "Mercado", GrupoDeOrcamento.ESSENCIAL),
                new CategoriaResponse(viagem.getId(), "Viagem", null));
    }

    @Test
    void classificaACategoria() {
        UUID id = UUID.randomUUID();
        Categorias mercado = Categorias.builder().id(id).nome("Mercado").build();
        when(repository.findById(id)).thenReturn(Optional.of(mercado));

        assertThat(service.classificar(id, GrupoDeOrcamento.ESTILO_DE_VIDA))
                .isEqualTo(new CategoriaResponse(id, "Mercado", GrupoDeOrcamento.ESTILO_DE_VIDA));
        assertThat(mercado.getGrupoOrcamento()).isEqualTo(GrupoDeOrcamento.ESTILO_DE_VIDA);
    }

    @Test
    void semGrupoVoltaASemClassificacao() {
        UUID id = UUID.randomUUID();
        Categorias mercado = Categorias.builder().id(id).nome("Mercado").grupoOrcamento(GrupoDeOrcamento.ESSENCIAL).build();
        when(repository.findById(id)).thenReturn(Optional.of(mercado));

        assertThat(service.classificar(id, null).grupo()).isNull();
        assertThat(mercado.getGrupoOrcamento()).isNull();
    }

    @Test
    void naoClassificaCategoriaInexistente() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.classificar(id, GrupoDeOrcamento.ESSENCIAL))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
