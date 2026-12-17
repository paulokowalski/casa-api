package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Agora;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Comando;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Dia;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Envio;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Horas;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.PotenciaNominal;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.ResumoDia;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = ArCondicionadoController.CAMINHO, produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Ar-condicionado", description = "Leituras dos ares enviadas pelo Home Assistant a cada minuto. Só ADMIN.")
public class ArCondicionadoController {

    public static final String CAMINHO = "/v1/ar-condicionado";
    private static final int DIAS_PADRAO = 30;

    private final ArCondicionadoService arCondicionadoService;
    private final ControleDoAr controleDoAr;
    private final Clock relogio;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Gravar leituras dos ares",
            description = "Enviado pelo Home Assistant (X-API-KEY) a cada minuto, uma leitura por aparelho. "
                    + "Outra leitura no mesmo minuto substitui a anterior.")
    @ApiResponse(responseCode = "204", description = "Gravadas")
    @ApiResponse(responseCode = "400", description = "Aparelho ou modo inválido")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento indisponível")
    public void registrar(@Valid @RequestBody Envio envio) {
        arCondicionadoService.registrar(envio);
    }

    @PutMapping(path = "/potencia-nominal", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cadastrar a potência da etiqueta de um ar",
            description = "Vale como 100% do esforço enquanto o ar não tem 10 h ligado com potência medida nos últimos 30 dias. "
                    + "watts null apaga.")
    @ApiResponse(responseCode = "204", description = "Gravada")
    @ApiResponse(responseCode = "400", description = "Aparelho inválido ou potência fora de 100 a 20.000 W")
    public void definirPotenciaNominal(@Valid @RequestBody PotenciaNominal etiqueta) {
        arCondicionadoService.definirPotenciaNominal(etiqueta.aparelho(), etiqueta.watts());
    }

    @PostMapping(path = "/comando", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mandar um comando a um ar",
            description = "Ligar, desligar, ajustar a temperatura ou trocar o modo, pela API do Home Assistant. "
                    + "A tela vê o resultado na próxima leitura (até 1 minuto).")
    @ApiResponse(responseCode = "204", description = "Enviado ao Home Assistant")
    @ApiResponse(responseCode = "400", description = "Comando inválido ou recusado pelo ar")
    @ApiResponse(responseCode = "503", description = "Home Assistant fora do ar, sem HA_URL/HA_TOKEN ou token recusado")
    public void comando(@Valid @RequestBody Comando comando) {
        controleDoAr.enviar(comando);
    }

    @GetMapping
    @Operation(summary = "Ares agora", description = "Última leitura de cada aparelho, esforço do compressor e alertas.")
    @ApiResponse(responseCode = "200", description = "Situação atual")
    @ApiResponse(responseCode = "503", description = "Sem leituras ou banco indisponível")
    public Agora agora() {
        return arCondicionadoService.agora();
    }

    @GetMapping("/dia")
    @Operation(summary = "Ares num dia", description = "Por aparelho: resumo, períodos no máximo e um ponto por minuto.")
    public Dia dia(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return arCondicionadoService.dia(data != null ? data : LocalDate.now(relogio));
    }

    @GetMapping("/dias")
    @Operation(summary = "Ares por dia", description = "Minutos ligado e no máximo por dia e aparelho (padrão: últimos 30 dias).")
    public List<ResumoDia> dias(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        LocalDate fim = ate != null ? ate : LocalDate.now(relogio);
        return arCondicionadoService.dias(de != null ? de : fim.minusDays(DIAS_PADRAO - 1L), fim);
    }

    @GetMapping("/horas")
    @Operation(summary = "Ares por hora do dia", description = "% do tempo ligado em cada hora, por aparelho (padrão: últimos 30 dias).")
    public List<Horas> horas(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        LocalDate fim = ate != null ? ate : LocalDate.now(relogio);
        return arCondicionadoService.horas(de != null ? de : fim.minusDays(DIAS_PADRAO - 1L), fim);
    }
}
