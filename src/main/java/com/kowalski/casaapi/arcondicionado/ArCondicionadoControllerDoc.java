package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Agora;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.ComSol;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Comando;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Desligamento;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Dia;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Envio;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Horas;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.LimiteLigado;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.PotenciaNominal;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.ResumoDia;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "Ar-condicionado", description = "Leituras dos ares enviadas pelo Home Assistant a cada minuto. Só ADMIN.")
interface ArCondicionadoControllerDoc {

    @Operation(summary = "Gravar leituras dos ares",
            description = "Enviado pelo Home Assistant (X-API-KEY) a cada minuto, uma leitura por aparelho. "
                    + "Outra leitura no mesmo minuto substitui a anterior.")
    @ApiResponse(responseCode = "204", description = "Gravadas")
    @ApiResponse(responseCode = "400", description = "Aparelho ou modo inválido")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento indisponível")
    void registrar(@Valid Envio envio);

    @Operation(summary = "Cadastrar a potência da etiqueta de um ar",
            description = "Vale como 100% do esforço enquanto o ar não tem 10 h ligado com potência medida nos últimos 30 dias. "
                    + "watts null apaga.")
    @ApiResponse(responseCode = "204", description = "Gravada")
    @ApiResponse(responseCode = "400", description = "Aparelho inválido ou potência fora de 100 a 20.000 W")
    void definirPotenciaNominal(@Valid PotenciaNominal etiqueta);

    @Operation(summary = "Mandar um comando a um ar",
            description = "Ligar, desligar, ajustar a temperatura ou trocar o modo, pela API do Home Assistant. "
                    + "A tela vê o resultado na próxima leitura (até 1 minuto).")
    @ApiResponse(responseCode = "204", description = "Enviado ao Home Assistant")
    @ApiResponse(responseCode = "400", description = "Comando inválido ou recusado pelo ar")
    @ApiResponse(responseCode = "503", description = "Home Assistant fora do ar, sem HA_URL/HA_TOKEN ou token recusado")
    void comando(@Valid Comando comando);

    @Operation(summary = "Programar ou cancelar o desligamento de um ar",
            description = "Desliga daqui a 1, 2, 4 ou 8 horas, contadas de agora; horas null cancela. Só com o ar ligado. "
                    + "Se o ar não obedecer em 10 minutos, vira o alerta NAO_DESLIGOU.")
    @ApiResponse(responseCode = "204", description = "Programado ou cancelado")
    @ApiResponse(responseCode = "400", description = "Aparelho inválido, horas fora das opções ou ar desligado")
    @ApiResponse(responseCode = "503", description = "Sem leituras, monitoramento desligado ou banco indisponível")
    void desligarEm(@Valid Desligamento desligamento);

    @Operation(summary = "Avisar quando um ar ficar ligado demais",
            description = "Alerta LIGADO_DEMAIS ao passar de 4, 6, 8, 10, 12, 16 ou 20 horas ligado; horas null não avisa.")
    @ApiResponse(responseCode = "204", description = "Gravado")
    @ApiResponse(responseCode = "400", description = "Aparelho inválido ou horas fora das opções")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento indisponível")
    void limiteLigado(@Valid LimiteLigado limite);

    @Operation(summary = "Ares agora", description = "Última leitura de cada aparelho, esforço do compressor e alertas.")
    @ApiResponse(responseCode = "200", description = "Situação atual")
    @ApiResponse(responseCode = "503", description = "Sem leituras ou banco indisponível")
    Agora agora();

    @Operation(summary = "Ares num dia", description = "Por aparelho: resumo, períodos no máximo e um ponto por minuto.")
    Dia dia(LocalDate data);

    @Operation(summary = "Ares por dia", description = "Minutos ligado e no máximo por dia e aparelho (padrão: últimos 30 dias).")
    List<ResumoDia> dias(LocalDate de, LocalDate ate);

    @Operation(summary = "Ares por hora do dia", description = "% do tempo ligado em cada hora, por aparelho (padrão: últimos 30 dias).")
    List<Horas> horas(LocalDate de, LocalDate ate);

    @Operation(summary = "Consumo dos ares com sol",
            description = "Por aparelho, o consumo e a parte que cabe na geração solar da mesma hora (padrão: últimos 30 dias). "
                    + "Só entram as horas com geração registrada no Home Assistant; a hora atual, ainda aberta, fica de fora.")
    @ApiResponse(responseCode = "200", description = "Consumo por aparelho; vazio sem consumo medido ou geração registrada")
    @ApiResponse(responseCode = "400", description = "Intervalo invertido ou com mais de 366 dias")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento ou histórico do Home Assistant indisponível")
    List<ComSol> sol(LocalDate de, LocalDate ate);
}
