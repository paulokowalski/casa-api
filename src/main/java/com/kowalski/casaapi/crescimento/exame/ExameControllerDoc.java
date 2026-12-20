package com.kowalski.casaapi.crescimento.exame;

import com.kowalski.casaapi.crescimento.exame.ExameDtos.ExameInput;
import com.kowalski.casaapi.crescimento.exame.ExameDtos.ExameResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Tag(name = "Crescimento: exames", description = "Exames da criança (PDF ou imagem), vistos só pela família e com login")
interface ExameControllerDoc {

    @Operation(summary = "Enviar exame", description = "PDF, JPG ou PNG até 25 MB no campo 'arquivo', com 'titulo', 'data' "
            + "(AAAA-MM-DD) e 'observacao' opcional. Imagens perdem os metadados (inclusive GPS). O mesmo arquivo enviado de "
            + "novo não é duplicado (jaExistia=true). Só responsáveis.")
    ExameResponse enviar(UUID criancaId, MultipartFile arquivo, @Valid ExameInput exame) throws IOException;

    @Operation(summary = "Exames da criança", description = "Do mais recente para o mais antigo (pela data do exame).")
    List<ExameResponse> listar(UUID criancaId);

    @Operation(summary = "Editar nome, data e observação do exame", description = "Só responsáveis.")
    ExameResponse atualizar(UUID criancaId, UUID id, @Valid ExameInput dados);

    @Operation(summary = "Excluir exame", description = "Apaga também o arquivo. Só responsáveis.")
    void excluir(UUID criancaId, UUID id);

    @Operation(summary = "Arquivo do exame", description = "Exige login e ser da família. Não fica em cache.")
    ResponseEntity<Resource> arquivo(UUID criancaId, UUID id);
}
