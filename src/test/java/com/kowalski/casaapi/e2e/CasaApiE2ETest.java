package com.kowalski.casaapi.e2e;

import com.kowalski.casaapi.agenda.AlertaEnviado;
import com.kowalski.casaapi.agenda.AlertaEnviadoRepository;
import com.kowalski.casaapi.agenda.AlertasDaAgenda;
import com.kowalski.casaapi.arcondicionado.Programacao;
import com.kowalski.casaapi.arcondicionado.ProgramacaoDoAr;
import com.kowalski.casaapi.arcondicionado.ProgramacaoDoArRepository;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.config.monitor.MonitorConfig;
import com.kowalski.casaapi.precos.ComprasDeProdutoService;
import com.kowalski.casaapi.servidor.Amostra;
import com.kowalski.casaapi.servidor.LeiturasDoSistema;
import com.kowalski.casaapi.servidor.ServidorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import javax.sql.DataSource;

import static com.kowalski.casaapi.comum.RelogioConfig.FUSO_DA_CASA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIfEnvironmentVariable(named = "E2E", matches = "1")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CasaApiE2ETest {

    private static final ParameterizedTypeReference<Map<String, Object>> MAPA = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<List<Map<String, Object>>> LISTA = new ParameterizedTypeReference<>() {
    };

    private static final String FIPE_DETALHE = """
            {"price":"R$ %s","brand":"MARCA FIPE E2E","model":"MODELO FIPE E2E","modelYear":%s,
             "fuel":"Flex","codeFipe":"999001-1","referenceMonth":"novembro de 2026"}
            """;

    @DynamicPropertySource
    static void fipeFalsa(DynamicPropertyRegistry registro) {
        try {
            var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            servidor.createContext("/fipe/cars/999001-1/years/", troca -> {
                boolean de2020 = troca.getRequestURI().getPath().endsWith("/2020-1");
                byte[] corpo = FIPE_DETALHE.formatted(de2020 ? "52.300,00" : "48.900,00", de2020 ? 2020 : 2019)
                        .getBytes(StandardCharsets.UTF_8);
                troca.getResponseHeaders().add("Content-Type", "application/json");
                troca.sendResponseHeaders(200, corpo.length);
                troca.getResponseBody().write(corpo);
                troca.close();
            });
            servidor.start();
            registro.add("fipe.url", () -> "http://127.0.0.1:" + servidor.getAddress().getPort() + "/fipe");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate transacao;

    @Autowired
    ProgramacaoDoArRepository programacoesDoAr;

    @Autowired
    ProgramacaoDoAr programacaoDoAr;

    @Autowired
    AlertasDaAgenda alertasDaAgenda;

    @Autowired
    ComprasDeProdutoService comprasDeProduto;

    @Autowired
    PessoaService pessoas;

    @Autowired
    AlertaEnviadoRepository alertasEnviados;

    @Autowired
    ServidorRepository servidor;

    @Autowired
    @Qualifier(MonitorConfig.MONITOR)
    DataSource bancoDoMonitor;

    @LocalServerPort
    int porta;

    private RestClient http;

    @BeforeEach
    void preparar() {
        http = RestClient.builder()
                .baseUrl("http://localhost:" + porta + "/casa-api")
                .defaultStatusHandler(HttpStatusCode::isError, (req, res) -> {
                })
                .build();
    }

    @Test
    void adminEntraERecebeToken() {
        var r = http.post().uri("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email(), "senha", senha())).retrieve().toEntity(MAPA);

        assertThat(r.getStatusCode().value()).isEqualTo(200);
        assertThat((String) r.getBody().get("token")).isNotBlank();
        assertThat(mapa(r.getBody(), "usuario")).containsEntry("papel", "ADMIN");
    }

    private void medirDisco(LocalDateTime quando, String nome, String tipo, double temperatura, long usado) {
        servidor.inserirDiscos(quando, List.of(new LeiturasDoSistema.EspacoDisco(nome, "/mnt/e2e", 1000, usado, usado / 10.0,
                "8:1", "MODELO E2E", tipo, temperatura, "ativo", null)));
    }

    @Test
    void picoDosHdsNaoSeMisturaComODosNvmesEDiscoSemTipoContaComoHd() {
        LocalDate dia = LocalDate.of(2020, 3, 10);
        new JdbcTemplate(bancoDoMonitor).update("DELETE FROM amostra_disco WHERE DATE(coletado_em) BETWEEN ? AND ?", dia, dia.plusDays(2));
        medirDisco(dia.atTime(10, 0), "NVMe", "nvme", 68, 100);
        medirDisco(dia.atTime(10, 0), "SSD", "ssd", 61, 100);
        medirDisco(dia.atTime(10, 0), "Mídia", "hdd", 45, 100);
        medirDisco(dia.atTime(11, 0), "Mídia", "hdd", 47, 100);
        medirDisco(dia.plusDays(1).atTime(10, 0), "Antigo", null, 52, 100);
        medirDisco(dia.plusDays(2).atTime(10, 0), "NVMe", "nvme", 55, 100);

        assertThat(picoDoDia(dia)).containsExactly(68.0, 47.0);
        assertThat(picoDoDia(dia.plusDays(1))).containsExactly(52.0, 52.0);
        assertThat(picoDoDia(dia.plusDays(2))).containsExactly(55.0, null);
        assertThat(picoDoDia(dia.minusDays(1))).containsExactly(null, null);
    }

    private List<Object> picoDoDia(LocalDate dia) {
        Map<String, Object> resumo = mapa(http.get().uri("/v1/servidor/dia?data=" + dia).header("Authorization", token())
                .retrieve().toEntity(MAPA).getBody(), "resumo");
        return Arrays.asList(resumo.get("discoTemperaturaMax"), resumo.get("hdTemperaturaMax"));
    }

    @Test
    void estatisticasPorDiaTrazemOPicoDosHdsEODiaSemDiscoFicaVazio() {
        LocalDate dia = LocalDate.of(2020, 4, 10);
        JdbcTemplate monitor = new JdbcTemplate(bancoDoMonitor);
        monitor.update("DELETE FROM amostra_disco WHERE DATE(coletado_em) BETWEEN ? AND ?", dia, dia.plusDays(1));
        monitor.update("DELETE FROM amostra_servidor WHERE DATE(coletado_em) BETWEEN ? AND ?", dia, dia.plusDays(1));
        for (LocalDate cada : List.of(dia, dia.plusDays(1))) {
            servidor.inserir(new Amostra(cada.atTime(10, 0), 60, 1, 0, 1, 1, 1, 10, 100, 50, 50, 0, 0, 0, null, null, null, null,
                    0, 0, 0, 0, null, null, null, null, null, null, null, 0L));
        }
        medirDisco(dia.atTime(10, 0), "NVMe", "nvme", 66, 100);
        medirDisco(dia.atTime(10, 0), "Mídia", "hdd", 44, 100);

        var dias = http.get().uri("/v1/servidor/dias?de=" + dia + "&ate=" + dia.plusDays(1)).header("Authorization", token())
                .retrieve().toEntity(LISTA).getBody();

        assertThat(dias).extracting(d -> mapa(d, "resumo").get("discoTemperaturaMax")).containsExactly(null, 66.0);
        assertThat(dias).extracting(d -> mapa(d, "resumo").get("hdTemperaturaMax")).containsExactly(null, 44.0);
    }

    @Test
    void previsaoDeDiscoCheioUsaAUltimaMedicaoDeCadaDia() {
        String nome = "Previsao E2E";
        new JdbcTemplate(bancoDoMonitor).update("DELETE FROM amostra_disco WHERE nome = ?", nome);
        LocalDate hoje = LocalDate.now(FUSO_DA_CASA);
        for (int atras = 0; atras < 10; atras++) {
            medirDisco(hoje.minusDays(atras).atTime(0, 1), nome, "hdd", 40, 900);
            medirDisco(hoje.minusDays(atras).atTime(0, 2), nome, "hdd", 40, 500 - atras * 10L);
        }
        medirDisco(hoje.minusDays(40).atTime(0, 1), nome, "hdd", 40, 1);

        var previsao = http.get().uri("/v1/servidor/discos/previsao").header("Authorization", token())
                .retrieve().toEntity(LISTA).getBody();

        assertThat(previsao).filteredOn(p -> nome.equals(p.get("nome")))
                .containsExactly(Map.of("nome", nome, "crescimentoPorDia", 10, "diasParaEncher", 50));
    }

    @Test
    void senhaErradaNaoEntra() {
        var r = http.post().uri("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email(), "senha", "errada")).retrieve().toBodilessEntity();
        assertThat(r.getStatusCode().value()).isEqualTo(401);
    }

    @Test
    void trocarAPropriaSenhaDerrubaOOutroAparelhoEASenhaDoAdminDerrubaTodos() {
        String admin = token();
        String email = "troca-" + System.nanoTime() + "@e2e.local";
        Number id = (Number) http.post().uri("/v1/pessoas").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nome", "TROCA E2E " + System.nanoTime(), "email", email, "senha", "senha-antiga"))
                .retrieve().toEntity(MAPA).getBody().get("id");
        String aparelho = entrarCom(email, "senha-antiga");
        String outroAparelho = entrarCom(email, "senha-antiga");

        var troca = http.post().uri("/v1/auth/senha").header("Authorization", aparelho).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("senhaAtual", "senha-antiga", "novaSenha", "senha-nova-1")).retrieve().toEntity(MAPA);
        assertThat(troca.getStatusCode().value()).isEqualTo(200);
        String renovado = "Bearer " + troca.getBody().get("token");

        assertThat(statusDoMe(outroAparelho)).isEqualTo(401);
        assertThat(statusDoMe(aparelho)).isEqualTo(401);
        assertThat(statusDoMe(renovado)).isEqualTo(200);
        assertThat(statusDoMe(entrarCom(email, "senha-nova-1"))).isEqualTo(200);

        assertThat(http.put().uri("/v1/pessoas/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nome", "TROCA E2E " + id, "email", email, "senha", "senha-do-admin"))
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(200);
        assertThat(statusDoMe(renovado)).isEqualTo(401);
        assertThat(http.delete().uri("/v1/pessoas/" + id).header("Authorization", admin).retrieve()
                .toBodilessEntity().getStatusCode().value()).isEqualTo(204);
    }

    @Test
    void salvarOTelegramAoMesmoTempoNaoDesfazATrocaDeSenha() throws Exception {
        String admin = token();
        String email = "corrida-" + System.nanoTime() + "@e2e.local";
        long id = ((Number) http.post().uri("/v1/pessoas").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nome", "CORRIDA E2E " + System.nanoTime(), "email", email, "senha", "senha-antiga"))
                .retrieve().toEntity(MAPA).getBody().get("id")).longValue();
        String antiga = entrarCom(email, "senha-antiga");
        CountDownLatch trocou = new CountDownLatch(1);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<Integer> troca = transacao.execute(_ -> {
                pessoas.definirTelegram(id, "123456");
                Future<Integer> pedido = executor.submit(() -> {
                    int status = http.post().uri("/v1/auth/senha").header("Authorization", antiga)
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(Map.of("senhaAtual", "senha-antiga", "novaSenha", "senha-nova-1"))
                            .retrieve().toBodilessEntity().getStatusCode().value();
                    trocou.countDown();
                    return status;
                });
                esperarAte2Segundos(trocou);
                return pedido;
            });
            assertThat(troca.get(10, TimeUnit.SECONDS)).isEqualTo(200);
        }

        assertThat(statusDoMe(antiga)).isEqualTo(401);
        assertThat(statusDoMe(entrarCom(email, "senha-nova-1"))).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT telegram_chat_id FROM pessoa WHERE id = ?", String.class, id)).isEqualTo("123456");
        assertThat(http.delete().uri("/v1/pessoas/" + id).header("Authorization", admin).retrieve()
                .toBodilessEntity().getStatusCode().value()).isEqualTo(204);
    }

    private static void esperarAte2Segundos(CountDownLatch sinal) {
        try {
            sinal.await(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private String entrarCom(String email, String senha) {
        return "Bearer " + http.post().uri("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "senha", senha)).retrieve().toEntity(MAPA).getBody().get("token");
    }

    private int statusDoMe(String token) {
        return http.get().uri("/v1/auth/me").header("Authorization", token).retrieve().toBodilessEntity().getStatusCode().value();
    }

    @Test
    void semTokenNaoAcessaNada() {
        assertThat(http.get().uri("/v1/pessoas").retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(401);
        assertThat(http.get().uri("/v1/servidor/ventilacao").retrieve().toBodilessEntity().getStatusCode().value())
                .isEqualTo(401);
    }

    @Test
    void crescimentoDaFamiliaAteOResumoDaPesagem() {
        String token = token();
        var familia = http.post().uri("/v1/crescimento/familias").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("nome", "Família E2E"))
                .retrieve().toEntity(MAPA);
        assertThat(familia.getStatusCode().is2xxSuccessful()).isTrue();
        String familiaId = (String) familia.getBody().get("id");

        LocalDate nascimento = LocalDate.now(FUSO_DA_CASA).minusDays(60);
        var crianca = http.post().uri("/v1/crescimento/familias/{f}/criancas", familiaId).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nome", "Bebê E2E", "nascimento", nascimento.toString(), "sexo", "F"))
                .retrieve().toEntity(MAPA);
        assertThat(crianca.getStatusCode().is2xxSuccessful()).isTrue();
        String criancaId = (String) crianca.getBody().get("id");

        var medicao = http.post().uri("/v1/crescimento/criancas/{c}/medicoes", criancaId).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("data", LocalDate.now(FUSO_DA_CASA).toString(), "pesoKg", 5.1, "comprimentoCm", 57.0))
                .retrieve().toEntity(MAPA);
        assertThat(medicao.getStatusCode().is2xxSuccessful()).isTrue();

        var medicoes = http.get().uri("/v1/crescimento/criancas/{c}/medicoes", criancaId).header("Authorization", token)
                .retrieve().toEntity(LISTA);
        assertThat(medicoes.getBody()).hasSize(1);

        var resumo = http.get().uri("/v1/crescimento/criancas/{c}/resumo", criancaId).header("Authorization", token)
                .retrieve().toEntity(MAPA);
        assertThat(resumo.getStatusCode().value()).isEqualTo(200);
        assertThat(resumo.getBody()).containsEntry("idadeDias", 60);
        Map<String, Object> peso = mapa(mapa(resumo.getBody(), "ultimas"), "PESO");
        assertThat(((Number) peso.get("valor")).doubleValue()).isEqualTo(5.1);
        assertThat(peso.get("percentil")).isNotNull();

        var familias = http.get().uri("/v1/crescimento/familias").header("Authorization", token).retrieve().toEntity(LISTA);
        assertThat(familias.getBody()).extracting(f -> f.get("id")).contains(familiaId);
    }

    private String criancaDeTeste(String token) {
        var familia = http.post().uri("/v1/crescimento/familias").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("nome", "Família E2E")).retrieve().toEntity(MAPA);
        var crianca = http.post().uri("/v1/crescimento/familias/{f}/criancas", familia.getBody().get("id"))
                .header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nome", "Bebê E2E", "nascimento", LocalDate.now(FUSO_DA_CASA).minusDays(200).toString(), "sexo", "F"))
                .retrieve().toEntity(MAPA);
        assertThat(crianca.getStatusCode().value()).isEqualTo(201);
        return "/v1/crescimento/criancas/" + crianca.getBody().get("id");
    }

    private Map<String, Object> ler(String token, String uri) {
        return http.get().uri(uri).header("Authorization", token).retrieve().toEntity(MAPA).getBody();
    }

    private List<Map<String, Object>> listar(String token, String uri) {
        return http.get().uri(uri).header("Authorization", token).retrieve().toEntity(LISTA).getBody();
    }

    private Map<String, Object> criar(String token, String uri, Map<String, ?> corpo) {
        var r = http.post().uri(uri).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).body(corpo)
                .retrieve().toEntity(MAPA);
        assertThat(r.getStatusCode().value()).isEqualTo(201);
        return r.getBody();
    }

    private int alterar(String token, String uri, Map<String, ?> corpo) {
        return http.put().uri(uri).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).body(corpo)
                .retrieve().toBodilessEntity().getStatusCode().value();
    }

    private int excluir(String token, String uri) {
        return http.delete().uri(uri).header("Authorization", token).retrieve().toBodilessEntity().getStatusCode().value();
    }

    @Test
    void consultaMarcadaFechaComORegistroEReabreQuandoEleSai() {
        String token = token();
        String crianca = criancaDeTeste(token);
        LocalDate hoje = LocalDate.now(FUSO_DA_CASA);
        String retorno = hoje.plusDays(30).toString();
        String agendaDeHoje = "/v1/agenda?de=" + hoje + "&ate=" + hoje;

        String marcada = (String) criar(token, crianca + "/consultas",
                Map.of("data", hoje.toString(), "hora", "14:30", "profissional", "Dra. Teste")).get("id");

        assertThat(ler(token, crianca + "/resumo")).containsEntry("proximaConsulta", hoje.toString())
                .containsEntry("horaDaProximaConsulta", "14:30:00").containsEntry("consultaSemRegistro", null);
        assertThat(listar(token, agendaDeHoje)).filteredOn(i -> ("consulta:" + marcada).equals(i.get("chave")))
                .singleElement().satisfies(i -> assertThat(i).containsEntry("hora", "14:30:00").containsEntry("concluido", false));

        String registro = (String) criar(token, crianca + "/registros", Map.of("data", hoje.toString(), "tipo", "CONSULTA",
                "texto", "Tudo bem", "proximaConsulta", retorno, "consultaMarcadaId", marcada)).get("id");

        assertThat(listar(token, crianca + "/consultas")).singleElement()
                .satisfies(c -> assertThat(c).containsEntry("data", retorno).containsEntry("retorno", true));
        assertThat(listar(token, agendaDeHoje)).filteredOn(i -> ("consulta:" + marcada).equals(i.get("chave")))
                .singleElement().satisfies(i -> assertThat(i).containsEntry("concluido", true));
        assertThat(alterar(token, crianca + "/consultas/" + marcada, Map.of("data", retorno))).isEqualTo(400);

        assertThat(excluir(token, crianca + "/registros/" + registro)).isEqualTo(204);

        assertThat(listar(token, crianca + "/consultas")).singleElement()
                .satisfies(c -> assertThat(c).containsEntry("id", marcada).containsEntry("data", hoje.toString()));
        assertThat(alterar(token, crianca + "/consultas/" + marcada, Map.of("data", retorno))).isEqualTo(200);
        assertThat(listar(token, crianca + "/consultas")).singleElement()
                .satisfies(c -> assertThat(c).containsEntry("data", retorno).containsEntry("hora", null));
        assertThat(excluir(token, crianca + "/consultas/" + marcada)).isEqualTo(204);
        assertThat(listar(token, crianca + "/consultas")).isEmpty();
    }

    @Test
    void migrationCopiaSoOsRetornosEmAbertoDoDiario() {
        String token = token();
        LocalDate hoje = LocalDate.now(FUSO_DA_CASA);
        String comRetornos = criancaDeTeste(token);
        String jaConsultada = criancaDeTeste(token);

        transacao.executeWithoutResult(t -> {
            t.setRollbackOnly();
            consultaAntiga(comRetornos, hoje.minusDays(100), hoje.minusDays(61), false);
            consultaAntiga(comRetornos, hoje.minusDays(90), hoje.minusDays(20), true);
            consultaAntiga(comRetornos, hoje.minusDays(80), hoje.minusDays(10), false);
            consultaAntiga(comRetornos, hoje.minusDays(30), hoje.plusDays(40), false);
            consultaAntiga(comRetornos, hoje.minusDays(30), hoje.plusDays(40), false);
            consultaAntiga(jaConsultada, hoje.minusDays(40), hoje.minusDays(10), false);
            consultaAntiga(jaConsultada, hoje.minusDays(9), null, false);

            copiarRetornos();
            copiarRetornos();

            assertThat(datasMarcadas(comRetornos)).containsExactly(hoje.minusDays(10), hoje.plusDays(40));
            assertThat(datasMarcadas(jaConsultada)).isEmpty();
        });
    }

    private void consultaAntiga(String crianca, LocalDate data, LocalDate retorno, boolean realizado) {
        jdbc.update("""
                INSERT INTO crescimento.registro (id, crianca_id, data, tipo, proxima_consulta, retorno_realizado, criado_por)
                VALUES (gen_random_uuid(), ?::uuid, ?, 'CONSULTA', ?, ?, 1)
                """, idDa(crianca), data, retorno, realizado);
    }

    private void copiarRetornos() {
        try {
            String script = Files.readString(Path.of("src/main/resources/db/crescimento/V10__consultas.sql"));
            int inicio = script.indexOf("INSERT INTO crescimento.consulta_marcada");
            jdbc.execute(script.substring(inicio, script.indexOf(';', inicio)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private List<LocalDate> datasMarcadas(String crianca) {
        return jdbc.queryForList("SELECT data FROM crescimento.consulta_marcada WHERE crianca_id = ?::uuid ORDER BY data",
                LocalDate.class, idDa(crianca));
    }

    private static String idDa(String crianca) {
        return crianca.substring(crianca.lastIndexOf('/') + 1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void faseQueJaPassouEMarcadaDeUmaVezSemData() {
        String token = token();
        String crianca = criancaDeTeste(token);
        assertThat(alterar(token, crianca + "/marcos/m03d", Map.of("atingidoEm", LocalDate.now(FUSO_DA_CASA).minusDays(60).toString())))
                .isEqualTo(200);

        var resposta = http.post().uri(crianca + "/marcos/fases/f3").header("Authorization", token).retrieve().toEntity(MAPA);

        assertThat(resposta.getStatusCode().value()).isEqualTo(200);
        var f3 = ((List<Map<String, Object>>) ler(token, crianca + "/marcos").get("faixas")).stream()
                .filter(f -> "f3".equals(f.get("id"))).findFirst().orElseThrow();
        var marcos = (List<Map<String, Object>>) f3.get("marcos");
        assertThat(marcos).allSatisfy(m -> assertThat(m).containsEntry("situacao", "ATINGIDO"));
        assertThat(marcos).filteredOn(m -> !"m03d".equals(m.get("id"))).hasSize(3)
                .allSatisfy(m -> assertThat(m).containsEntry("atingidoEm", null).containsEntry("idadeAoAtingir", null));
        assertThat(marcos).filteredOn(m -> "m03d".equals(m.get("id"))).singleElement()
                .satisfies(m -> assertThat(m.get("atingidoEm")).isNotNull());
    }

    @Test
    void perguntasDaConsultaSaoGuardadasMarcadasEApagadas() {
        String token = token();
        String crianca = criancaDeTeste(token);

        String id = (String) criar(token, crianca + "/perguntas", Map.of("texto", "Pode viajar?")).get("id");
        assertThat(alterar(token, crianca + "/perguntas/" + id, Map.of("texto", "Pode viajar de avião?", "feita", true))).isEqualTo(200);

        assertThat(listar(token, crianca + "/perguntas")).singleElement()
                .satisfies(p -> assertThat(p).containsEntry("texto", "Pode viajar de avião?").containsEntry("feita", true));
        assertThat(excluir(token, crianca + "/perguntas/" + id)).isEqualTo(204);
        assertThat(listar(token, crianca + "/perguntas")).isEmpty();
    }

    @Test
    void agendaTrazCompromissoEFaturaComASomaDasParcelasDoMes() {
        String token = token();
        var cartao = http.put().uri("/v1/cartoes/{id}", "00000000-0000-0000-0000-0000000000c1").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("nome", "E2E CARTAO", "diaVencimento", 31))
                .retrieve().toEntity(MAPA);
        assertThat(cartao.getStatusCode().value()).isEqualTo(200);
        assertThat(cartao.getBody().get("diaVencimento")).isEqualTo(31);

        var compra = http.post().uri("/v1/compras").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nomeProduto", "Agenda E2E", "valorProduto", 300, "dataCompra", "2030-01-31",
                        "numeroParcelas", 3, "nomePessoaCompra", "ADMIN E2E",
                        "tipoLancamentoId", "00000000-0000-0000-0000-0000000000c1",
                        "categoriaId", "00000000-0000-0000-0000-0000000000a1"))
                .retrieve().toBodilessEntity();
        assertThat(compra.getStatusCode().is2xxSuccessful()).isTrue();

        var marcado = http.post().uri("/v1/agenda/compromissos").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("titulo", "Dentista E2E", "data", "2030-03-10", "hora", "07:00", "alerta", "NO_DIA"))
                .retrieve().toEntity(MAPA);
        assertThat(marcado.getStatusCode().value()).isEqualTo(201);

        var agenda = http.get().uri("/v1/agenda?de=2030-01-01&ate=2030-06-30").header("Authorization", token)
                .retrieve().toEntity(LISTA);
        assertThat(agenda.getStatusCode().value()).isEqualTo(200);
        var faturas = agenda.getBody().stream().filter(i -> "FATURA".equals(i.get("tipo"))).toList();
        assertThat(faturas).extracting(i -> i.get("data")).containsExactly("2030-02-28", "2030-03-31", "2030-04-30");
        assertThat(faturas).allSatisfy(f -> assertThat(((Number) f.get("valor")).doubleValue()).isEqualTo(100.0));
        assertThat(faturas).allSatisfy(f -> assertThat(f.get("titulo")).isEqualTo("Fatura E2E CARTAO"));
        assertThat(agenda.getBody()).anySatisfy(i -> {
            assertThat(i.get("tipo")).isEqualTo("COMPROMISSO");
            assertThat(i.get("titulo")).isEqualTo("Dentista E2E");
        });

        String id = (String) marcado.getBody().get("compromissoId");
        assertThat(http.delete().uri("/v1/agenda/compromissos/{id}", id).header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);
    }

    @Test
    void pularUmaDataTiraSoElaDaAgendaEMudarARepeticaoATrazDeVolta() {
        String token = token();
        Map<String, Object> semanal = Map.of("titulo", "Aula E2E", "data", "2030-09-02", "repeticao", "SEMANAL");
        var aula = http.post().uri("/v1/agenda/compromissos").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(semanal).retrieve().toEntity(MAPA);
        String id = (String) aula.getBody().get("compromissoId");

        assertThat(pular(token, id, "2030-09-09")).isEqualTo(204);
        assertThat(pular(token, id, "2030-09-09")).isEqualTo(204);
        assertThat(pular(token, id, "2030-09-10")).isEqualTo(400);
        assertThat(datasDe(token, "Aula E2E")).containsExactly("2030-09-02", "2030-09-16", "2030-09-23", "2030-09-30");

        http.put().uri("/v1/agenda/compromissos/{id}", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("titulo", "Aula E2E", "data", "2030-09-02", "repeticao", "MENSAL")).retrieve().toBodilessEntity();
        http.put().uri("/v1/agenda/compromissos/{id}", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(semanal).retrieve().toBodilessEntity();
        assertThat(datasDe(token, "Aula E2E")).contains("2030-09-09");

        assertThat(pular(token, id, "2030-09-02")).isEqualTo(204);
        assertThat(http.delete().uri("/v1/agenda/compromissos/{id}", id).header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);
        assertThat(pular(token, id, "2030-09-16")).isEqualTo(404);
    }

    private int pular(String token, String id, String data) {
        return http.delete().uri("/v1/agenda/compromissos/{id}/datas/{data}", id, data).header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().value();
    }

    private List<Object> datasDe(String token, String titulo) {
        return http.get().uri("/v1/agenda?de=2030-09-01&ate=2030-09-30").header("Authorization", token)
                .retrieve().toEntity(LISTA).getBody().stream()
                .filter(i -> titulo.equals(i.get("titulo"))).map(i -> i.get("data")).toList();
    }

    @Test
    void periodoDeFeriasApareceEmQualquerConsultaQueToqueNosDias() {
        String token = token();
        var ferias = http.post().uri("/v1/agenda/compromissos").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("titulo", "Férias E2E", "data", "2030-07-01", "dataFim", "2030-07-20", "alerta", "NO_DIA"))
                .retrieve().toEntity(MAPA);
        assertThat(ferias.getBody()).containsEntry("data", "2030-07-01").containsEntry("dataFim", "2030-07-20");

        var meio = http.get().uri("/v1/agenda?de=2030-07-10&ate=2030-07-12").header("Authorization", token)
                .retrieve().toEntity(LISTA);
        assertThat(meio.getBody()).anySatisfy(i -> {
            assertThat(i.get("titulo")).isEqualTo("Férias E2E");
            assertThat(i.get("data")).isEqualTo("2030-07-01");
        });
        var depois = http.get().uri("/v1/agenda?de=2030-07-21&ate=2030-07-31").header("Authorization", token)
                .retrieve().toEntity(LISTA);
        assertThat(depois.getBody()).noneSatisfy(i -> assertThat(i.get("titulo")).isEqualTo("Férias E2E"));

        String id = (String) ferias.getBody().get("compromissoId");
        http.delete().uri("/v1/agenda/compromissos/{id}", id).header("Authorization", token).retrieve().toBodilessEntity();
    }

    @Test
    @SuppressWarnings("unchecked")
    void faturasDoCartaoTrazemAsParcelasPorMesDeVencimento() {
        String token = token();
        var cartao = http.post().uri("/v1/cartoes").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nome", "E2E CARTAO FATURAS", "diaVencimento", 10)).retrieve().toEntity(MAPA);
        String id = (String) cartao.getBody().get("id");

        var compra = http.post().uri("/v1/compras").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nomeProduto", "Fatura E2E", "valorProduto", 300, "dataCompra", "2031-01-15",
                        "numeroParcelas", 3, "nomePessoaCompra", "ADMIN E2E", "tipoLancamentoId", id,
                        "categoriaId", "00000000-0000-0000-0000-0000000000a1"))
                .retrieve().toBodilessEntity();
        assertThat(compra.getStatusCode().is2xxSuccessful()).isTrue();

        var faturas = http.get().uri("/v1/cartoes/{id}/faturas", id).header("Authorization", token)
                .retrieve().toEntity(LISTA);

        assertThat(faturas.getStatusCode().value()).isEqualTo(200);
        assertThat(faturas.getBody()).extracting(f -> f.get("ano") + "-" + f.get("mes"))
                .containsExactly("2031-4", "2031-3", "2031-2");
        assertThat(faturas.getBody()).allSatisfy(f -> assertThat(((Number) f.get("total")).doubleValue()).isEqualTo(100.0));
        var parcela = ((List<Map<String, Object>>) faturas.getBody().getFirst().get("parcelas")).getFirst();
        assertThat(parcela).containsEntry("produto", "FATURA E2E").containsEntry("pessoa", "ADMIN E2E")
                .containsEntry("numeroParcela", 3).containsEntry("numeroParcelas", 3);
        assertThat(faturas.getBody()).allSatisfy(f -> assertThat(f.get("paga")).isEqualTo(false));

        var paga = http.put().uri("/v1/cartoes/{id}/faturas/2031/2", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("paga", true, "dataPagamento", "2031-02-10"))
                .retrieve().toEntity(MAPA);
        assertThat(paga.getBody()).containsEntry("paga", true).containsEntry("dataPagamento", "2031-02-10");
        var depois = http.get().uri("/v1/cartoes/{id}/faturas", id).header("Authorization", token).retrieve().toEntity(LISTA);
        assertThat(depois.getBody()).extracting(f -> f.get("mes") + ":" + f.get("paga"))
                .containsExactly("4:false", "3:false", "2:true");

        http.put().uri("/v1/cartoes/{id}/faturas/2031/2", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("paga", false)).retrieve().toBodilessEntity();
        var desmarcada = http.get().uri("/v1/cartoes/{id}/faturas", id).header("Authorization", token).retrieve().toEntity(LISTA);
        assertThat(desmarcada.getBody()).allSatisfy(f -> assertThat(f.get("paga")).isEqualTo(false));
    }

    @Test
    void faturaEmAbertoSomaAsPessoasEPassaParaASeguinteQuandoAMostradaEPaga() {
        String token = token();
        String id = (String) http.post().uri("/v1/cartoes").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nome", "E2E CARTAO EM ABERTO", "diaVencimento", 31)).retrieve().body(MAPA).get("id");
        assertThat(faturaEmAberto(token, id)).isEmpty();

        criarPessoa(token, "E2E ABERTO UM", "aberto1@e2e.local");
        criarPessoa(token, "E2E ABERTO DOIS", "aberto2@e2e.local");
        for (String pessoa : List.of("E2E ABERTO UM", "E2E ABERTO DOIS")) {
            var compra = http.post().uri("/v1/compras").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("nomeProduto", "Em aberto E2E", "valorProduto", 300, "dataCompra", "2031-01-15",
                            "numeroParcelas", 3, "nomePessoaCompra", pessoa, "tipoLancamentoId", id,
                            "categoriaId", "00000000-0000-0000-0000-0000000000a1"))
                    .retrieve().toBodilessEntity();
            assertThat(compra.getStatusCode().is2xxSuccessful()).isTrue();
        }

        assertThat(faturaEmAberto(token, id)).singleElement().satisfies(f -> {
            assertThat(f).containsEntry("ano", 2031).containsEntry("mes", 2).containsEntry("vencimento", "2031-02-28");
            assertThat(((Number) f.get("total")).doubleValue()).isEqualTo(200.0);
        });

        http.put().uri("/v1/cartoes/{id}/faturas/2031/2", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("paga", true)).retrieve().toBodilessEntity();
        assertThat(faturaEmAberto(token, id)).singleElement()
                .satisfies(f -> assertThat(f).containsEntry("mes", 3).containsEntry("vencimento", "2031-03-31"));
    }

    @Test
    void faturaEmAbertoComecaNoPrimeiroDiaDoMesDeDozeMesesAtras() {
        String token = token();
        criarPessoa(token, "E2E JANELA", "janela@e2e.local");
        String noLimite = criarCartao(token, Map.of("nome", "E2E JANELA DENTRO"));
        String antesDoLimite = criarCartao(token, Map.of("nome", "E2E JANELA FORA"));
        for (String cartao : List.of(noLimite, antesDoLimite)) lancarCompra(token, compraEm("2034-03-27", "E2E JANELA", cartao));
        LocalDate limite = LocalDate.now(FUSO_DA_CASA).withDayOfMonth(1).minusMonths(12);

        moverParcelasDoCartaoPara(noLimite, limite.toString());
        moverParcelasDoCartaoPara(antesDoLimite, limite.minusDays(1).toString());

        assertThat(faturaEmAberto(token, noLimite)).singleElement().satisfies(f -> assertThat(f)
                .containsEntry("ano", limite.getYear()).containsEntry("mes", limite.getMonthValue()));
        assertThat(faturaEmAberto(token, antesDoLimite)).isEmpty();

        lancarCompra(token, compraEm("2034-03-27", "E2E JANELA", antesDoLimite));
        assertThat(faturaEmAberto(token, antesDoLimite)).singleElement()
                .satisfies(f -> assertThat(f).containsEntry("ano", 2034).containsEntry("mes", 4));
    }

    private List<Map<String, Object>> faturaEmAberto(String token, String cartaoId) {
        return http.get().uri("/v1/cartoes/faturas-em-aberto").header("Authorization", token).retrieve().body(LISTA)
                .stream().filter(f -> cartaoId.equals(f.get("cartaoId"))).toList();
    }

    @Test
    void cartaoNovoSoSaiSemComprasECompraExigeCategoria() {
        String token = token();
        var novo = http.post().uri("/v1/cartoes").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nome", "E2E CARTAO NOVO", "diaVencimento", 5)).retrieve().toEntity(MAPA);
        assertThat(novo.getStatusCode().value()).isEqualTo(201);
        String id = (String) novo.getBody().get("id");

        var lista = http.get().uri("/v1/cartoes").header("Authorization", token).retrieve().toEntity(LISTA);
        assertThat(lista.getBody()).anySatisfy(c -> assertThat(c.get("nome")).isEqualTo("E2E CARTAO NOVO"));

        var semCategoria = http.post().uri("/v1/compras").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nomeProduto", "Sem categoria E2E", "valorProduto", 10, "dataCompra", "2030-01-10",
                        "numeroParcelas", 1, "nomePessoaCompra", "ADMIN E2E", "tipoLancamentoId", id))
                .retrieve().toBodilessEntity();
        assertThat(semCategoria.getStatusCode().value()).isEqualTo(400);

        var usado = http.get().uri("/v1/cartoes").header("Authorization", token).retrieve().toEntity(LISTA);
        assertThat(usado.getBody()).filteredOn(c -> id.equals(c.get("id")))
                .singleElement().satisfies(c -> assertThat(((Number) c.get("compras")).longValue()).isZero());
        assertThat(http.delete().uri("/v1/cartoes/{id}", id).header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);
        assertThat(http.delete().uri("/v1/cartoes/{id}", "00000000-0000-0000-0000-0000000000c1").header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(400);
    }

    @Test
    void eventoDoGoogleDeVariosDiasApareceEmQualquerConsultaQueToqueNosDias() {
        String token = token();
        Long admin = jdbc.queryForObject("SELECT id FROM public.pessoa WHERE email = ?", Long.class, System.getenv("E2E_EMAIL"));
        jdbc.update("""
                INSERT INTO public.google_evento (pessoa_id, calendario_id, evento_id, calendario, titulo, data, hora, data_fim)
                VALUES (?, 'e2e', 'viagem', 'Agenda E2E', 'Viagem E2E', '2031-12-30', '22:00', '2032-01-02'),
                       (?, 'e2e', 'jantar', 'Agenda E2E', 'Jantar E2E', '2031-12-30', '20:00', NULL)""", admin, admin);
        try {
            assertThat(titulosDaAgenda(token, "2031-12-30", "2031-12-30")).contains("Viagem E2E", "Jantar E2E");
            assertThat(titulosDaAgenda(token, "2032-01-01", "2032-01-01")).contains("Viagem E2E").doesNotContain("Jantar E2E");
            assertThat(titulosDaAgenda(token, "2032-01-02", "2032-01-31")).contains("Viagem E2E");
            assertThat(titulosDaAgenda(token, "2032-01-03", "2032-01-31")).doesNotContain("Viagem E2E");
            assertThat(titulosDaAgenda(token, "2031-12-01", "2031-12-29")).doesNotContain("Viagem E2E", "Jantar E2E");
        } finally {
            jdbc.update("DELETE FROM public.google_evento WHERE pessoa_id = ? AND calendario_id = 'e2e'", admin);
        }
    }

    private List<Object> titulosDaAgenda(String token, String de, String ate) {
        return http.get().uri("/v1/agenda?de={de}&ate={ate}", de, ate).header("Authorization", token)
                .retrieve().toEntity(LISTA).getBody().stream().map(i -> i.get("titulo")).toList();
    }

    @Test
    void googleAgendaSemCredencialFicaDesligado() {
        String token = token();
        var estado = http.get().uri("/v1/agenda/google").header("Authorization", token).retrieve().toEntity(MAPA);
        assertThat(estado.getStatusCode().value()).isEqualTo(200);
        assertThat(estado.getBody()).containsEntry("disponivel", false).containsEntry("conectado", false);
        assertThat(http.post().uri("/v1/agenda/google/conexao").header("Authorization", token).retrieve()
                .toBodilessEntity().getStatusCode().value()).isEqualTo(400);
        assertThat(http.post().uri("/v1/agenda/google/sincronizacao").header("Authorization", token).retrieve()
                .toBodilessEntity().getStatusCode().value()).isEqualTo(400);
    }

    @Test
    void criancaDeOutraFamiliaNaoAparece() {
        var r = http.get().uri("/v1/crescimento/criancas/{c}", "00000000-0000-0000-0000-000000000000")
                .header("Authorization", token()).retrieve().toBodilessEntity();
        assertThat(r.getStatusCode().value()).isIn(403, 404);
    }

    @Test
    void ventilacaoGravadaPelaIntegracaoApareceParaOAdmin() {
        var leitura = Map.of("tomada", "on", "precisa", true, "automatica", true, "soc", 48.5, "hds", 41.0, "nvme", 52.0,
                "limiteSoc", Map.of("liga", 55, "desliga", 48), "limiteHds", Map.of("liga", 55, "desliga", 45),
                "limiteNvme", Map.of("liga", 60, "desliga", 55));
        var gravou = http.post().uri("/v1/servidor/ventilacao").header("X-API-KEY", chave())
                .contentType(MediaType.APPLICATION_JSON).body(leitura).retrieve().toBodilessEntity();
        assertThat(gravou.getStatusCode().value()).isEqualTo(204);

        String token = token();
        var agora = http.get().uri("/v1/servidor/ventilacao").header("Authorization", token).retrieve().toEntity(MAPA);
        assertThat(agora.getStatusCode().value()).isEqualTo(200);
        assertThat(agora.getBody()).containsEntry("desatualizado", false);
        Map<String, Object> l = mapa(agora.getBody(), "leitura");
        assertThat(l).containsEntry("tomada", "on");
        assertThat(mapa(l, "limiteHds")).containsEntry("liga", 55.0).containsEntry("desliga", 45.0);
        assertThat(((Number) agora.getBody().get("minutosLigadaHoje")).longValue()).isGreaterThanOrEqualTo(1);

        var dia = http.get().uri("/v1/servidor/ventilacao/dia").header("Authorization", token).retrieve().toEntity(MAPA);
        assertThat(dia.getStatusCode().value()).isEqualTo(200);
        assertThat((List<?>) dia.getBody().get("pontos")).isNotEmpty();
    }

    @Test
    void minutosSemPotenciaDoArSaoIguaisNoDiaENosDias() {
        var envio = Map.of("aparelhos", List.of(
                Map.of("aparelho", "climate.falta_medido", "modo", "cool", "ajustado", 24, "ambiente", 25.0, "potencia", 900),
                Map.of("aparelho", "climate.falta_desligado", "modo", "off"),
                Map.of("aparelho", "climate.falta_ligado", "modo", "cool", "ajustado", 24, "ambiente", 25.0),
                Map.of("aparelho", "climate.falta_queda", "modo", "unavailable"),
                Map.of("aparelho", "climate.falta_desconhecido", "modo", "unknown")));
        assertThat(http.post().uri("/v1/ar-condicionado").header("X-API-KEY", chave()).contentType(MediaType.APPLICATION_JSON)
                .body(envio).retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);

        String token = token();
        var dias = http.get().uri("/v1/ar-condicionado/dias").header("Authorization", token).retrieve().toEntity(LISTA).getBody();
        var dia = http.get().uri("/v1/ar-condicionado/dia").header("Authorization", token).retrieve().toEntity(MAPA).getBody();
        @SuppressWarnings("unchecked") var doDia = ((List<Map<String, Object>>) dia.get("aparelhos")).stream()
                .map(a -> mapa(a, "resumo")).toList();
        var esperado = Map.of("climate.falta_medido", 0L, "climate.falta_desligado", 0L, "climate.falta_ligado", 1L,
                "climate.falta_queda", 1L, "climate.falta_desconhecido", 1L);

        assertThat(semPotenciaPorAparelho(dias)).isEqualTo(esperado);
        assertThat(semPotenciaPorAparelho(doDia)).isEqualTo(esperado);
    }

    private static Map<String, Long> semPotenciaPorAparelho(List<Map<String, Object>> resumos) {
        return resumos.stream().filter(r -> ((String) r.get("aparelho")).startsWith("climate.falta_"))
                .collect(Collectors.toMap(r -> (String) r.get("aparelho"), r -> ((Number) r.get("minutosSemPotencia")).longValue()));
    }

    @Test
    void consumoDoArComSolCruzaAsLeiturasComAGeracaoDaHora() {
        var envio = Map.of("aparelhos", List.of(
                Map.of("aparelho", "climate.sol_ligado", "modo", "cool", "ajustado", 24, "ambiente", 25.0, "potencia", 3000),
                Map.of("aparelho", "climate.sol_sem_medicao", "modo", "cool", "ajustado", 24, "ambiente", 25.0)));
        assertThat(http.post().uri("/v1/ar-condicionado").header("X-API-KEY", chave()).contentType(MediaType.APPLICATION_JSON)
                .body(envio).retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);

        var sol = http.get().uri("/v1/ar-condicionado/sol").header("Authorization", token()).retrieve().toEntity(LISTA);

        assertThat(sol.getStatusCode().value()).isEqualTo(200);
        assertThat(sol.getBody()).filteredOn(s -> ((String) s.get("aparelho")).startsWith("climate.sol_")).singleElement()
                .satisfies(s -> assertThat(s).containsEntry("aparelho", "climate.sol_ligado")
                        .containsEntry("kwh", 0.05).containsEntry("kwhComSol", 0.05));
    }

    private void leituraDoAr(String aparelho, String modo) {
        assertThat(http.post().uri("/v1/ar-condicionado").header("X-API-KEY", chave()).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("aparelhos", List.of(Map.of("aparelho", aparelho, "nome", "Programado", "modo", modo))))
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);
    }

    private int programar(String caminho, String aparelho, Integer horas) {
        Map<String, Object> corpo = new java.util.HashMap<>(Map.of("aparelho", aparelho));
        corpo.put("horas", horas);
        return http.put().uri("/v1/ar-condicionado/" + caminho).header("Authorization", token())
                .contentType(MediaType.APPLICATION_JSON).body(corpo).retrieve().toBodilessEntity().getStatusCode().value();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> arAgora(String aparelho) {
        var agora = http.get().uri("/v1/ar-condicionado").header("Authorization", token()).retrieve().toEntity(MAPA).getBody();
        return ((List<Map<String, Object>>) agora.get("aparelhos")).stream()
                .filter(a -> aparelho.equals(a.get("aparelho"))).findFirst().orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private List<Object> alertasDoAr(String aparelho) {
        var agora = http.get().uri("/v1/ar-condicionado").header("Authorization", token()).retrieve().toEntity(MAPA).getBody();
        return ((List<Map<String, Object>>) agora.get("alertas")).stream()
                .filter(a -> aparelho.equals(a.get("aparelho"))).map(a -> a.get("tipo")).toList();
    }

    @Test
    void desligamentoProgramadoTrocaCancelaEConviveComOLimite() {
        String ar = "climate.prog_pela_tela";
        leituraDoAr(ar, "cool");

        assertThat(programar("limite-ligado", ar, 16)).isEqualTo(204);
        assertThat(programar("desligar-em", ar, 1)).isEqualTo(204);
        LocalDateTime emUmaHora = LocalDateTime.parse((String) arAgora(ar).get("desligaEm"));
        assertThat(programar("desligar-em", ar, 8)).isEqualTo(204);
        assertThat(LocalDateTime.parse((String) arAgora(ar).get("desligaEm"))).isAfter(emUmaHora.plusHours(6));
        assertThat(arAgora(ar)).containsEntry("limiteLigadoHoras", 16);

        assertThat(programar("desligar-em", ar, null)).isEqualTo(204);
        assertThat(arAgora(ar)).containsEntry("desligaEm", null).containsEntry("limiteLigadoHoras", 16);
        assertThat(programar("limite-ligado", ar, null)).isEqualTo(204);
        assertThat(arAgora(ar)).containsEntry("limiteLigadoHoras", null);
        assertThat(programar("desligar-em", ar, 3)).isEqualTo(400);

        leituraDoAr(ar, "off");
        assertThat(programar("desligar-em", ar, 1)).isEqualTo(400);
    }

    @Test
    void arQueNaoDesligouViraAlertaESomeAoDesligar() {
        String ar = "climate.prog_atrasado";
        leituraDoAr(ar, "cool");
        programacoesDoAr.programar(ar, LocalDateTime.now(FUSO_DA_CASA).minusHours(2));

        programacaoDoAr.verificar();

        assertThat(alertasDoAr(ar)).containsExactly("NAO_DESLIGOU");
        assertThat(arAgora(ar)).containsEntry("desligaEm", null);

        leituraDoAr(ar, "off");
        programacaoDoAr.verificar();
        leituraDoAr(ar, "cool");
        assertThat(alertasDoAr(ar)).isEmpty();
    }

    @Test
    void tentativaDaProgramacaoAntigaNaoMexeNaNova() {
        String ar = "climate.prog_trocado";
        LocalDateTime antiga = LocalDateTime.of(2099, 1, 1, 10, 0);
        LocalDateTime nova = antiga.plusHours(1);
        programacoesDoAr.criarTabela();
        programacoesDoAr.programar(ar, antiga);
        Programacao vista = programacaoGravada(ar);
        programacoesDoAr.programar(ar, nova);

        assertThat(programacoesDoAr.confirmarTentativa(vista, antiga)).isFalse();
        programacoesDoAr.desistir(vista);
        programacoesDoAr.esquecer(vista);
        assertThat(programacaoGravada(ar)).isEqualTo(new Programacao(ar, nova, null, false, null));

        assertThat(programacoesDoAr.confirmarTentativa(programacaoGravada(ar), nova)).isTrue();
        assertThat(programacoesDoAr.confirmarTentativa(programacaoGravada(ar), nova.plusMinutes(1))).isTrue();
        assertThat(programacaoGravada(ar)).isEqualTo(new Programacao(ar, nova, nova, false, null));
        Programacao cancelada = programacaoGravada(ar);
        programacoesDoAr.programar(ar, null);
        assertThat(programacoesDoAr.confirmarTentativa(cancelada, nova)).isFalse();
        programacoesDoAr.programar(ar, nova);
        programacoesDoAr.confirmarTentativa(cancelada, nova);
        programacoesDoAr.desistir(programacaoGravada(ar));
        assertThat(programacaoGravada(ar)).isEqualTo(new Programacao(ar, nova, nova, true, null));
        programacoesDoAr.programar(ar, antiga);
        assertThat(programacaoGravada(ar)).isEqualTo(new Programacao(ar, antiga, null, false, null));
        programacoesDoAr.esquecer(programacaoGravada(ar));
        assertThat(programacaoGravada(ar)).isEqualTo(new Programacao(ar, null, null, false, null));
    }

    private Programacao programacaoGravada(String ar) {
        return programacoesDoAr.todas().stream().filter(p -> p.aparelho().equals(ar)).findFirst().orElseThrow();
    }

    @Test
    void arCondicionadoGravadoPelaIntegracaoApareceParaOAdmin() {
        var envio = Map.of("aparelhos", List.of(
                Map.of("aparelho", "climate.e2e_quarto", "nome", "Quarto", "modo", "cool", "ajustado", 23, "ambiente", 25.0, "filtro", 8, "potencia", 1200),
                Map.of("aparelho", "climate.e2e_sala", "nome", "Sala", "modo", "off", "ajustado", 24, "ambiente", 27.0),
                Map.of("aparelho", "climate.e2e_sem_nome", "modo", "off")));
        var gravou = http.post().uri("/v1/ar-condicionado").header("X-API-KEY", chave())
                .contentType(MediaType.APPLICATION_JSON).body(envio).retrieve().toBodilessEntity();
        assertThat(gravou.getStatusCode().value()).isEqualTo(204);

        String token = token();
        var agora = http.get().uri("/v1/ar-condicionado").header("Authorization", token).retrieve().toEntity(MAPA);
        assertThat(agora.getStatusCode().value()).isEqualTo(200);
        @SuppressWarnings("unchecked") var aparelhos = (List<Map<String, Object>>) agora.getBody().get("aparelhos");
        assertThat(aparelhos).filteredOn(a -> "climate.e2e_quarto".equals(a.get("aparelho"))).singleElement()
                .satisfies(a -> assertThat(a).containsEntry("esforco", "MAXIMO").containsEntry("ligado", true)
                        .containsEntry("potencia", 1200.0).containsEntry("kwhHoje", 0.02));

        var dia = http.get().uri("/v1/ar-condicionado/dia").header("Authorization", token).retrieve().toEntity(MAPA);
        assertThat((List<?>) dia.getBody().get("aparelhos")).hasSizeGreaterThanOrEqualTo(2);

        var dias = http.get().uri("/v1/ar-condicionado/dias").header("Authorization", token).retrieve().toEntity(LISTA);
        assertThat(dias.getBody()).filteredOn(d -> "climate.e2e_quarto".equals(d.get("aparelho"))).singleElement()
                .satisfies(d -> assertThat(((Number) d.get("minutosNoMaximo")).longValue()).isGreaterThanOrEqualTo(1))
                .satisfies(d -> assertThat(((Number) d.get("kwh")).doubleValue()).isGreaterThan(0));
        assertThat(dias.getBody()).filteredOn(d -> "climate.e2e_sem_nome".equals(d.get("aparelho"))).singleElement()
                .satisfies(d -> assertThat(d).containsEntry("nome", "climate.e2e_sem_nome"));

        var horas = http.get().uri("/v1/ar-condicionado/horas").header("Authorization", token).retrieve().toEntity(LISTA);
        assertThat(horas.getBody()).filteredOn(h -> "climate.e2e_sala".equals(h.get("aparelho"))).singleElement()
                .satisfies(h -> assertThat(new java.util.ArrayList<Object>((List<?>) h.get("percentualLigado"))).hasSize(24).contains(0));

        var etiqueta = http.put().uri("/v1/ar-condicionado/potencia-nominal").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("aparelho", "climate.e2e_quarto", "watts", 4000))
                .retrieve().toBodilessEntity();
        assertThat(etiqueta.getStatusCode().value()).isEqualTo(204);
        http.post().uri("/v1/ar-condicionado").header("X-API-KEY", chave()).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("aparelhos", List.of(Map.of("aparelho", "climate.e2e_quarto", "nome", "Quarto", "modo", "cool",
                        "ajustado", 23, "ambiente", 25.0, "potencia", 1200))))
                .retrieve().toBodilessEntity();
        @SuppressWarnings("unchecked") var depois = (List<Map<String, Object>>) http.get().uri("/v1/ar-condicionado")
                .header("Authorization", token).retrieve().toEntity(MAPA).getBody().get("aparelhos");
        assertThat(depois).filteredOn(a -> "climate.e2e_quarto".equals(a.get("aparelho"))).singleElement()
                .satisfies(a -> assertThat(a).containsEntry("esforco", "BAIXO").containsEntry("potenciaNominal", 4000.0)
                        .containsEntry("referencia", 4000.0));

        var invalido = http.post().uri("/v1/ar-condicionado").header("X-API-KEY", chave()).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("aparelhos", List.of(Map.of("aparelho", "climate.x", "modo", "turbo")))).retrieve().toBodilessEntity();
        assertThat(invalido.getStatusCode().value()).isEqualTo(400);
    }

    @Test
    void chaveDeIntegracaoNaoLeAVentilacaoEEstadoInvalidoERecusado() {
        assertThat(http.get().uri("/v1/servidor/ventilacao").header("X-API-KEY", chave()).retrieve()
                .toBodilessEntity().getStatusCode().value()).isEqualTo(403);
        var invalida = http.post().uri("/v1/servidor/ventilacao").header("X-API-KEY", chave())
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("tomada", "talvez")).retrieve().toBodilessEntity();
        assertThat(invalida.getStatusCode().value()).isEqualTo(400);
    }

    @Test
    void trocarOEmailParaODeOutraPessoaDa400ENaoMudaNada() {
        String token = token();
        String sufixo = String.valueOf(System.nanoTime());
        String emailDaAna = "ana-" + sufixo + "@e2e.local";
        Number ana = (Number) criarPessoa(token, "Ana E2E", emailDaAna).get("id");
        Number bruno = (Number) criarPessoa(token, "Bruno E2E", "bruno-" + sufixo + "@e2e.local").get("id");

        var r = http.put().uri("/v1/pessoas/" + bruno).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("nome", "Bruno E2E", "email", " " + emailDaAna.toUpperCase() + " "))
                .retrieve().toEntity(MAPA);

        assertThat(r.getStatusCode().value()).isEqualTo(400);
        assertThat(r.getBody()).containsEntry("mensagem", "Já existe uma pessoa com este e-mail.");
        var pessoas = http.get().uri("/v1/pessoas").header("Authorization", token).retrieve().body(LISTA);
        assertThat(pessoas).filteredOn(p -> ((Number) p.get("id")).longValue() == bruno.longValue())
                .singleElement().satisfies(p -> assertThat(p.get("email")).isEqualTo("bruno-" + sufixo + "@e2e.local"));

        for (Number id : List.of(ana, bruno)) {
            assertThat(http.delete().uri("/v1/pessoas/" + id).header("Authorization", token).retrieve()
                    .toBodilessEntity().getStatusCode().value()).isEqualTo(204);
        }
    }

    @Test
    void carroCadastradoComAFipeAlteradoEExcluidoMantendoOHistorico() {
        String token = token();
        var criado = http.post().uri("/v1/veiculos").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("apelido", "Carro E2E", "codigoFipe", "999001-1", "anoModelo", "2019-1",
                        "ficha", Map.of("placa", "abc-1d23", "potenciaCv", 116, "consumoCidade", 10.4)))
                .retrieve().toEntity(MAPA);
        assertThat(criado.getStatusCode().value()).isEqualTo(201);
        String id = (String) criado.getBody().get("id");
        assertThat(criado.getBody()).containsEntry("marca", "MARCA FIPE E2E").containsEntry("ano", 2019)
                .containsEntry("valorAtual", 48900.0).containsEntry("mesReferencia", "11/2026");
        assertThat(mapa(criado.getBody(), "ficha")).containsEntry("placa", "ABC1D23").containsEntry("consumoCidade", 10.4);

        var repetido = http.post().uri("/v1/veiculos").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("apelido", "Outro", "codigoFipe", "999001-1", "anoModelo", "2019-1"))
                .retrieve().toBodilessEntity();
        assertThat(repetido.getStatusCode().value()).isEqualTo(400);

        var lista = http.get().uri("/v1/veiculos").header("Authorization", token).retrieve().toEntity(LISTA);
        assertThat(lista.getBody()).filteredOn(v -> id.equals(v.get("id"))).singleElement()
                .satisfies(v -> assertThat((List<?>) v.get("historico")).hasSize(1));

        var alterado = http.put().uri("/v1/veiculos/{id}", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("apelido", "Carro E2E azul", "codigoFipe", "999001-1", "anoModelo", "2019-1",
                        "ficha", Map.of("cor", "Azul")))
                .retrieve().toEntity(MAPA);
        assertThat(alterado.getStatusCode().value()).isEqualTo(200);
        assertThat(alterado.getBody()).containsEntry("apelido", "Carro E2E azul");
        assertThat(mapa(alterado.getBody(), "ficha")).containsEntry("cor", "Azul").containsEntry("placa", null);

        var outroAno = http.put().uri("/v1/veiculos/{id}", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("apelido", "Carro E2E azul", "codigoFipe", "999001-1", "anoModelo", "2020-1"))
                .retrieve().toEntity(MAPA);
        assertThat(outroAno.getStatusCode().value()).isEqualTo(200);
        assertThat(outroAno.getBody()).containsEntry("ano", 2020).containsEntry("valorAtual", 52300.0);
        assertThat((List<?>) outroAno.getBody().get("historico")).hasSize(1);

        assertThat(http.delete().uri("/v1/veiculos/{id}", id).header("Authorization", token).retrieve()
                .toBodilessEntity().getStatusCode().value()).isEqualTo(204);
        assertThat(http.get().uri("/v1/veiculos").header("Authorization", token).retrieve().toEntity(LISTA).getBody())
                .noneMatch(v -> id.equals(v.get("id")));
    }

    private Map<String, Object> carroDaLista(String token, String id) {
        return http.get().uri("/v1/veiculos").header("Authorization", token).retrieve().body(LISTA).stream()
                .filter(v -> id.equals(v.get("id"))).findFirst().orElseThrow();
    }

    private int enviarAoCarro(String token, String caminho, Map<String, Object> corpo) {
        return http.post().uri("/v1/veiculos/" + caminho).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(corpo).exchange((req, res) -> res.getStatusCode().value());
    }

    private int apagarDoCarro(String token, String caminho) {
        return http.delete().uri("/v1/veiculos/" + caminho).header("Authorization", token)
                .exchange((req, res) -> res.getStatusCode().value());
    }

    @Test
    void osAlertasDaQuilometragemFicamNaLimpezaESaemQuandoSaoLiberados() {
        Long pessoa = jdbc.queryForObject("SELECT min(id) FROM pessoa", Long.class);
        for (var alerta : Map.of("cuidado:e2e:km:50000", 61, "cuidado:e2e:km:50000:passou", 61,
                "cuidado:e2e:2026-01-01:30", 61, "cuidado:e2e:2026-01-01:7", 59).entrySet()) {
            jdbc.update("INSERT INTO agenda_alerta_enviado (pessoa_id, chave, enviado_em) VALUES (?, ?, now() - make_interval(days => ?))",
                    pessoa, alerta.getKey(), alerta.getValue());
        }

        alertasDaAgenda.limparAntigos();

        assertThat(jdbc.queryForList("SELECT chave FROM agenda_alerta_enviado WHERE chave LIKE 'cuidado:e2e:%'", String.class))
                .containsExactlyInAnyOrder("cuidado:e2e:km:50000", "cuidado:e2e:km:50000:passou", "cuidado:e2e:2026-01-01:7");

        alertasEnviados.deleteAllById(List.of(new AlertaEnviado.Id(pessoa, "cuidado:e2e:km:50000:passou"),
                new AlertaEnviado.Id(pessoa, "cuidado:e2e:km:nunca-enviado")));

        assertThat(jdbc.queryForList("SELECT chave FROM agenda_alerta_enviado WHERE chave LIKE 'cuidado:e2e:%'", String.class))
                .containsExactlyInAnyOrder("cuidado:e2e:km:50000", "cuidado:e2e:2026-01-01:7");
        jdbc.update("DELETE FROM agenda_alerta_enviado WHERE chave LIKE 'cuidado:e2e:%'");
    }

    private List<Map<String, Object>> feitosDe(String token, String carro, String titulo) {
        return ((List<Map<String, Object>>) carroDaLista(token, carro).get("cuidados")).stream()
                .filter(c -> titulo.equals(c.get("titulo")))
                .flatMap(c -> ((List<Map<String, Object>>) c.get("feitos")).stream()).toList();
    }

    @Test
    void cuidadosEQuilometragemAcompanhamOCarroESaemComEle() {
        String token = token();
        LocalDate hoje = LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo"));
        LocalDate vence = hoje.plusDays(18);
        var criado = http.post().uri("/v1/veiculos").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("apelido", "Carro cuidado", "codigoFipe", "999001-1", "anoModelo", "2019-1",
                        "ficha", Map.of("quilometragem", 45000, "manualUrl", "https://exemplo.test/manual.pdf")))
                .retrieve().body(MAPA);
        String id = (String) criado.get("id");
        assertThat(mapa(criado, "ficha")).containsEntry("manualUrl", "https://exemplo.test/manual.pdf");
        assertThat(mapa(criado, "quilometragem")).containsEntry("km", 45000).containsEntry("data", hoje.toString())
                .containsEntry("kmPorMes", null);

        assertThat(enviarAoCarro(token, id + "/cuidados", Map.of("tipo", "IPVA", "proximaData", vence.toString()))).isEqualTo(204);
        assertThat(enviarAoCarro(token, id + "/cuidados", Map.of("tipo", "REVISAO", "proximaKm", 45800))).isEqualTo(204);
        assertThat(enviarAoCarro(token, id + "/cuidados", Map.of("tipo", "IPVA", "proximaKm", 45800))).isEqualTo(400);

        var cuidados = (List<Map<String, Object>>) carroDaLista(token, id).get("cuidados");
        assertThat(cuidados).extracting(c -> c.get("titulo")).containsExactly("IPVA", "Revisão");
        assertThat(cuidados).allSatisfy(c -> assertThat(c).containsEntry("situacao", "PROXIMO"));
        assertThat(http.get().uri("/v1/agenda?de=" + vence + "&ate=" + vence).header("Authorization", token).retrieve().body(LISTA))
                .filteredOn(i -> "CUIDADO".equals(i.get("tipo"))).singleElement()
                .satisfies(i -> assertThat(i).containsEntry("titulo", "IPVA · Carro cuidado").containsEntry("link", "/carros"));

        String ipva = id + "/cuidados/" + cuidados.getFirst().get("id");
        assertThat(http.put().uri("/v1/veiculos/" + ipva).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("tipo", "OUTRO", "nome", "Pneus", "proximaData", hoje.minusDays(1).toString()))
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);
        assertThat((List<Map<String, Object>>) carroDaLista(token, id).get("cuidados")).first()
                .satisfies(c -> assertThat(c).containsEntry("titulo", "Pneus").containsEntry("situacao", "VENCIDO"));
        assertThat(enviarAoCarro(token, ipva + "/feito", Map.of("proximaData", hoje.plusYears(1).toString()))).isEqualTo(204);
        assertThat((List<Map<String, Object>>) carroDaLista(token, id).get("cuidados"))
                .filteredOn(c -> "Pneus".equals(c.get("titulo"))).singleElement()
                .satisfies(c -> assertThat(c).containsEntry("feitoEm", hoje.toString()).containsEntry("situacao", "EM_DIA"));
        assertThat(enviarAoCarro(token, ipva + "/feitos", Map.of("data", hoje.minusYears(1).toString(), "valor", 900.5))).isEqualTo(204);
        assertThat(enviarAoCarro(token, ipva + "/feitos", Map.of("data", hoje.plusDays(1).toString()))).isEqualTo(400);
        var feitos = feitosDe(token, id, "Pneus");
        assertThat(feitos).extracting(f -> f.get("data")).containsExactly(hoje.toString(), hoje.minusYears(1).toString());
        assertThat(feitos).extracting(f -> f.get("valor")).containsExactly(null, 900.5);
        String deHoje = ipva + "/feitos/" + feitos.getFirst().get("id");
        assertThat(http.put().uri("/v1/veiculos/" + deHoje).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("data", hoje.minusDays(3).toString(), "valor", 1250.0))
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);
        assertThat(feitosDe(token, id, "Pneus")).first()
                .satisfies(f -> assertThat(f).containsEntry("data", hoje.minusDays(3).toString()).containsEntry("valor", 1250.0));
        assertThat(apagarDoCarro(token, deHoje)).isEqualTo(204);
        assertThat(apagarDoCarro(token, deHoje)).isEqualTo(404);
        assertThat(feitosDe(token, id, "Pneus")).hasSize(1);
        assertThat(apagarDoCarro(token, ipva)).isEqualTo(204);
        assertThat(apagarDoCarro(token, ipva)).isEqualTo(404);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM monitoramento.veiculo_cuidado_feito WHERE cuidado_id = ?::uuid",
                Integer.class, ipva.substring(ipva.lastIndexOf('/') + 1))).isZero();

        assertThat(enviarAoCarro(token, id + "/quilometragens", Map.of("km", 44999))).isEqualTo(400);
        assertThat(enviarAoCarro(token, id + "/quilometragens", Map.of("km", 45100))).isEqualTo(204);
        var ultima = mapa(carroDaLista(token, id), "quilometragem");
        assertThat(ultima).containsEntry("km", 45100);
        assertThat(mapa(carroDaLista(token, id), "ficha")).containsEntry("quilometragem", 45100);
        assertThat(apagarDoCarro(token, id + "/quilometragens/" + ultima.get("id"))).isEqualTo(204);
        assertThat(mapa(carroDaLista(token, id), "quilometragem")).containsEntry("km", 45000);

        assertThat(apagarDoCarro(token, id)).isEqualTo(204);
        assertThat(http.get().uri("/v1/veiculos").header("Authorization", token).retrieve().body(LISTA))
                .noneMatch(v -> id.equals(v.get("id")));
        assertThat(enviarAoCarro(token, id + "/quilometragens", Map.of("km", 46000))).isEqualTo(404);
    }

    @Test
    void geracaoSolarVemDoHistoricoDoHomeAssistant() {
        String token = token();

        var dia = http.get().uri("/v1/geracao-solar?data=2026-01-10").header("Authorization", token).retrieve().toEntity(MAPA);
        assertThat(dia.getStatusCode().value()).isEqualTo(200);
        assertThat(dia.getBody()).containsEntry("geracao", 21.4);
        assertThat((List<Map<String, Object>>) dia.getBody().get("valores")).extracting(v -> v.get("valor"))
                .containsExactly(1500.0, 3200.0);

        var mes = http.get().uri("/v1/geracao-solar/2026/1").header("Authorization", token).retrieve().toEntity(MAPA);
        assertThat(mes.getStatusCode().value()).isEqualTo(200);
        assertThat((List<Map<String, Object>>) mes.getBody().get("valores")).extracting(v -> v.get("valor"))
                .containsExactly(12.3, 21.4);

        var ano = http.get().uri("/v1/geracao-solar/2026").header("Authorization", token).retrieve().toEntity(LISTA);
        assertThat(ano.getStatusCode().value()).isEqualTo(200);
        assertThat(ano.getBody()).extracting(m -> m.get("month")).containsExactly("JANUARY", "FEBRUARY");
        assertThat((Double) ano.getBody().getFirst().get("value")).isCloseTo(33.7, org.assertj.core.data.Offset.offset(1e-9));

        var gravar = http.post().uri("/v1/geracao-solar").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("gerado", 1.0)).exchange((req, res) -> res.getStatusCode().value());
        assertThat(gravar).isEqualTo(405);
    }

    @Test
    void relatorioAnualImportadoApareceNaGeracaoDoAno() {
        String token = token();
        var relatorio = new java.util.HashMap<String, String>(Map.of("ano", "2019", "2", "110.50"));
        for (int mes : new int[]{1, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12}) relatorio.put(String.valueOf(mes), (90 + 10 * mes) + ".00");

        for (int vez = 0; vez < 2; vez++) {
            var importar = http.post().uri("/v1/geracao-solar/relatorio-anual").header("Authorization", token)
                    .contentType(MediaType.APPLICATION_JSON).body(relatorio).retrieve().toEntity(LISTA);
            assertThat(importar.getStatusCode().value()).isEqualTo(200);
            assertThat(importar.getBody()).hasSize(12);
        }

        var ano = http.get().uri("/v1/geracao-solar/2019").header("Authorization", token).retrieve().toEntity(LISTA);
        assertThat(ano.getStatusCode().value()).isEqualTo(200);
        assertThat(ano.getBody()).hasSize(12);
        assertThat(ano.getBody().get(1)).containsEntry("month", "FEBRUARY").containsEntry("value", 110.5);
    }

    @Test
    void rendaGravaAtualizaEApagaPelaChaveDePessoaEMes() {
        String token = token();
        Object pessoaId = criarPessoa(token, "E2E RENDA", "renda@e2e.local").get("id");

        assertThat(rendaPut(token, pessoaId, "2031/3", "5000.00")).containsEntry("valor", 5000.0);
        assertThat(rendaPut(token, pessoaId, "2031/3", "6000.00")).containsEntry("valor", 6000.0);
        assertThat(rendaGet(token, pessoaId, "2031/5")).containsEntry("valor", 6000.0)
                .containsEntry("origem", "2031-03").containsEntry("herdada", true);
        assertThat(rendaPut(token, pessoaId, "2031/3", "0")).containsEntry("valor", null);
        assertThat(rendaGet(token, pessoaId, "2031/5")).containsEntry("valor", null).containsEntry("herdada", false);
    }

    private Map<String, Object> rendaPut(String token, Object pessoaId, String mes, String valor) {
        return http.put().uri("/v1/rendas/" + mes + "?pessoaId=" + pessoaId).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("valor", valor)).retrieve().body(MAPA);
    }

    private Map<String, Object> rendaGet(String token, Object pessoaId, String mes) {
        return http.get().uri("/v1/rendas/" + mes + "?pessoaId=" + pessoaId).header("Authorization", token)
                .retrieve().body(MAPA);
    }

    @Test
    void faturaMarcadaEmFinancasApareceEmCartoes() {
        String token = token();
        Object pessoaId = criarPessoa(token, "E2E FATURA", "fatura@e2e.local").get("id");
        var cartao = http.post().uri("/v1/cartoes").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nome", "E2E CARTAO SEM DIA")).retrieve().toEntity(MAPA);
        String id = (String) cartao.getBody().get("id");
        http.post().uri("/v1/compras").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nomeProduto", "Marcada em finanças E2E", "valorProduto", 200, "dataCompra", "2031-01-15",
                        "numeroParcelas", 2, "nomePessoaCompra", "E2E FATURA", "tipoLancamentoId", id,
                        "categoriaId", "00000000-0000-0000-0000-0000000000a1"))
                .retrieve().toBodilessEntity();

        var marcada = http.put().uri("/v1/faturas/2031/2/cartoes/{id}", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("paga", true, "dataPagamento", "2031-02-10"))
                .retrieve().body(MAPA);
        assertThat(marcada).containsEntry("paga", true).containsEntry("dataPagamento", "2031-02-10");

        var emCartoes = http.get().uri("/v1/cartoes/{id}/faturas", id).header("Authorization", token).retrieve().body(LISTA);
        assertThat(emCartoes).extracting(f -> f.get("mes") + ":" + f.get("paga")).containsExactly("3:false", "2:true");
        assertThat(faturasDe(token, pessoaId)).extracting(f -> f.get("competencia") + ":" + f.get("paga"))
                .containsExactly("2031-02:true", "2031-03:false");
        assertThat(faturasDe(token, pessoaId)).allSatisfy(f -> {
            assertThat(f).containsEntry("cartao", "E2E CARTAO SEM DIA").containsEntry("vencimento", null);
            assertThat(((Number) f.get("total")).doubleValue()).isEqualTo(100.0);
        });

        http.put().uri("/v1/cartoes/{id}/faturas/2031/2", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("paga", false)).retrieve().toBodilessEntity();
        assertThat(faturasDe(token, pessoaId)).allSatisfy(f -> assertThat(f).containsEntry("paga", false));
    }

    private List<Map<String, Object>> faturasDe(String token, Object pessoaId) {
        return http.get().uri("/v1/faturas?de=2031-01&ate=2031-12&pessoaId=" + pessoaId).header("Authorization", token)
                .retrieve().body(LISTA);
    }

    @Test
    void usuarioComumMarcaSoAFaturaDoCartaoEmQueTemParcelaNoMes() {
        String admin = token();
        criarPessoa(admin, "E2E COMUM", "comum@e2e.local", "senha-e2e-comum");
        criarPessoa(admin, "E2E OUTRA", "outra@e2e.local");
        String comum = token("comum@e2e.local", "senha-e2e-comum");
        String dela = cartaoComCompraDe(admin, "E2E COMUM CARTAO", "E2E COMUM");
        String deOutra = cartaoComCompraDe(admin, "E2E OUTRA CARTAO", "E2E OUTRA");

        assertThat(statusAoMarcarFatura(comum, dela, 2)).as("com parcela no mês").isEqualTo(200);
        assertThat(statusAoMarcarFatura(comum, deOutra, 2)).as("cartão só com parcela de outra pessoa").isEqualTo(404);
        assertThat(pagamentos(deOutra)).isEmpty();
    }

    @Test
    void usuarioComumNaoMarcaFaturaDoMesVizinhoAoDaParcela() {
        String admin = token();
        criarPessoa(admin, "E2E LIMITE", "limite@e2e.local", "senha-e2e-limite");
        String comum = token("limite@e2e.local", "senha-e2e-limite");
        String cartao = cartaoComCompraDe(admin, "E2E LIMITE CARTAO", "E2E LIMITE");

        moverParcelasDoCartaoPara(cartao, "2031-04-01");
        assertThat(statusAoMarcarFatura(comum, cartao, 3)).as("março, parcela em 01/04").isEqualTo(404);
        assertThat(statusAoMarcarFatura(comum, cartao, 4)).as("abril, parcela em 01/04").isEqualTo(200);

        moverParcelasDoCartaoPara(cartao, "2031-04-30");
        assertThat(statusAoMarcarFatura(comum, cartao, 4)).as("abril, parcela em 30/04").isEqualTo(200);
        assertThat(statusAoMarcarFatura(comum, cartao, 5)).as("maio, parcela em 30/04").isEqualTo(404);
    }

    private int statusAoMarcarFatura(String token, String cartaoId, int mes) {
        return http.put().uri("/v1/faturas/2031/{mes}/cartoes/{id}", mes, cartaoId).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("paga", true))
                .retrieve().toBodilessEntity().getStatusCode().value();
    }

    private void moverParcelasDoCartaoPara(String cartaoId, String data) {
        int movidas = jdbc.update("UPDATE compra_parcela SET data = ?::date WHERE compra_id IN (SELECT id FROM compra WHERE cartao_id = ?::uuid)",
                data, cartaoId);
        assertThat(movidas).isEqualTo(1);
    }

    @Test
    void migrationMarcaOsCartoesDaPessoaNoMes() {
        String token = token();
        Object ana = criarPessoa(token, "E2E MIGRA UM", "migra1@e2e.local").get("id");
        Object beto = criarPessoa(token, "E2E MIGRA DOIS", "migra2@e2e.local").get("id");
        criarPessoa(token, "E2E MIGRA TRES", "migra3@e2e.local");
        String dividido = cartaoComCompraDe(token, "E2E MIGRA DIVIDIDO", "E2E MIGRA UM", "E2E MIGRA DOIS");
        String jaMarcado = cartaoComCompraDe(token, "E2E MIGRA MARCADO", "E2E MIGRA UM");
        String deOutraPessoa = cartaoComCompraDe(token, "E2E MIGRA FORA", "E2E MIGRA TRES");

        transacao.executeWithoutResult(t -> {
            t.setRollbackOnly();
            jdbc.update("INSERT INTO fatura_paga (pessoa_id, competencia, data_pagamento) VALUES (?, '2031-02-01', '2031-02-12'), (?, '2031-02-01', '2031-02-09')", ana, beto);
            jdbc.update("INSERT INTO cartao_fatura_paga (cartao_id, competencia, data_pagamento) VALUES (?::uuid, '2031-02-01', '2031-02-20')", jaMarcado);

            aplicarFaturaPagaPorCartao();
            aplicarFaturaPagaPorCartao();

            assertThat(pagamentos(dividido)).containsExactly("2031-02-01 2031-02-09");
            assertThat(pagamentos(jaMarcado)).containsExactly("2031-02-01 2031-02-20");
            assertThat(pagamentos(deOutraPessoa)).isEmpty();
        });
    }

    private void aplicarFaturaPagaPorCartao() {
        try {
            jdbc.execute(Files.readString(Path.of("src/main/resources/db/migration/V34__fatura_paga_por_cartao.sql")));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private List<String> pagamentos(String cartaoId) {
        return jdbc.queryForList("SELECT competencia || ' ' || data_pagamento FROM cartao_fatura_paga WHERE cartao_id = ?::uuid",
                String.class, cartaoId);
    }

    private String cartaoComCompraDe(String token, String nome, String... pessoas) {
        String id = (String) http.post().uri("/v1/cartoes").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nome", nome)).retrieve().body(MAPA).get("id");
        for (String pessoa : pessoas) {
            var compra = http.post().uri("/v1/compras").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("nomeProduto", "Migração E2E", "valorProduto", 20, "dataCompra", "2031-01-15",
                            "numeroParcelas", 1, "nomePessoaCompra", pessoa, "tipoLancamentoId", id,
                            "categoriaId", "00000000-0000-0000-0000-0000000000a1"))
                    .retrieve().toBodilessEntity();
            assertThat(compra.getStatusCode().is2xxSuccessful()).isTrue();
        }
        return id;
    }

    @Test
    void compraDepoisDoFechamentoCaiNaFaturaDeDoisMesesDepois() {
        String token = token();
        Object pessoaId = criarPessoa(token, "E2E FECHAMENTO", "fechamento@e2e.local").get("id");
        String cartao = criarCartao(token, cartaoComDias("E2E FECHA 25", 25, 5));

        lancarCompra(token, compraEm("2034-03-24", "E2E FECHAMENTO", cartao));
        lancarCompra(token, compraEm("2034-03-27", "E2E FECHAMENTO", cartao));

        var faturas = http.get().uri("/v1/faturas?de=2034-01&ate=2034-12&pessoaId=" + pessoaId).header("Authorization", token)
                .retrieve().body(LISTA);
        assertThat(faturas).extracting(f -> f.get("competencia") + " " + f.get("vencimento"))
                .containsExactly("2034-04 2034-04-05", "2034-05 2034-05-05");
    }

    @Test
    void editarONomeDeCompraAntigaNaoMudaAFaturaQuandoOCartaoGanhaFechamento() {
        String token = token();
        criarPessoa(token, "E2E ANTIGA", "antiga@e2e.local");
        String cartao = criarCartao(token, Map.of("nome", "E2E GANHA FECHAMENTO"));
        lancarCompra(token, compraEm("2034-03-27", "E2E ANTIGA", cartao));
        http.put().uri("/v1/cartoes/{id}", cartao).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(cartaoComDias("E2E GANHA FECHAMENTO", 25, 5)).retrieve().toBodilessEntity();
        Object id = comprasDe(token, "E2E ANTIGA").getFirst().get("id");

        Map<String, Object> renomeada = new HashMap<>(compraEm("2034-03-27", "E2E ANTIGA", cartao));
        renomeada.put("nomeProduto", "Nome corrigido E2E");
        assertThat(http.put().uri("/v1/compras/{id}", id).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(renomeada).retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(200);

        assertThat(comprasDe(token, "E2E ANTIGA")).singleElement().satisfies(c -> assertThat(c)
                .containsEntry("nomeProduto", "NOME CORRIGIDO E2E").containsEntry("primeiraFatura", "2034-04"));
        assertThat(datasDasParcelas(cartao)).containsExactly("2034-04-27");
    }

    @Test
    void usuarioComumRecebeOsDiasDoCartaoNosTiposDeLancamento() {
        String admin = token();
        criarPessoa(admin, "E2E DIAS", "dias@e2e.local", "senha-e2e-dias");
        String cartao = criarCartao(admin, cartaoComDias("E2E DIAS CARTAO", 25, 5));
        String comum = token("dias@e2e.local", "senha-e2e-dias");

        assertThat(filtro(comum, "/v1/filtros/tipos-lancamento")).contains(
                Map.of("codigo", cartao, "descricao", "E2E DIAS CARTAO", "diaFechamento", 25, "diaVencimento", 5));
        assertThat(http.get().uri("/v1/cartoes").header("Authorization", comum).retrieve().toBodilessEntity()
                .getStatusCode().value()).isEqualTo(403);
    }

    @Test
    void migrationGuardaAFaturaDaPrimeiraParcelaSemMexerNasParcelas() {
        String token = token();
        criarPessoa(token, "E2E MIGRA FATURA", "migrafatura@e2e.local");
        String noMesSeguinte = criarCartao(token, Map.of("nome", "E2E MIGRA SEGUINTE"));
        String foraDoPadrao = criarCartao(token, Map.of("nome", "E2E MIGRA AJUSTADA"));
        String jaPreenchida = criarCartao(token, Map.of("nome", "E2E MIGRA PRONTA"));
        for (String cartao : List.of(noMesSeguinte, foraDoPadrao, jaPreenchida))
            lancarCompra(token, compraEm("2034-03-27", "E2E MIGRA FATURA", cartao));

        transacao.executeWithoutResult(t -> {
            t.setRollbackOnly();
            jdbc.update("UPDATE compra SET primeira_fatura = NULL WHERE cartao_id IN (?::uuid, ?::uuid)", noMesSeguinte, foraDoPadrao);
            jdbc.update("UPDATE compra SET primeira_fatura = '2034-05-01' WHERE cartao_id = ?::uuid", jaPreenchida);
            moverParcelasDoCartaoPara(foraDoPadrao, "2034-07-31");

            preencherPrimeiraFatura();
            preencherPrimeiraFatura();

            assertThat(primeiraFatura(noMesSeguinte)).isEqualTo("2034-04-01");
            assertThat(primeiraFatura(foraDoPadrao)).isEqualTo("2034-07-01");
            assertThat(primeiraFatura(jaPreenchida)).isEqualTo("2034-05-01");
            assertThat(datasDasParcelas(noMesSeguinte)).containsExactly("2034-04-27");
            assertThat(datasDasParcelas(foraDoPadrao)).containsExactly("2034-07-31");
        });
    }

    private void preencherPrimeiraFatura() {
        try {
            String script = Files.readString(Path.of("src/main/resources/db/migration/V35__fatura_pelo_fechamento.sql"));
            jdbc.execute(script.substring(script.indexOf("UPDATE public.compra")));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String primeiraFatura(String cartaoId) {
        return jdbc.queryForObject("SELECT primeira_fatura::text FROM compra WHERE cartao_id = ?::uuid", String.class, cartaoId);
    }

    private List<String> datasDasParcelas(String cartaoId) {
        return jdbc.queryForList("SELECT cp.data::text FROM compra_parcela cp JOIN compra c ON c.id = cp.compra_id WHERE c.cartao_id = ?::uuid ORDER BY cp.numero",
                String.class, cartaoId);
    }

    private String criarCartao(String token, Map<String, Object> dados) {
        return (String) http.post().uri("/v1/cartoes").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(dados).retrieve().body(MAPA).get("id");
    }

    private static Map<String, Object> cartaoComDias(String nome, int fechamento, int vencimento) {
        return Map.of("nome", nome, "diaFechamento", fechamento, "diaVencimento", vencimento);
    }

    private static Map<String, Object> compraEm(String data, String pessoa, String cartaoId) {
        return Map.of("nomeProduto", "Fatura E2E", "valorProduto", 20, "dataCompra", data, "numeroParcelas", 1,
                "nomePessoaCompra", pessoa, "tipoLancamentoId", cartaoId, "categoriaId", "00000000-0000-0000-0000-0000000000a1");
    }

    private void lancarCompra(String token, Map<String, Object> compra) {
        assertThat(http.post().uri("/v1/compras").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(compra).retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(201);
    }

    private List<Map<String, Object>> comprasDe(String token, String pessoa) {
        return http.get().uri("/v1/compras?pessoa=" + pessoa).header("Authorization", token).retrieve().body(LISTA);
    }

    @Test
    void classificaELimpaOGrupoDaCategoria() {
        String token = token();
        String id = novaCategoria("E2E ORCAMENTO");

        assertThat(grupoDaCategoria(token, id)).isNull();
        assertThat(classificar(token, id, "{\"grupo\":\"ESSENCIAL\"}")).isEqualTo(200);
        assertThat(grupoDaCategoria(token, id)).isEqualTo("ESSENCIAL");
        assertThat(classificar(token, id, "{\"grupo\":null}")).isEqualTo(200);
        assertThat(grupoDaCategoria(token, id)).isNull();
        assertThat(classificar(token, "00000000-0000-0000-0000-00000000dead", "{\"grupo\":\"ESSENCIAL\"}")).isEqualTo(404);
    }

    @Test
    void bancoRecusaGrupoDeOrcamentoDesconhecido() {
        String id = novaCategoria("E2E GRUPO INVALIDO");

        assertThatThrownBy(() -> jdbc.update("UPDATE categorias SET grupo_orcamento = 'LUXO' WHERE id = ?::uuid", id))
                .hasMessageContaining("categorias_grupo_orcamento_valido");
    }

    private String novaCategoria(String nome) {
        return jdbc.queryForObject("INSERT INTO categorias (nome) VALUES (?) RETURNING id::text", String.class, nome);
    }

    private int classificar(String token, String id, String corpo) {
        return http.put().uri("/v1/categorias/" + id + "/grupo").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(corpo).retrieve().toBodilessEntity().getStatusCode().value();
    }

    private Object grupoDaCategoria(String token, String id) {
        return http.get().uri("/v1/categorias").header("Authorization", token).retrieve().body(LISTA).stream()
                .filter(c -> id.equals(c.get("id"))).findFirst().orElseThrow().get("grupo");
    }

    @Test
    void despesasDoAnoSomamAsParcelasDeCadaMes() {
        var r = http.get().uri("/v1/despesas/2031?pessoa=E2E COMPRADOR").header("Authorization", token()).retrieve().toEntity(MAPA);

        assertThat(r.getStatusCode().value()).isEqualTo(200);
        assertThat(r.getBody()).containsEntry("pessoa", "E2E COMPRADOR").containsEntry("ano", "2031");
        var porMes = mapa(r.getBody(), "despesasPorMes");
        var fevereiro = mapa(porMes, "02");
        assertThat(((Number) fevereiro.get("valorMes")).doubleValue()).isEqualTo(150.0);
        assertThat(((Number) fevereiro.get("comprasParceladas")).doubleValue()).isEqualTo(100.0);
        assertThat(((Number) fevereiro.get("gastosNoCartao")).doubleValue()).isEqualTo(50.0);
        assertThat(((Number) mapa(porMes, "04").get("valorMes")).doubleValue()).isEqualTo(100.0);
        assertThat(porMes).doesNotContainKeys("01", "05", "12");
    }

    @Test
    void despesasDeUmAnoSemComprasDao404() {
        assertThat(http.get().uri("/v1/despesas/2040?pessoa=E2E COMPRADOR").header("Authorization", token())
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(404);
    }

    @Test
    void filtrosDasTelasDeCompras() {
        String token = token();

        assertThat(filtro(token, "/v1/filtros/anos")).contains(Map.of("codigo", "2031", "descricao", "2031"));
        assertThat(filtro(token, "/v1/filtros/meses?ano=2031")).containsExactly(
                Map.of("codigo", "02", "descricao", "FEVEREIRO"),
                Map.of("codigo", "03", "descricao", "MARCO"),
                Map.of("codigo", "04", "descricao", "ABRIL"));
        assertThat(filtro(token, "/v1/filtros/pessoas?ano=2031&mes=02"))
                .containsExactly(Map.of("codigo", "E2E COMPRADOR", "descricao", "E2E COMPRADOR"));
        assertThat(filtro(token, "/v1/filtros/cartoes?ano=2031&mes=02&pessoa=E2E COMPRADOR"))
                .containsExactly(Map.of("codigo", "E2E CARTAO", "descricao", "E2E CARTAO"));
        assertThat(filtro(token, "/v1/filtros/categorias"))
                .contains(Map.of("codigo", "00000000-0000-0000-0000-0000000000a1", "descricao", "E2E CATEGORIA"));
        assertThat(filtro(token, "/v1/filtros/tipos-lancamento"))
                .anySatisfy(t -> assertThat(t).containsEntry("codigo", "00000000-0000-0000-0000-0000000000c1")
                        .containsEntry("descricao", "E2E CARTAO").containsEntry("diaFechamento", null).containsKey("diaVencimento"));
    }

    @Test
    void rotaDePassagemCriadaRenomeadaComOHistoricoERemovida() {
        String token = token();
        var nova = http.post().uri("/v1/passagens/rotas").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(rota("E2E ROTA")).retrieve().toEntity(MAPA);
        assertThat(nova.getStatusCode().value()).isEqualTo(201);
        assertThat(nova.getBody()).containsEntry("nome", "E2E ROTA").containsEntry("origem", List.of("FOR"));
        Number id = (Number) nova.getBody().get("id");

        var repetida = http.post().uri("/v1/passagens/rotas").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(rota("e2e rota")).retrieve().toEntity(MAPA);
        assertThat(repetida.getStatusCode().value()).isEqualTo(400);

        var renomeada = http.put().uri("/v1/passagens/rotas/" + id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(rota("E2E ROTA NOVA")).retrieve().toEntity(MAPA);
        assertThat(renomeada.getStatusCode().value()).isEqualTo(200);
        var painel = http.get().uri("/v1/passagens?dias=0").header("Authorization", token).retrieve().toEntity(MAPA);
        assertThat(painel.getStatusCode().value()).isEqualTo(200);
        assertThat((List<Map<String, Object>>) painel.getBody().get("rotas")).extracting(r -> r.get("nome")).contains("E2E ROTA NOVA");
        assertThat((List<Map<String, Object>>) painel.getBody().get("alertas")).extracting(r -> r.get("rota"))
                .contains("E2E ROTA NOVA").doesNotContain("E2E ROTA");

        assertThat(http.delete().uri("/v1/passagens/rotas/" + id + "?historico=true").header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);
        var depois = http.get().uri("/v1/passagens?dias=0").header("Authorization", token).retrieve().toEntity(MAPA);
        assertThat((List<Map<String, Object>>) depois.getBody().get("rotas")).extracting(r -> r.get("nome")).doesNotContain("E2E ROTA NOVA");
        assertThat((List<Map<String, Object>>) depois.getBody().get("alertas")).extracting(r -> r.get("rota")).doesNotContain("E2E ROTA NOVA");
        assertThat(http.delete().uri("/v1/passagens/rotas/" + id).header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(404);
    }

    private void precoDePassagem(long origemId, String destino, String ida, int preco, int horasAtras) {
        jdbc.update("""
                INSERT INTO passagens.preco (origem_id, rota, origem, destino, ida, preco, cias, escalas, url, consultado_em)
                VALUES (?, 'E2E PRECO', 'FOR', ?, ?::date, ?, 'CIA E2E', 0, 'https://exemplo.test', now() - make_interval(hours => ?))""",
                origemId, destino, ida, preco, horasAtras);
    }

    private Map<String, Object> painelDePassagens(String token, String dias) {
        var painel = http.get().uri("/v1/passagens?dias=" + dias).header("Authorization", token).retrieve().toEntity(MAPA);
        assertThat(painel.getStatusCode().value()).isEqualTo(200);
        return painel.getBody();
    }

    private static List<Map<String, Object>> seriesDe(Map<String, Object> painel, String rota) {
        return ((List<Map<String, Object>>) painel.get("historico")).stream().filter(s -> rota.equals(s.get("rota"))).toList();
    }

    private static Map<String, Object> rotaDe(Map<String, Object> painel, Number id) {
        return ((List<Map<String, Object>>) painel.get("rotas")).stream()
                .filter(r -> ((Number) r.get("id")).longValue() == id.longValue()).findFirst().orElseThrow();
    }

    @Test
    void precoDePassagemSoContaSeForRecenteDaConfiguracaoAtualDaRota() {
        String token = token();
        Number id = (Number) http.post().uri("/v1/passagens/rotas").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(rota("E2E PRECO")).retrieve().toEntity(MAPA).getBody().get("id");
        try {
            for (int i = 0; i < 10; i++) precoDePassagem(9_000 + i, "GRU", "2099-01-10", 1000 + i, 30 + i);
            assertThat(seriesDe(painelDePassagens(token, "30"), "E2E PRECO")).as("antes de a rota existir").isEmpty();

            jdbc.update("UPDATE passagens.rota SET precos_desde = NULL WHERE id = ?", id.longValue());
            precoDePassagem(9_020, "CGH", "2099-01-10", 500, 1);
            precoDePassagem(9_021, "GRU", "2099-01-11", 500, 1);
            precoDePassagem(9_022, "GRU", "2099-01-10", 9000, 24 * 31);
            for (String dias : List.of("30", "0")) {
                assertThat(seriesDe(painelDePassagens(token, dias), "E2E PRECO")).singleElement().satisfies(s -> {
                    assertThat(s).containsEntry("recente", false).containsEntry("media", 1005).containsEntry("buscasDaMedia", 10)
                            .containsEntry("buscas", 11).containsEntry("maximo", 9000);
                    assertThat((Map<String, Object>) s.get("ultimo")).containsEntry("preco", 1000);
                    assertThat((List<?>) s.get("pontos")).hasSizeGreaterThanOrEqualTo("30".equals(dias) ? 10 : 2);
                });
            }

            assertThat(rotaDe(painelDePassagens(token, "7"), id)).containsEntry("primeiraIda", "2099-01-10")
                    .containsEntry("validadeMinutos", 1440)
                    .hasEntrySatisfying("trintaDias", faixa -> assertThat((Map<String, Object>) faixa)
                            .containsEntry("menor", 1000).hasEntrySatisfying("dias", dias -> assertThat((Integer) dias).isBetween(1, 2)));

            precoDePassagem(9_023, "GRU", "2099-01-10", 700, 0);
            assertThat(seriesDe(painelDePassagens(token, "30"), "E2E PRECO")).singleElement()
                    .satisfies(s -> assertThat(s).containsEntry("recente", true));

            assertThat(http.put().uri("/v1/passagens/rotas/" + id).header("Authorization", token)
                    .contentType(MediaType.APPLICATION_JSON).body(rota("E2E PRECO", Map.of("precoAlvo", 800, "quedaPct", 30)))
                    .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(200);
            assertThat(seriesDe(painelDePassagens(token, "30"), "E2E PRECO")).as("mudar o alvo não recomeça").hasSize(1);
            http.put().uri("/v1/passagens/rotas/" + id).header("Authorization", token)
                    .contentType(MediaType.APPLICATION_JSON).body(rota("E2E PRECO", Map.of("adultos", 2))).retrieve().toBodilessEntity();
            assertThat(seriesDe(painelDePassagens(token, "30"), "E2E PRECO")).as("mudar os passageiros recomeça").isEmpty();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM passagens.preco WHERE rota = 'E2E PRECO'", Integer.class))
                    .as("os preços continuam guardados").isEqualTo(14);
        } finally {
            http.delete().uri("/v1/passagens/rotas/" + id + "?historico=true").header("Authorization", token).retrieve().toBodilessEntity();
        }
    }

    @Test
    void faixaDeTrintaDiasSeparaOsDiasNoFusoDaCasa() {
        String token = token();
        Number id = (Number) http.post().uri("/v1/passagens/rotas").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(rota("E2E PRECO")).retrieve().toEntity(MAPA).getBody().get("id");
        try {
            jdbc.update("UPDATE passagens.rota SET precos_desde = NULL WHERE id = ?", id.longValue());
            precoDePassagemNoDia(9_030, 1300, 3, "12:00");
            precoDePassagemNoDia(9_031, 900, 3, "23:30");
            precoDePassagemNoDia(9_032, 1100, 2, "00:30");

            assertThat((Map<String, Object>) rotaDe(painelDePassagens(token, "7"), id).get("trintaDias"))
                    .containsEntry("menor", 900).containsEntry("maior", 1100).containsEntry("media", 1000).containsEntry("dias", 2);
        } finally {
            http.delete().uri("/v1/passagens/rotas/" + id + "?historico=true").header("Authorization", token).retrieve().toBodilessEntity();
        }
    }

    private void precoDePassagemNoDia(long origemId, int preco, int diasAtras, String hora) {
        precoDePassagem(origemId, "GRU", "2099-01-10", preco, 0);
        jdbc.update("""
                UPDATE passagens.preco SET consultado_em =
                    ((now() AT TIME ZONE 'America/Sao_Paulo')::date - ? + ?::time) AT TIME ZONE 'America/Sao_Paulo'
                WHERE origem_id = ? AND rota = 'E2E PRECO'""", diasAtras, hora, origemId);
    }

    @Test
    void rotaVencidaPausaMasSoRetomaComDataFutura() {
        String token = token();
        Number id = (Number) http.post().uri("/v1/passagens/rotas").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(rota("E2E VENCIDA")).retrieve().toEntity(MAPA).getBody().get("id");
        try {
            assertThat(rotaDe(painelDePassagens(token, "30"), id)).containsEntry("vencida", false).containsEntry("ativa", true);
            jdbc.update("UPDATE passagens.rota SET config = jsonb_set(config, '{datas,0,ida}', '\"2020-01-10\"') WHERE id = ?", id.longValue());
            assertThat(definirAtiva(token, id, false).getStatusCode().value()).isEqualTo(200);
            assertThat(rotaDe(painelDePassagens(token, "30"), id)).containsEntry("vencida", true).containsEntry("ativa", false);
            assertThat(jdbc.queryForObject("SELECT ativa FROM passagens.rota WHERE id = ?", Boolean.class, id.longValue())).isFalse();

            var recusada = definirAtiva(token, id, true);
            assertThat(recusada.getStatusCode().value()).isEqualTo(400);
            assertThat(recusada.getBody()).containsEntry("mensagem", "Todas as datas desta rota já passaram: edite as datas");

            http.put().uri("/v1/passagens/rotas/" + id).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                    .body(rota("E2E VENCIDA", Map.of("ativa", false, "datas", List.of(Map.of("ida", "2020-01-10"), Map.of("ida", "2099-01-10")))))
                    .retrieve().toBodilessEntity();
            assertThat(definirAtiva(token, id, true).getStatusCode().value()).isEqualTo(200);
            assertThat(rotaDe(painelDePassagens(token, "30"), id)).containsEntry("vencida", false).containsEntry("ativa", true);
        } finally {
            http.delete().uri("/v1/passagens/rotas/" + id).header("Authorization", token).retrieve().toBodilessEntity();
        }
    }

    private static Map<String, Object> compraDePassagem(String destino, String ida, String volta) {
        Map<String, Object> compra = new HashMap<>(Map.of("origem", "FOR", "destino", destino, "ida", ida, "valorPago", 1234.5));
        compra.put("volta", volta);
        return compra;
    }

    private Optional<Map<String, Object>> compraDe(String token, Object id) {
        return http.get().uri("/v1/passagens/compras").header("Authorization", token).retrieve().toEntity(LISTA).getBody()
                .stream().filter(c -> id.equals(c.get("id"))).findFirst();
    }

    private Optional<Map<String, Object>> viagemNaAgenda(String token, String titulo) {
        return http.get().uri("/v1/agenda?de=2028-02-01&ate=2028-05-31").header("Authorization", token).retrieve()
                .toEntity(LISTA).getBody().stream().filter(i -> titulo.equals(i.get("titulo"))).findFirst();
    }

    @Test
    void compraDePassagemPausaARotaVaiParaAAgendaESobreviveARemocaoDaRota() {
        String token = token();
        Number rotaId = (Number) http.post().uri("/v1/passagens/rotas").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(rota("E2E PRECO")).retrieve().toEntity(MAPA).getBody().get("id");
        jdbc.update("UPDATE passagens.rota SET precos_desde = NULL WHERE id = ?", rotaId.longValue());
        for (int i = 0; i < 10; i++) precoDePassagem(9_100 + i, "GRU", "2099-01-10", 1500, 1 + i);

        var gravada = http.post().uri("/v1/passagens/compras").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("rotaId", rotaId, "naAgenda", true,
                        "compra", compraDePassagem("GRU", "2028-02-28", "2028-03-05"))).retrieve().toEntity(MAPA);
        assertThat(gravada.getStatusCode().value()).isEqualTo(201);
        assertThat(gravada.getBody()).containsEntry("falhouNaAgenda", false);
        Object id = ((Map<String, Object>) gravada.getBody().get("compra")).get("id");
        assertThat(compraDe(token, id)).hasValueSatisfying(c -> assertThat(c).containsEntry("rota", "E2E PRECO")
                .containsEntry("valorPago", 1234.5).containsEntry("mediaDaEpoca", 1500).containsEntry("naMinhaAgenda", true));
        assertThat(rotaDe(painelDePassagens(token, "30"), rotaId)).containsEntry("ativa", false);
        assertThat(viagemNaAgenda(token, "Viagem FOR → GRU")).hasValueSatisfying(
                i -> assertThat(i).containsEntry("data", "2028-02-28").containsEntry("dataFim", "2028-03-05"));

        http.put().uri("/v1/passagens/rotas/" + rotaId).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(rota("E2E ROTA COMPRADA")).retrieve().toBodilessEntity();
        assertThat(compraDe(token, id)).hasValueSatisfying(c -> assertThat(c).containsEntry("rota", "E2E ROTA COMPRADA"));

        var editada = http.put().uri("/v1/passagens/compras/" + id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(compraDePassagem("CGH", "2028-04-10", null)).retrieve().toEntity(MAPA);
        assertThat(editada.getBody()).containsEntry("falhouNaAgenda", false);
        assertThat(viagemNaAgenda(token, "Viagem FOR → GRU")).isEmpty();
        var viagem = viagemNaAgenda(token, "Viagem FOR → CGH").orElseThrow();
        assertThat(viagem).containsEntry("data", "2028-04-10").containsEntry("dataFim", null);

        assertThat(http.delete().uri("/v1/passagens/rotas/" + rotaId + "?historico=true").header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);
        http.delete().uri("/v1/agenda/compromissos/{id}", viagem.get("compromissoId")).header("Authorization", token)
                .retrieve().toBodilessEntity();
        assertThat(compraDe(token, id)).as("sem a rota e sem o compromisso").hasValueSatisfying(c -> assertThat(c)
                .containsEntry("rota", "E2E ROTA COMPRADA").containsEntry("mediaDaEpoca", null).containsEntry("naMinhaAgenda", false));

        assertThat(http.delete().uri("/v1/passagens/compras/" + id + "?tirarDaAgenda=true").header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);
        assertThat(compraDe(token, id)).isEmpty();
    }

    @Test
    void desfazerACompraTiraDaAgendaSoQuandoPedidoENaoRetomaARota() {
        String token = token();
        Number rotaId = (Number) http.post().uri("/v1/passagens/rotas").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(rota("E2E DESFAZER")).retrieve().toEntity(MAPA).getBody().get("id");
        try {
            for (boolean tirar : List.of(true, false)) {
                Object id = ((Map<String, Object>) http.post().uri("/v1/passagens/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).body(Map.of("rotaId", rotaId, "naAgenda", true,
                                "compra", compraDePassagem("REC", "2028-05-10", null)))
                        .retrieve().toEntity(MAPA).getBody().get("compra")).get("id");
                assertThat(viagemNaAgenda(token, "Viagem FOR → REC")).isPresent();
                assertThat(http.delete().uri("/v1/passagens/compras/" + id + "?tirarDaAgenda=" + tirar).header("Authorization", token)
                        .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);
                assertThat(compraDe(token, id)).isEmpty();
                assertThat(viagemNaAgenda(token, "Viagem FOR → REC").isPresent()).isEqualTo(!tirar);
            }
            assertThat(rotaDe(painelDePassagens(token, "30"), rotaId)).containsEntry("ativa", false);
        } finally {
            viagemNaAgenda(token, "Viagem FOR → REC").ifPresent(viagem -> http.delete()
                    .uri("/v1/agenda/compromissos/{id}", viagem.get("compromissoId")).header("Authorization", token)
                    .retrieve().toBodilessEntity());
            http.delete().uri("/v1/passagens/rotas/" + rotaId).header("Authorization", token).retrieve().toBodilessEntity();
        }
    }

    private Object editarCompra(String token, Object id, Map<String, Object> compra) {
        return http.put().uri("/v1/passagens/compras/" + id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(compra).retrieve().toEntity(MAPA).getBody().get("falhouNaAgenda");
    }

    private int mudarCompromisso(String token, Object id, String alerta) {
        return http.put().uri("/v1/agenda/compromissos/{id}", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("titulo", "Viagem FOR → SSA", "data", "2028-05-20",
                        "hora", "09:00", "alerta", alerta)).retrieve().toBodilessEntity().getStatusCode().value();
    }

    @Test
    void agendaQueRecusaAEdicaoDaCompraEAtualizadaQuandoSeSalvaDeNovo() {
        String token = token();
        Number rotaId = (Number) http.post().uri("/v1/passagens/rotas").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(rota("E2E AGENDA RECUSA")).retrieve().toEntity(MAPA).getBody().get("id");
        Object id = ((Map<String, Object>) http.post().uri("/v1/passagens/compras").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("rotaId", rotaId, "naAgenda", true,
                        "compra", compraDePassagem("SSA", "2028-05-20", null)))
                .retrieve().toEntity(MAPA).getBody().get("compra")).get("id");
        try {
            Object compromisso = viagemNaAgenda(token, "Viagem FOR → SSA").orElseThrow().get("compromissoId");
            assertThat(mudarCompromisso(token, compromisso, "NA_HORA")).isEqualTo(200);

            var comVolta = compraDePassagem("SSA", "2028-05-20", "2028-05-25");
            assertThat(editarCompra(token, id, comVolta)).as("período não aceita alerta na hora").isEqualTo(true);
            assertThat(compraDe(token, id).orElseThrow()).containsEntry("volta", "2028-05-25");
            assertThat(viagemNaAgenda(token, "Viagem FOR → SSA").orElseThrow()).containsEntry("dataFim", null);
            assertThat(editarCompra(token, id, comVolta)).as("ainda recusada").isEqualTo(true);

            assertThat(mudarCompromisso(token, compromisso, "NO_DIA")).isEqualTo(200);
            assertThat(editarCompra(token, id, compraDePassagem("NAT", "2028-05-20", "2028-05-25"))).isEqualTo(false);
            assertThat(viagemNaAgenda(token, "Viagem FOR → NAT").orElseThrow()).containsEntry("data", "2028-05-20")
                    .containsEntry("dataFim", "2028-05-25");
        } finally {
            http.delete().uri("/v1/passagens/compras/" + id + "?tirarDaAgenda=true").header("Authorization", token)
                    .retrieve().toBodilessEntity();
            http.delete().uri("/v1/passagens/rotas/" + rotaId).header("Authorization", token).retrieve().toBodilessEntity();
        }
    }

    private ResponseEntity<Map<String, Object>> definirAtiva(String token, Number id, boolean ativa) {
        return http.put().uri("/v1/passagens/rotas/" + id + "/ativa").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("ativa", ativa)).retrieve().toEntity(MAPA);
    }

    @Test
    void painelDePrecosTrazResumoDoHistoricoEAlertas() {
        var painel = http.get().uri("/v1/precos?dias=0").header("Authorization", token()).retrieve().toEntity(MAPA);

        assertThat(painel.getStatusCode().value()).isEqualTo(200);
        assertThat(painel.getBody()).containsEntry("agrupamento", "dia").containsEntry("desatualizado", false);
        var produto = ((List<Map<String, Object>>) painel.getBody().get("produtos")).stream()
                .filter(p -> "E2E PRODUTO".equals(p.get("nome"))).findFirst().orElseThrow();
        assertThat(produto).containsEntry("deveConter", List.of("e2e", "256gb"));
        var resumo = (Map<String, Object>) produto.get("resumo");
        assertThat(((Number) resumo.get("buscas")).intValue()).isEqualTo(2);
        assertThat(((Number) ((Map<String, Object>) resumo.get("minimo")).get("preco")).doubleValue()).isEqualTo(900.0);
        assertThat(((Number) ((Map<String, Object>) resumo.get("ultimo")).get("preco")).doubleValue()).isEqualTo(950.5);
        assertThat((List<Map<String, Object>>) resumo.get("fontes")).extracting(f -> f.get("fonte"))
                .containsExactly("Buscapé", "Eneba");
        assertThat((List<Map<String, Object>>) painel.getBody().get("alertas")).extracting(a -> a.get("produto"))
                .contains("E2E PRODUTO");
    }

    private Map<String, Object> produtoDoPainel(String nome) {
        var painel = http.get().uri("/v1/precos?dias=0").header("Authorization", token()).retrieve().toEntity(MAPA);
        return ((List<Map<String, Object>>) painel.getBody().get("produtos")).stream()
                .filter(p -> nome.equals(p.get("nome"))).findFirst().orElseThrow();
    }

    private List<Object> motivosDosAlertasDe(String produto) {
        var painel = http.get().uri("/v1/precos?dias=0").header("Authorization", token()).retrieve().toEntity(MAPA);
        return ((List<Map<String, Object>>) painel.getBody().get("alertas")).stream()
                .filter(a -> produto.equals(a.get("produto"))).map(a -> a.get("motivos")).toList();
    }

    @Test
    void produtoQueSumiuDasLojasFicaSemPrecoRecenteEComAMedia() {
        var sumido = produtoDoPainel("E2E SUMIDO");

        assertThat(sumido).containsEntry("falhasSeguidas", 5);
        assertThat((Map<String, Object>) sumido.get("resumo")).containsEntry("recente", false)
                .containsEntry("buscas", 9).containsEntry("buscasDaMedia", 8).containsEntry("media30Dias", 103.5);
        assertThat((Map<String, Object>) produtoDoPainel("E2E PRODUTO").get("resumo")).containsEntry("recente", true)
                .containsEntry("buscasDaMedia", 2).containsEntry("media30Dias", null);
    }

    @Test
    void faixaDe30EDe90DiasUsaOMenorPrecoDeCadaDiaDeBrasilia() {
        var resumo = (Map<String, Object>) produtoDoPainel("E2E FAIXAS").get("resumo");

        assertThat(resumo).containsEntry("trintaDias", Map.of("menor", 900.01, "maior", 1100.0, "media", 1000.0, "dias", 3))
                .containsEntry("noventaDias", Map.of("menor", 700.0, "maior", 1100.0, "media", 900.0, "dias", 5));
        assertThat((Map<String, Object>) produtoDoPainel("E2E PRODUTO").get("resumo"))
                .containsEntry("trintaDias", Map.of("menor", 900.0, "maior", 950.5, "media", 925.25, "dias", 2));
    }

    @Test
    void anuncioErradoSaiDoHistoricoDosAlertasEFazORoboBuscarDeNovo() {
        String token = token();
        var antes = produtoDoPainel("E2E ANUNCIO ERRADO");
        assertThat(antes).containsEntry("falhasSeguidas", 5);
        assertThat(motivosDosAlertasDe("E2E ANUNCIO ERRADO")).containsExactlyInAnyOrder("alerta errado", "alerta certo");
        String caminho = "/v1/precos/produtos/" + antes.get("id");

        var palavras = http.get().uri(caminho + "/palavras-do-anuncio?titulo={titulo}", "Console 1TB Vitríne")
                .header("Authorization", token).retrieve()
                .toEntity(new org.springframework.core.ParameterizedTypeReference<List<Map<String, Object>>>() { });
        assertThat(palavras.getBody()).containsExactly(
                Map.of("palavra", "1tb", "precos", 4, "anuncios", List.of("Console 1TB", "Console 1TB Vitríne")),
                Map.of("palavra", "vitrine", "precos", 2, "anuncios", List.of("Console 1TB Vitríne")));

        var apagados = http.post().uri(caminho + "/palavras-proibidas").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("palavra", "Vitrine")).retrieve().toEntity(MAPA);
        assertThat(apagados.getBody()).containsEntry("precosApagados", 2);

        var depois = produtoDoPainel("E2E ANUNCIO ERRADO");
        assertThat(depois).containsEntry("naoConter", List.of("vitrine")).containsEntry("falhasSeguidas", 0);
        var resumo = (Map<String, Object>) depois.get("resumo");
        assertThat((Map<String, Object>) resumo.get("minimo")).containsEntry("preco", 3752.96)
                .containsEntry("titulo", "Console 1TB")
                .containsEntry("cashback", Map.of("precoCheio", 3950.48, "percentual", 5, "valor", 197.52));
        assertThat(motivosDosAlertasDe("E2E ANUNCIO ERRADO")).containsExactly("alerta certo");
    }

    @Test
    void produtoMonitoradoCriadoPausadoEExcluido() {
        String token = token();
        var novo = http.post().uri("/v1/precos/produtos").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(produto("E2E CONSOLE", true)).retrieve().toEntity(MAPA);
        assertThat(novo.getStatusCode().value()).isEqualTo(201);
        assertThat(novo.getBody()).containsEntry("ativo", true).containsEntry("quedaPct", 10)
                .containsEntry("deveConter", List.of("console", "1tb"));
        Number id = (Number) novo.getBody().get("id");

        var repetido = http.post().uri("/v1/precos/produtos").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(produto("e2e console", true)).retrieve().toEntity(MAPA);
        assertThat(repetido.getStatusCode().value()).isEqualTo(400);

        var pausado = http.put().uri("/v1/precos/produtos/" + id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(produto("E2E CONSOLE", false)).retrieve().toEntity(MAPA);
        assertThat(pausado.getBody()).containsEntry("ativo", false);
        for (boolean ativo : new boolean[]{true, false}) {
            assertThat(http.put().uri("/v1/precos/produtos/" + id + "/ativo").header("Authorization", token)
                    .contentType(MediaType.APPLICATION_JSON).body(Map.of("ativo", ativo)).retrieve().toEntity(MAPA).getBody())
                    .containsEntry("ativo", ativo).containsEntry("nome", "E2E CONSOLE");
        }
        var painel = http.get().uri("/v1/precos").header("Authorization", token).retrieve().toEntity(MAPA);
        assertThat((List<Map<String, Object>>) painel.getBody().get("produtos"))
                .anySatisfy(p -> assertThat(p).containsEntry("nome", "E2E CONSOLE").containsEntry("ativo", false));

        assertThat(http.delete().uri("/v1/precos/produtos/" + id).header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);
        assertThat(http.delete().uri("/v1/precos/produtos/" + id).header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(404);
    }

    private Number produtoParaComprar(String nome) {
        return (Number) http.post().uri("/v1/precos/produtos").header("Authorization", token())
                .contentType(MediaType.APPLICATION_JSON).body(produto(nome, true)).retrieve().toEntity(MAPA).getBody().get("id");
    }

    private ResponseEntity<Map<String, Object>> comprar(Number produtoId, boolean vigiar, LocalDate dia) {
        return http.post().uri("/v1/precos/compras").header("Authorization", token()).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("produtoId", produtoId, "vigiar", vigiar, "compra", compraDeProduto(dia))).retrieve().toEntity(MAPA);
    }

    private static Map<String, Object> compraDeProduto(LocalDate dia) {
        return Map.of("valorPago", 1234.5, "loja", "LOJA E2E", "compradoEm", dia.toString());
    }

    private void guardarPreco(Number produtoId, int preco, java.time.ZonedDateTime em) {
        jdbc.update("INSERT INTO precos.preco (produto_id, preco, fonte, consultado_em) VALUES (?, ?, 'KaBuM!', ?)",
                produtoId.longValue(), preco, em.toOffsetDateTime());
    }

    @Test
    void compraDeProdutoGuardaAMediaDaEpocaEContinuaDepoisDeExcluirOProduto() {
        LocalDate hoje = LocalDate.now(FUSO_DA_CASA);
        LocalDate ontem = hoje.minusDays(1);
        Number id = produtoParaComprar("E2E COMPRADO");
        guardarPreco(id, 9000, ontem.minusDays(29).atStartOfDay(FUSO_DA_CASA).minusMinutes(1));
        guardarPreco(id, 1000, ontem.minusDays(29).atStartOfDay(FUSO_DA_CASA));
        for (int busca = 1; busca <= 6; busca++) guardarPreco(id, 1000, ontem.atTime(busca, 0).atZone(FUSO_DA_CASA));
        guardarPreco(id, 1080, hoje.atStartOfDay(FUSO_DA_CASA).minusMinutes(1));
        guardarPreco(id, 5000, hoje.atStartOfDay(FUSO_DA_CASA).minusMinutes(1));
        guardarPreco(id, 1900, hoje.atStartOfDay(FUSO_DA_CASA));

        var compra = comprar(id, false, ontem);

        assertThat(compra.getStatusCode().value()).isEqualTo(201);
        assertThat(compra.getBody()).containsEntry("produto", "E2E COMPRADO").containsEntry("mediaDaEpoca", 1010.0)
                .containsEntry("valorPago", 1234.5).containsEntry("compradoEm", ontem.toString()).containsEntry("vigiarAte", null);
        assertThat(produtoDoPainel("E2E COMPRADO")).containsEntry("ativo", false).containsEntry("vigia", null);

        String caminho = "/v1/precos/compras/" + compra.getBody().get("id");
        var editada = http.put().uri(caminho).header("Authorization", token()).contentType(MediaType.APPLICATION_JSON)
                .body(compraDeProduto(ontem.minusDays(1))).retrieve().toEntity(MAPA);
        assertThat(editada.getBody()).containsEntry("mediaDaEpoca", null)
                .containsEntry("compradoEm", ontem.minusDays(1).toString());

        http.delete().uri("/v1/precos/produtos/" + id).header("Authorization", token()).retrieve().toBodilessEntity();
        assertThat(http.get().uri("/v1/precos/compras").header("Authorization", token()).retrieve().toEntity(LISTA).getBody())
                .anySatisfy(c -> assertThat(c).containsEntry("id", compra.getBody().get("id")).containsEntry("produtoId", null)
                        .containsEntry("produto", "E2E COMPRADO"));
        for (int resposta : new int[]{204, 404})
            assertThat(http.delete().uri(caminho).header("Authorization", token()).retrieve().toBodilessEntity()
                    .getStatusCode().value()).isEqualTo(resposta);
    }

    @Test
    void vigiaRetomaOProdutoValeAteOUltimoDiaEDepoisAApiPausaUmaVezSo() {
        LocalDate hoje = LocalDate.now(FUSO_DA_CASA);
        Number id = produtoParaComprar("E2E VIGIADO");
        String ativo = "/v1/precos/produtos/" + id + "/ativo";
        assertThat(comprar(id, false, hoje).getBody()).containsEntry("vigiarAte", null);
        comprar(id, true, hoje.minusDays(1));
        assertThat(comprar(id, true, hoje.minusDays(7)).getBody()).containsEntry("vigiarAte", hoje.toString());

        comprasDeProduto.pausarVigiasVencidas();
        assertThat(produtoDoPainel("E2E VIGIADO")).containsEntry("ativo", true)
                .containsEntry("vigia", Map.of("valorPago", 1234.5, "ate", hoje.toString()));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM precos.compra WHERE produto_id = ? AND vigiar_ate IS NOT NULL",
                Integer.class, id.longValue())).isEqualTo(1);

        jdbc.update("UPDATE precos.compra SET vigiar_ate = ? WHERE produto_id = ? AND vigiar_ate IS NOT NULL",
                hoje.minusDays(1), id.longValue());
        assertThat(produtoDoPainel("E2E VIGIADO")).containsEntry("vigia", null);
        comprasDeProduto.pausarVigiasVencidas();
        assertThat(produtoDoPainel("E2E VIGIADO")).containsEntry("ativo", false);

        http.put().uri(ativo).header("Authorization", token()).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ativo", true)).retrieve().toEntity(MAPA);
        comprasDeProduto.pausarVigiasVencidas();
        assertThat(produtoDoPainel("E2E VIGIADO")).containsEntry("ativo", true);

        comprar(id, true, hoje);
        http.put().uri(ativo).header("Authorization", token()).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ativo", false)).retrieve().toEntity(MAPA);
        assertThat(produtoDoPainel("E2E VIGIADO")).containsEntry("vigia", null);

        comprar(id, true, hoje);
        http.delete().uri("/v1/precos/produtos/" + id).header("Authorization", token()).retrieve().toBodilessEntity();
        assertThat(http.get().uri("/v1/precos/compras").header("Authorization", token()).retrieve().toEntity(LISTA).getBody())
                .filteredOn(c -> "E2E VIGIADO".equals(c.get("produto"))).hasSize(5)
                .allSatisfy(c -> assertThat(c).containsEntry("vigiarAte", null));
    }

    private static Map<String, Object> produto(String nome, boolean ativo) {
        var corpo = new java.util.HashMap<String, Object>();
        corpo.put("nome", nome);
        corpo.put("ativo", ativo);
        corpo.put("termoBusca", "console");
        corpo.put("deveConter", List.of("Console", "1 TB"));
        corpo.put("naoConter", List.of());
        corpo.put("precoAlvo", 3999.90);
        return corpo;
    }

    @Test
    void compraParaNomeSemPessoaCadastradaDa400ENaoGrava() {
        String token = token();

        var r = http.post().uri("/v1/compras").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(compra("NINGUEM E2E")).retrieve().toEntity(MAPA);

        assertThat(r.getStatusCode().value()).isEqualTo(400);
        assertThat(r.getBody()).containsEntry("mensagem", "Não existe pessoa cadastrada com o nome NINGUEM E2E");
        assertThat(http.get().uri("/v1/compras?pessoa=NINGUEM E2E").header("Authorization", token).retrieve().body(LISTA))
                .isEmpty();
    }

    @Test
    void pessoaComComprasNaoPodeSerExcluidaAteAsComprasSairem() {
        String token = token();
        String nome = "CARLA E2E " + System.nanoTime();
        Number carla = (Number) criarPessoa(token, nome, "carla-" + System.nanoTime() + "@e2e.local").get("id");
        var criada = http.post().uri("/v1/compras").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(compra(nome)).retrieve().toBodilessEntity();
        assertThat(criada.getStatusCode().is2xxSuccessful()).isTrue();

        var recusada = http.delete().uri("/v1/pessoas/" + carla).header("Authorization", token).retrieve().toEntity(MAPA);

        assertThat(recusada.getStatusCode().value()).isEqualTo(409);
        assertThat(recusada.getBody()).containsEntry("mensagem", "Não foi possível concluir: o registro está ligado a outros dados.");
        assertThat(http.get().uri("/v1/pessoas").header("Authorization", token).retrieve().body(LISTA))
                .anySatisfy(p -> assertThat(((Number) p.get("id")).longValue()).isEqualTo(carla.longValue()));

        var compras = http.get().uri("/v1/compras?pessoa=" + nome).header("Authorization", token).retrieve().body(LISTA);
        assertThat(compras).hasSize(1);
        assertThat(http.delete().uri("/v1/compras/" + compras.getFirst().get("id")).header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(http.delete().uri("/v1/pessoas/" + carla).header("Authorization", token).retrieve()
                .toBodilessEntity().getStatusCode().value()).isEqualTo(204);
    }

    @Test
    void renomearPessoaLevaAsComprasJuntoEElasContinuamEditaveis() {
        String token = token();
        String antigo = "DANI E2E " + System.nanoTime();
        String novo = "DANIELA E2E " + System.nanoTime();
        String email = "dani-" + System.nanoTime() + "@e2e.local";
        Number dani = (Number) criarPessoa(token, antigo, email).get("id");
        assertThat(http.post().uri("/v1/compras").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(compra(antigo)).retrieve().toBodilessEntity().getStatusCode().is2xxSuccessful()).isTrue();

        var renomeada = http.put().uri("/v1/pessoas/" + dani).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("nome", novo, "email", email))
                .retrieve().toBodilessEntity();
        assertThat(renomeada.getStatusCode().is2xxSuccessful()).isTrue();

        var compras = http.get().uri("/v1/compras?pessoa=" + novo).header("Authorization", token).retrieve().body(LISTA);
        assertThat(compras).singleElement().satisfies(c -> {
            assertThat(c.get("nomePessoaCompra")).isEqualTo(novo);
            assertThat(c.get("nomeCartao")).isEqualTo("E2E CARTAO");
        });
        assertThat(http.get().uri("/v1/compras?pessoa=" + antigo).header("Authorization", token).retrieve().body(LISTA))
                .isEmpty();
        Object id = compras.getFirst().get("id");
        var editada = http.put().uri("/v1/compras/" + id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(compra(novo)).retrieve().toBodilessEntity();
        assertThat(editada.getStatusCode().is2xxSuccessful()).isTrue();

        assertThat(http.delete().uri("/v1/compras/" + id).header("Authorization", token).retrieve()
                .toBodilessEntity().getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(http.delete().uri("/v1/pessoas/" + dani).header("Authorization", token).retrieve()
                .toBodilessEntity().getStatusCode().value()).isEqualTo(204);
    }

    @Test
    void pagarEDesfazerPagamentoDeContaCumpreAsRegrasDoBanco() {
        String token = token();
        Number dono = (Number) criarPessoa(token, "ELISA E2E " + System.nanoTime(), "elisa-" + System.nanoTime() + "@e2e.local").get("id");
        var conta = http.post().uri("/v1/contas").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("pessoaId", dono, "descricao", "Conta E2E", "tipo", "UNICA", "valor", 50,
                        "diaVencimento", 10, "competenciaInicio", "2033-03"))
                .retrieve().toEntity(MAPA);
        assertThat(conta.getStatusCode().value()).isEqualTo(201);

        var lancamentos = http.get().uri("/v1/contas/lancamentos?pessoaId={p}&de=2033-03&ate=2033-03", dono)
                .header("Authorization", token).retrieve().body(LISTA);
        assertThat(lancamentos).hasSize(1);
        Object lancamento = lancamentos.getFirst().get("id");

        var paga = http.patch().uri("/v1/contas/lancamentos/{id}", lancamento).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("paga", true, "dataPagamento", "2033-03-08"))
                .retrieve().body(MAPA);
        assertThat(paga).containsEntry("paga", true).containsEntry("dataPagamento", "2033-03-08");

        var desfeita = http.patch().uri("/v1/contas/lancamentos/{id}", lancamento).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("paga", false))
                .retrieve().body(MAPA);
        assertThat(desfeita).containsEntry("paga", false);
        assertThat(desfeita.get("dataPagamento")).isNull();

        assertThat(http.delete().uri("/v1/contas/{id}", conta.getBody().get("id")).header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(http.delete().uri("/v1/pessoas/" + dono).header("Authorization", token).retrieve()
                .toBodilessEntity().getStatusCode().value()).isEqualTo(204);
    }

    @Test
    void editarAContaMantemOValorInformadoEABaixaFeitaAMao() {
        String token = token();
        Number dono = (Number) criarPessoa(token, "GIL E2E " + System.nanoTime(), "gil-" + System.nanoTime() + "@e2e.local").get("id");
        Map<String, Object> dados = new HashMap<>(Map.of("pessoaId", dono, "descricao", "Luz E2E", "tipo", "RECORRENTE",
                "valor", 100, "diaVencimento", 5, "competenciaInicio", "2035-01", "valorVariavel", true));
        var conta = http.post().uri("/v1/contas").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(dados).retrieve().toEntity(MAPA);
        assertThat(conta.getStatusCode().value()).isEqualTo(201);
        Object id = conta.getBody().get("id");

        var antes = http.get().uri("/v1/contas/lancamentos?pessoaId={p}&de=2035-01&ate=2035-04", dono)
                .header("Authorization", token).retrieve().body(LISTA);
        Object marco = antes.get(2).get("id");
        Object abril = antes.get(3).get("id");
        http.patch().uri("/v1/contas/lancamentos/{id}", marco).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("valor", 150)).retrieve().toBodilessEntity();
        http.patch().uri("/v1/contas/lancamentos/{id}", abril).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("paga", false)).retrieve().toBodilessEntity();

        dados.put("descricao", "Luz E2E editada");
        assertThat(http.put().uri("/v1/contas/{id}?aPartirDe=2035-01", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).body(dados).retrieve().toBodilessEntity()
                .getStatusCode().value()).isEqualTo(200);

        var depois = http.get().uri("/v1/contas/lancamentos?pessoaId={p}&de=2035-01&ate=2035-04", dono)
                .header("Authorization", token).retrieve().body(LISTA);
        assertThat(depois).hasSize(4);
        assertThat(depois.get(2)).containsEntry("id", marco);
        assertThat(((Number) depois.get(2).get("valor")).doubleValue()).isEqualTo(150.0);
        assertThat(depois.get(3)).containsEntry("id", abril).containsEntry("paga", false);
        assertThat(depois.get(0).get("id")).isNotEqualTo(antes.get(0).get("id"));

        assertThat(http.delete().uri("/v1/contas/{id}", id).header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(http.delete().uri("/v1/pessoas/" + dono).header("Authorization", token).retrieve()
                .toBodilessEntity().getStatusCode().value()).isEqualTo(204);
    }

    @Test
    void parcelasAcimaDoLimiteSaoRecusadas() {
        var r = http.post().uri("/v1/compras").header("Authorization", token()).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("nomeProduto", "COMPRA E2E", "valorProduto", 90.00, "dataCompra", "2033-05-10",
                        "numeroParcelas", 50_000_000, "nomePessoaCompra", "E2E COMPRADOR",
                        "tipoLancamentoId", "00000000-0000-0000-0000-0000000000c1",
                        "categoriaId", "00000000-0000-0000-0000-0000000000a1"))
                .retrieve().toBodilessEntity();
        assertThat(r.getStatusCode().value()).isEqualTo(400);
    }

    @Test
    void leiturasAoMesmoTempoDeUmaContaNovaGeramCadaLancamentoUmaVezSo() throws Exception {
        String token = token();
        Number dono = (Number) criarPessoa(token, "FABIO E2E " + System.nanoTime(), "fabio-" + System.nanoTime() + "@e2e.local").get("id");
        var conta = http.post().uri("/v1/contas").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("pessoaId", dono, "descricao", "Conta paralela E2E", "tipo", "RECORRENTE", "valor", 80,
                        "diaVencimento", 5, "competenciaInicio", "2034-01"))
                .retrieve().toEntity(MAPA);
        assertThat(conta.getStatusCode().value()).isEqualTo(201);

        int leituras = 8;
        var largada = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<ResponseEntity<String>>> respostas = new ArrayList<>();
            for (int i = 0; i < leituras; i++) {
                respostas.add(executor.submit(() -> {
                    largada.await();
                    return http.get().uri("/v1/contas/lancamentos?pessoaId={p}&de=2034-01&ate=2034-12", dono)
                            .header("Authorization", token).retrieve().toEntity(String.class);
                }));
            }
            largada.countDown();
            for (var resposta : respostas) {
                var r = resposta.get(30, TimeUnit.SECONDS);
                assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(200);
            }
        }

        var depois = http.get().uri("/v1/contas/lancamentos?pessoaId={p}&de=2034-01&ate=2034-12", dono)
                .header("Authorization", token).retrieve().body(LISTA);
        assertThat(depois).extracting(l -> l.get("id")).hasSize(12).doesNotHaveDuplicates();

        assertThat(http.delete().uri("/v1/contas/{id}", conta.getBody().get("id")).header("Authorization", token)
                .retrieve().toBodilessEntity().getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(http.delete().uri("/v1/pessoas/" + dono).header("Authorization", token).retrieve()
                .toBodilessEntity().getStatusCode().value()).isEqualTo(204);
    }

    private static Map<String, Object> compra(String pessoa) {
        return Map.of("nomeProduto", "COMPRA E2E", "valorProduto", 90.00, "dataCompra", "2033-05-10",
                "numeroParcelas", 3, "nomePessoaCompra", pessoa,
                "tipoLancamentoId", "00000000-0000-0000-0000-0000000000c1",
                "categoriaId", "00000000-0000-0000-0000-0000000000a1");
    }

    private static Map<String, Object> rota(String nome, Map<String, Object> mudancas) {
        Map<String, Object> rota = new HashMap<>(rota(nome));
        rota.putAll(mudancas);
        return rota;
    }

    private static Map<String, Object> rota(String nome) {
        return Map.of("nome", nome, "origem", List.of("FOR"), "destino", List.of("GRU"),
                "datas", List.of(Map.of("ida", "2099-01-10")), "precoAlvo", 1000);
    }

    private List<Map<String, Object>> filtro(String token, String url) {
        var r = http.get().uri(url).header("Authorization", token).retrieve().toEntity(LISTA);
        assertThat(r.getStatusCode().value()).as(url).isEqualTo(200);
        return r.getBody();
    }

    private Map<String, Object> criarPessoa(String token, String nome, String email) {
        return criarPessoa(token, Map.of("nome", nome, "email", email));
    }

    private Map<String, Object> criarPessoa(String token, String nome, String email, String senha) {
        return criarPessoa(token, Map.of("nome", nome, "email", email, "senha", senha));
    }

    private Map<String, Object> criarPessoa(String token, Map<String, String> pessoa) {
        var r = http.post().uri("/v1/pessoas").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .body(pessoa).retrieve().toEntity(MAPA);
        assertThat(r.getStatusCode().value()).as("cadastro de " + pessoa.get("nome")).isEqualTo(201);
        return r.getBody();
    }

    private String token() {
        return token(email(), senha());
    }

    private String token(String email, String senha) {
        var r = http.post().uri("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "senha", senha)).retrieve().toEntity(MAPA);
        assertThat(r.getStatusCode().value()).as("login de " + email).isEqualTo(200);
        return "Bearer " + r.getBody().get("token");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mapa(Map<String, Object> m, String campo) {
        assertThat(m).containsKey(campo);
        return (Map<String, Object>) m.get(campo);
    }

    private static String email() {
        return System.getenv("E2E_EMAIL");
    }

    private static String senha() {
        return System.getenv("E2E_SENHA");
    }

    private static String chave() {
        return System.getenv("API_KEY");
    }
}
