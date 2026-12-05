package com.kowalski.casaapi.pihole;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class PiholeDtos {

    static final int MAXIMO_COMENTARIO = 200;
    static final int UM_DIA_EM_SEGUNDOS = 86_400;

    private PiholeDtos() {
    }

    public enum EstadoBloqueio { LIGADO, DESLIGADO, FALHOU, DESCONHECIDO }

    public enum TipoDominio {
        PERMITIDO("allow"), BLOQUEADO("deny");

        final String noPihole;

        TipoDominio(String noPihole) {
            this.noPihole = noPihole;
        }

        static TipoDominio doPihole(String valor) {
            return "allow".equals(valor) ? PERMITIDO : BLOQUEADO;
        }
    }

    public enum FormaDominio {
        EXATO("exact"), REGEX("regex");

        final String noPihole;

        FormaDominio(String noPihole) {
            this.noPihole = noPihole;
        }

        static FormaDominio doPihole(String valor) {
            return "regex".equals(valor) ? REGEX : EXATO;
        }
    }

    public enum TipoLista {
        BLOQUEIO("block"), PERMISSAO("allow");

        final String noPihole;

        TipoLista(String noPihole) {
            this.noPihole = noPihole;
        }

        static TipoLista doPihole(String valor) {
            return "allow".equals(valor) ? PERMISSAO : BLOQUEIO;
        }
    }

    public enum SituacaoLista {
        NUNCA_BAIXADA, ATUALIZADA, SEM_MUDANCA, FALHOU_USANDO_COPIA, FALHOU;

        static SituacaoLista doPihole(long codigo) {
            return switch ((int) codigo) {
                case 1 -> ATUALIZADA;
                case 2 -> SEM_MUDANCA;
                case 3 -> FALHOU_USANDO_COPIA;
                case 4 -> FALHOU;
                default -> NUNCA_BAIXADA;
            };
        }
    }

    @Schema(description = "Bloqueio de anúncios agora")
    public record Bloqueio(EstadoBloqueio estado,
                           @Schema(description = "Segundos até o bloqueio voltar sozinho (pausa com tempo)") Long segundosRestantes) {
    }

    @Schema(description = "Consultas das últimas 24 h")
    public record Consultas(long total, long bloqueadas, double pctBloqueadas, long dominiosUnicos, long encaminhadas,
                            long doCache, @Schema(description = "Consultas por segundo") double porSegundo) {
    }

    public record Clientes(long ativos, long total) {
    }

    public record ListaDeBloqueio(@Schema(description = "Domínios bloqueados pelas listas") long dominios,
                                  LocalDateTime atualizadaEm) {
    }

    @Schema(description = "Servidor DNS para onde o Pi-hole encaminha (ou cache e bloqueio)")
    public record ServidorDns(String nome, String ip, Integer porta, long consultas, Double tempoMs) {
    }

    @Schema(description = "Bloco de 10 minutos do gráfico das últimas 24 h")
    public record PontoHistorico(LocalDateTime hora, long total, long bloqueadas, long doCache, long encaminhadas) {
    }

    @Schema(description = "Visão geral do Pi-hole")
    public record Resumo(Bloqueio bloqueio, Consultas consultas, Clientes clientes, ListaDeBloqueio listaDeBloqueio,
                         List<ServidorDns> servidoresDns,
                         @Schema(description = "Consultas por tipo (A, AAAA, HTTPS...), só os que aparecem") Map<String, Long> tipos,
                         @Schema(description = "Consultas por situação (GRAVITY, CACHE, FORWARDED...), só as que aparecem") Map<String, Long> situacoes,
                         List<PontoHistorico> historico) {
    }

    @Schema(description = "Domínio ou aparelho com a quantidade de consultas")
    public record ItemRanking(String nome, @Schema(description = "IP do aparelho; vazio para domínio") String ip,
                              long consultas) {
    }

    @Schema(description = "Mais consultados, mais bloqueados e aparelhos que mais consultam (24 h)")
    public record Ranking(List<ItemRanking> dominios, List<ItemRanking> bloqueados, List<ItemRanking> clientes) {
    }

    @Schema(description = "Uma consulta do registro do Pi-hole")
    public record Consulta(long id, LocalDateTime hora, String tipo, String dominio, String cname, String situacao,
                           boolean bloqueada, String clienteIp, String clienteNome, String resposta, Double respostaMs,
                           String servidorDns) {
    }

    @Schema(description = "Uma página do registro de consultas, da mais nova para a mais antiga")
    public record PaginaConsultas(List<Consulta> consultas,
                                  @Schema(description = "Repita nas próximas páginas para a lista não andar") Long cursor,
                                  long total, long filtradas) {
    }

    public record FiltroConsultas(String dominio, String cliente, String tipo, String situacao, int inicio,
                                  Long cursor, int quantidade) {
    }

    public record EnderecoAparelho(String ip, String nome, LocalDateTime vistoEm) {
    }

    @Schema(description = "Aparelho da rede visto pelo Pi-hole")
    public record Aparelho(long id, String mac, String fabricante, String interfaceDeRede, LocalDateTime vistoPrimeiro,
                           LocalDateTime ultimaConsulta, long consultas, List<EnderecoAparelho> enderecos) {
    }

    public record Versao(String componente, String instalada, String disponivel, boolean temAtualizacao) {
    }

    public record Uso(long ligadoSegundos, Double memoriaPct, Double cpuPct, List<Double> carga, Double ftlMemoriaPct,
                      Double ftlCpuPct, Double temperatura) {
    }

    public record Mensagem(long id, LocalDateTime em, String tipo, String texto) {
    }

    public record BancoDeConsultas(long tamanhoBytes, long consultas, LocalDateTime desde) {
    }

    @Schema(description = "Versões, uso da máquina, mensagens e banco de consultas do Pi-hole")
    public record Sistema(List<Versao> versoes, Uso uso, List<Mensagem> mensagens, BancoDeConsultas banco,
                          @Schema(description = "0 mostra tudo; 1 esconde domínios; 2 esconde clientes; 3 anônimo") Integer nivelDePrivacidade) {
    }

    @Schema(description = "Domínio da lista de permitidos ou de bloqueados")
    public record Dominio(long id, String dominio, TipoDominio tipo, FormaDominio forma, String comentario, boolean ativo,
                          List<Integer> grupos, LocalDateTime adicionadoEm, LocalDateTime alteradoEm) {
    }

    public record NovoDominio(
            @NotBlank(message = "Informe o domínio") @Size(max = 255, message = "Domínio com no máximo 255 caracteres") String dominio,
            @NotNull(message = "Informe se o domínio é permitido ou bloqueado") TipoDominio tipo,
            @NotNull(message = "Informe se é um domínio exato ou uma regex") FormaDominio forma,
            @Size(max = MAXIMO_COMENTARIO, message = "Comentário com no máximo 200 caracteres") String comentario) {
    }

    public record AlteracaoDominio(
            @NotNull(message = "Informe se o domínio fica ativo") Boolean ativo,
            @Size(max = MAXIMO_COMENTARIO, message = "Comentário com no máximo 200 caracteres") String comentario) {
    }

    @Schema(description = "Lista de bloqueio (adlist) ou de permissão baixada da internet")
    public record Lista(long id, String endereco, TipoLista tipo, String comentario, boolean ativa,
                        List<Integer> grupos, long dominios, long dominiosInvalidos, SituacaoLista situacao,
                        LocalDateTime adicionadaEm, LocalDateTime baixadaEm) {
    }

    public record NovaLista(
            @NotBlank(message = "Informe o endereço da lista")
            @Size(max = 2000, message = "Endereço com no máximo 2000 caracteres")
            @Pattern(regexp = "https?://\\S+", message = "O endereço precisa começar com http:// ou https://") String endereco,
            @NotNull(message = "Informe se a lista bloqueia ou permite") TipoLista tipo,
            @Size(max = MAXIMO_COMENTARIO, message = "Comentário com no máximo 200 caracteres") String comentario) {
    }

    public record AlteracaoLista(
            @NotNull(message = "Informe se a lista fica ativa") Boolean ativa,
            @Size(max = MAXIMO_COMENTARIO, message = "Comentário com no máximo 200 caracteres") String comentario) {
    }

    public record PedidoBloqueio(
            @NotNull(message = "Informe se o bloqueio fica ligado") Boolean ligado,
            @Positive(message = "O tempo precisa ser maior que zero")
            @Max(value = UM_DIA_EM_SEGUNDOS, message = "Pause por no máximo um dia")
            @Schema(description = "Ao desligar: volta a bloquear sozinho depois desses segundos; vazio = até ligar de novo")
            Integer segundos) {
    }

    @Schema(description = "Resultado de uma ação no Pi-hole")
    public record ResultadoAcao(String mensagem, @Schema(description = "Últimas linhas da saída, quando houver") List<String> saida) {
    }
}
