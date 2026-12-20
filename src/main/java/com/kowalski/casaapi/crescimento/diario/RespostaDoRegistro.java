package com.kowalski.casaapi.crescimento.diario;

import com.kowalski.casaapi.crescimento.album.CatalogoAlbum;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.Idade;
import com.kowalski.casaapi.crescimento.diario.RegistroDtos.AlbumRef;
import com.kowalski.casaapi.crescimento.diario.RegistroDtos.RegistroResponse;
import com.kowalski.casaapi.crescimento.foto.FotoDtos.FotoResponse;
import com.kowalski.casaapi.crescimento.foto.FotoService;
import com.kowalski.casaapi.crescimento.identidade.DiretorioUsuarios;
import com.kowalski.casaapi.crescimento.medida.Medicao;
import com.kowalski.casaapi.crescimento.medida.MedicaoRepository;
import com.kowalski.casaapi.crescimento.medida.MedicaoService;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

final class RespostaDoRegistro {

    private final MedicaoService medicoes;
    private final MedicaoRepository medicaoRepository;
    private final FotoService fotos;
    private final DiretorioUsuarios usuarios;

    RespostaDoRegistro(MedicaoService medicoes, MedicaoRepository medicaoRepository, FotoService fotos,
                       DiretorioUsuarios usuarios) {
        this.medicoes = medicoes;
        this.medicaoRepository = medicaoRepository;
        this.fotos = fotos;
        this.usuarios = usuarios;
    }

    RegistroResponse resposta(Crianca c, Registro r) {
        Medicao m = r.getMedicaoId() == null ? null : medicaoRepository.findById(r.getMedicaoId()).orElse(null);
        return resposta(c, r, m, fotos.doRegistros(List.of(r.getId())).getOrDefault(r.getId(), List.of()), nomes(List.of(r)));
    }

    RegistroResponse resposta(Crianca c, Registro r, Medicao m, List<FotoResponse> fs, Map<Long, String> nomes) {
        AlbumRef album = r.getAlbumChave() == null ? null : CatalogoAlbum.lugar(r.getAlbumChave(), r.getAlbumTitulo())
                .map(l -> new AlbumRef(l.chave(), l.titulo(), CatalogoAlbum.rotulo(l))).orElse(null);
        return new RegistroResponse(r.getId(), r.getCriancaId(), r.getData(), Idade.dias(c.getNascimento(), r.getData()),
                Idade.texto(c.getNascimento(), r.getData()), RegrasDoRegistro.mesDeVida(c, r.getData()), r.getTipo(), r.getTexto(), r.getProfissional(),
                r.getProximaConsulta(), album, m == null ? null : medicoes.resposta(c, m), fs, r.getCriadoPor(),
                r.getCriadoPor() == null ? null : nomes.get(r.getCriadoPor()), r.getCriadoEm(), r.getAtualizadoEm());
    }

    Map<Long, String> nomes(List<Registro> regs) {
        Set<Long> ids = regs.stream().map(Registro::getCriadoPor).filter(Objects::nonNull).collect(Collectors.toSet());
        return ids.isEmpty() ? Map.of() : usuarios.nomes(ids);
    }
}
