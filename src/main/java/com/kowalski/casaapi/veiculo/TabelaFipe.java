package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.veiculo.VeiculoDtos.ConsultaFipe;
import com.kowalski.casaapi.veiculo.VeiculoDtos.OpcaoFipe;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;

@Component
@EnableConfigurationProperties(FipeProperties.class)
public class TabelaFipe {

    private static final Duration ESPERA_CONEXAO = Duration.ofSeconds(5);
    private static final Duration ESPERA_RESPOSTA = Duration.ofSeconds(15);
    private static final Pattern NUMERO = Pattern.compile("\\d{1,6}");
    private static final Pattern CODIGO_FIPE = Pattern.compile(VeiculoDtos.CODIGO_FIPE);
    private static final Pattern ANO_MODELO = Pattern.compile(VeiculoDtos.ANO_MODELO);
    private static final ParameterizedTypeReference<List<Item>> LISTA = new ParameterizedTypeReference<>() { };

    private final RestClient http;

    public TabelaFipe(FipeProperties props) {
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(ESPERA_CONEXAO);
        fabrica.setReadTimeout(ESPERA_RESPOSTA);
        var construtor = RestClient.builder().baseUrl(props.url()).requestFactory(fabrica);
        if (props.temToken()) construtor.defaultHeader("X-Subscription-Token", props.token());
        this.http = construtor.build();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Item(String code, String name) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Detalhe(String brand, String model, Integer modelYear, String fuel, String codeFipe, String referenceMonth,
                   String price) {
    }

    public List<OpcaoFipe> marcas() {
        return opcoes("/cars/brands");
    }

    public List<OpcaoFipe> modelos(String marca) {
        return opcoes("/cars/brands/{marca}/models", numero(marca, "Marca inválida"));
    }

    public List<OpcaoFipe> anos(String marca, String modelo) {
        return opcoes("/cars/brands/{marca}/models/{modelo}/years", numero(marca, "Marca inválida"), numero(modelo, "Modelo inválido"));
    }

    public List<OpcaoFipe> anosDoCodigo(String codigoFipe) {
        return opcoes("/cars/{codigo}/years", codigo(codigoFipe));
    }

    public ConsultaFipe consultar(String codigoFipe, String anoModelo) {
        return detalhe(anoModelo(anoModelo), "/cars/{codigo}/years/{ano}", codigo(codigoFipe), anoModelo);
    }

    public ConsultaFipe consultarModelo(String marca, String modelo, String anoModelo) {
        return detalhe(anoModelo(anoModelo), "/cars/brands/{marca}/models/{modelo}/years/{ano}",
                numero(marca, "Marca inválida"), numero(modelo, "Modelo inválido"), anoModelo);
    }

    private List<OpcaoFipe> opcoes(String caminho, Object... variaveis) {
        List<Item> itens = chamar(() -> http.get().uri(caminho, variaveis).retrieve().body(LISTA));
        if (itens == null) return List.of();
        return itens.stream().filter(i -> i.code() != null && i.name() != null)
                .map(i -> new OpcaoFipe(i.code(), i.name().strip())).toList();
    }

    private ConsultaFipe detalhe(String anoModelo, String caminho, Object... variaveis) {
        Detalhe d = chamar(() -> http.get().uri(caminho, variaveis).retrieve().body(Detalhe.class));
        if (d == null || d.codeFipe() == null || d.modelYear() == null) {
            throw new ServicoIndisponivelException("A tabela FIPE respondeu sem os dados do carro", null);
        }
        try {
            return new ConsultaFipe(d.codeFipe().strip(), anoModelo, texto(d.brand()), texto(d.model()), d.modelYear(),
                    texto(d.fuel()), ConversaoFipe.valor(d.price()), ConversaoFipe.mesReferencia(d.referenceMonth()));
        } catch (IllegalArgumentException e) {
            throw new ServicoIndisponivelException("A tabela FIPE respondeu num formato inesperado", e);
        }
    }

    private static <T> T chamar(Supplier<T> chamada) {
        try {
            return chamada.get();
        } catch (HttpClientErrorException.NotFound _) {
            throw new RecursoNaoEncontradoException("Não encontrado na tabela FIPE");
        } catch (HttpClientErrorException.TooManyRequests e) {
            throw new ServicoIndisponivelException("Limite de consultas da tabela FIPE atingido; tente de novo mais tarde", e);
        } catch (RestClientException e) {
            throw new ServicoIndisponivelException("Tabela FIPE indisponível no momento", e);
        }
    }

    private static String texto(String valor) {
        return valor == null || valor.isBlank() ? "-" : valor.strip();
    }

    private static String numero(String valor, String mensagem) {
        if (valor == null || !NUMERO.matcher(valor).matches()) throw new RegraDeNegocioException(mensagem);
        return valor;
    }

    private static String codigo(String codigoFipe) {
        if (codigoFipe == null || !CODIGO_FIPE.matcher(codigoFipe).matches()) {
            throw new RegraDeNegocioException("Código FIPE inválido (ex.: 005329-5)");
        }
        return codigoFipe;
    }

    private static String anoModelo(String anoModelo) {
        if (anoModelo == null || !ANO_MODELO.matcher(anoModelo).matches()) {
            throw new RegraDeNegocioException("Ano-modelo inválido (ex.: 2011-3)");
        }
        return anoModelo;
    }
}
