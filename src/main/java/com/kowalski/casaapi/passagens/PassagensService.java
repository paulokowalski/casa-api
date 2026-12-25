package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.passagens.PassagensRepository.Robo;
import com.kowalski.casaapi.passagens.PassagensRepository.SomaDoTrecho;
import com.kowalski.casaapi.passagens.PassagensResponse.Serie;
import com.kowalski.casaapi.passagens.Trecho.Par;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PassagensService {
    static final int DIAS_POR_BUSCA = 31;
    static final Duration PERIODO_DA_MEDIA = Duration.ofDays(30);
    static final Duration FOLGA = Duration.ofMinutes(30);

    private final PassagensRepository repository;
    private final Clock relogio;

    public PassagensResponse listar(int dias) {
        try {
            return montar(Math.max(0, dias));
        } catch (DataAccessException e) {
            throw new ServicoIndisponivelException("Histórico de passagens indisponível (Postgres)", e);
        }
    }

    Optional<Integer> mediaDoPar(Par par, Instant quando) {
        LocalDate ultimoDia = quando.atZone(relogio.getZone()).toLocalDate();
        List<SomaDoTrecho> somas = repository.somas(quando.minus(PERIODO_DA_MEDIA)).stream()
                .filter(s -> !s.dia().isAfter(ultimoDia)).toList();
        return repository.robo().flatMap(robo ->
                new PainelDasRotas(repository.rotas(), robo, LocalDate.now(relogio), Instant.now(relogio)).media(par, somas));
    }

    private PassagensResponse montar(int dias) {
        Robo robo = repository.robo()
                .orElseThrow(() -> new ServicoIndisponivelException("O robô de passagens ainda não enviou dados", null));
        Instant agora = Instant.now(relogio);
        LocalDate hoje = LocalDate.now(relogio);
        boolean desatualizado = desatualizado(robo.sincronizadoEm(), robo.intervalo(), agora);
        boolean porBusca = dias > 0 && dias <= DIAS_POR_BUSCA;

        PainelDasRotas painel = new PainelDasRotas(repository.rotas(), robo, hoje, agora);
        List<SomaDoTrecho> somas = repository.somas(agora.minus(PERIODO_DA_MEDIA));
        List<Serie> series = painel.series(repository.precos(hoje), somas, repository.pontos(dias, porBusca, hoje));
        OffsetDateTime semPrecoDesde = desatualizado ? null
                : painel.semPrecoDesde(repository.ultimoPreco().orElse(null)).orElse(null);

        return new PassagensResponse(robo.sincronizadoEm(), robo.intervaloHoras(), robo.moeda(), desatualizado,
                semPrecoDesde, Robo.BUSCAS_POR_RODADA, Robo.MINIMO_DA_MEDIA, dias, porBusca ? "busca" : "dia",
                painel.rotas(somas), series, painel.alertas(repository.alertas(), series));
    }

    static boolean desatualizado(OffsetDateTime sincronizado, Duration intervalo, Instant agora) {
        return sincronizado == null || sincronizado.toInstant().isBefore(agora.minus(intervalo.multipliedBy(2)).minus(FOLGA));
    }
}
