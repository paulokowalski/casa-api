package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.precos.PrecosDtos.PainelPrecos;
import com.kowalski.casaapi.precos.PrecosDtos.PalavraDoAnuncio;
import com.kowalski.casaapi.precos.PrecosDtos.PalavraProibidaInput;
import com.kowalski.casaapi.precos.PrecosDtos.PrecosApagados;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoInput;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Preços", description = "Produtos monitorados pelo robô de preços e o histórico. Só ADMIN.")
interface PrecosControllerDoc {

    @Operation(summary = "Produtos e histórico de preços",
            description = "Produtos (ativos e pausados) com o último e o menor preço, se o último ainda vale como preço "
                    + "de agora (`recente`), a média de 30 dias (só com `minimoDaMedia` buscas ou mais), quantas vezes "
                    + "seguidas o robô não achou nada (`falhasSeguidas`), a vigia depois da compra (`vigia`), os pontos do "
                    + "gráfico no período pedido (até 31 dias, um por busca; acima disso ou 0 = tudo, o menor de cada dia) "
                    + "e os alertas enviados.")
    @ApiResponse(responseCode = "200", description = "Produtos e histórico")
    @ApiResponse(responseCode = "503", description = "Postgres indisponível")
    PainelPrecos painel(@Parameter(description = "Dias de histórico no gráfico (0 = tudo)", example = "30") int dias);

    @Operation(summary = "Novo produto", description = "O robô percebe em até 1 minuto e já faz a primeira busca.")
    @ApiResponse(responseCode = "201", description = "Produto criado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou nome repetido")
    ProdutoResponse criar(@Valid ProdutoInput dados);

    @Operation(summary = "Editar ou pausar um produto", description = "Substitui o cadastro (use `ativo: false` para pausar, o que "
            + "encerra a vigia de um produto comprado). "
            + "Mudar o termo, as palavras ou o preço mínimo faz o robô buscar de novo em até 1 minuto, e um preço bom já "
            + "avisado pode ser avisado outra vez.")
    @ApiResponse(responseCode = "200", description = "Produto atualizado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou nome repetido")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    ProdutoResponse atualizar(long id, @Valid ProdutoInput dados);

    @Operation(summary = "Pausar ou retomar um produto", description = "Só mexe na pausa; o resto do cadastro fica como está. "
            + "Pausar encerra a vigia de um produto comprado.")
    @ApiResponse(responseCode = "200", description = "Produto pausado ou retomado")
    @ApiResponse(responseCode = "400", description = "Faltou dizer se o produto fica ativo")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    ProdutoResponse definirAtivo(long id, @Valid ProdutoAtivoInput dados);

    @Operation(summary = "Palavras de um anúncio errado que podem ser proibidas",
            description = "Para cada palavra do título que não faz parte da busca, os anúncios guardados que a têm e quantos "
                    + "preços sairiam do histórico. Nada é apagado aqui.")
    @ApiResponse(responseCode = "200", description = "Palavras, na ordem do título (vazio = todas fazem parte da busca)")
    @ApiResponse(responseCode = "404", description = "Produto ou anúncio não encontrado")
    @ApiResponse(responseCode = "503", description = "Postgres indisponível")
    List<PalavraDoAnuncio> palavrasDoAnuncio(long id,
            @Parameter(description = "Título do anúncio, como veio na oferta", example = "Console 1TB Vitrine") String titulo);

    @Operation(summary = "Não é este produto: proibir uma palavra",
            description = "Põe a palavra nas proibidas, apaga os preços e os alertas dos anúncios guardados que a têm (sem "
                    + "desfazer) e faz o robô buscar de novo em até 1 minuto. A comparação é a do robô: sem acento nem "
                    + "pontuação, e a palavra vale também como pedaço de outra.")
    @ApiResponse(responseCode = "200", description = "Palavra proibida e preços apagados")
    @ApiResponse(responseCode = "400", description = "Não é uma palavra só, faz parte da busca, não está em nenhum anúncio "
            + "guardado ou passa do limite de palavras proibidas")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    PrecosApagados proibirPalavra(long id, @Valid PalavraProibidaInput dados);

    @Operation(summary = "Excluir um produto", description = "O robô para de buscar e o histórico de preços e alertas "
            + "é apagado. As compras registradas continuam, sem vigia.")
    @ApiResponse(responseCode = "204", description = "Produto excluído")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    void remover(long id);

    @Operation(summary = "Produtos comprados", description = "Da compra mais nova para a mais antiga, com a média de 30 dias "
            + "no dia da compra. A compra continua aqui se o produto for excluído.")
    @ApiResponse(responseCode = "200", description = "Compras (vazio = nenhuma)")
    @ApiResponse(responseCode = "503", description = "Postgres indisponível")
    List<CompraDeProduto> compras();

    @Operation(summary = "Comprei: registrar a compra de um produto",
            description = "Pausa o produto. Com `vigiar`, ele continua ativo (ou volta a ficar) por 7 dias, contados da compra, "
                    + "e no fim do prazo a API pausa. Cada produto tem no máximo uma vigia: a da última compra registrada.")
    @ApiResponse(responseCode = "201", description = "Compra registrada")
    @ApiResponse(responseCode = "400", description = "Valor ou data inválidos, ou vigia de uma compra de mais de 7 dias")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    CompraDeProduto registrarCompra(@Valid NovaCompraDeProdutoInput dados);

    @Operation(summary = "Editar uma compra", description = "Mudar o dia refaz a média da época e o prazo da vigia; se o prazo "
            + "novo já passou, o produto é pausado na hora.")
    @ApiResponse(responseCode = "200", description = "Compra atualizada")
    @ApiResponse(responseCode = "400", description = "Valor ou data inválidos")
    @ApiResponse(responseCode = "404", description = "Compra não encontrada")
    CompraDeProduto atualizarCompra(long id, @Valid CompraDeProdutoInput dados);

    @Operation(summary = "Desfazer uma compra", description = "Apaga o registro e encerra a vigia. O produto fica como está: "
            + "pausado continua pausado.")
    @ApiResponse(responseCode = "204", description = "Compra desfeita")
    @ApiResponse(responseCode = "404", description = "Compra não encontrada")
    void desfazerCompra(long id);
}
