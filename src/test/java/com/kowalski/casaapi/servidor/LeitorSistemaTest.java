package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.config.monitor.MonitorProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class LeitorSistemaTest {

    @TempDir Path raiz;
    Path proc;
    Path sys;

    @BeforeEach
    void sistemaFalso() throws IOException {
        proc = raiz.resolve("proc");
        sys = raiz.resolve("sys");
        escrever(proc.resolve("stat"), """
                cpu  1000 0 500 8000 500 0 0 0 0 0
                cpu0 500 0 250 4000 250 0 0 0 0 0
                cpu1 500 0 250 4000 250 0 0 0 0 0
                intr 123
                """);
        escrever(proc.resolve("meminfo"), """
                MemTotal:       16000000 kB
                MemFree:          600000 kB
                MemAvailable:   12000000 kB
                SwapTotal:       8000000 kB
                SwapFree:        6000000 kB
                """);
        escrever(proc.resolve("loadavg"), "1.11 1.60 1.83 2/1070 12\n");
        escrever(proc.resolve("uptime"), "156239.48 1120722.80\n");
        escrever(proc.resolve("diskstats"), """
                 179       0 mmcblk1 10 0 100 0 5 0 200 0 0 0 0 0 0 0 0 0 0
                 179       1 mmcblk1p1 10 0 999 0 5 0 999 0 0 0 0 0 0 0 0 0 0
                 259       0 nvme0n1 10 0 1000 0 5 0 2000 0 0 0 0 0 0 0 0 0 0
                 254       0 zram0 10 0 5000 0 5 0 5000 0 0 0 0 0 0 0 0 0 0
                """);
        escrever(proc.resolve("device-tree/model"), "Orange Pi 5 Plus\0");
        escrever(proc.resolve("sys/kernel/osrelease"), "5.10.160-rockchip-rk3588\n");

        zona(0, "soc-thermal", 54538);
        zona(1, "bigcore0-thermal", 61000);
        zona(2, "gpu-thermal", 50000);
        zona(10, "npu-thermal", 52000);

        interfaceRede("enP4p65s0", true, 5000, 9000);
        interfaceRede("tailscale0", false, 777, 777);
        interfaceRede("lo", false, 123, 123);

        escrever(sys.resolve("devices/system/cpu/cpu0/cpufreq/scaling_cur_freq"), "1800000\n");
        escrever(sys.resolve("devices/system/cpu/cpu1/cpufreq/scaling_cur_freq"), "408000\n");
        escrever(raiz.resolve("hostname"), "orangepi5plus\n");
    }

    private LeitorSistema leitor() {
        return new LeitorSistema(new MonitorProperties(true, 365, proc.toString(), sys.toString(),
                raiz.resolve("hostname").toString(),
                List.of("Raiz=" + raiz, "Inexistente=/caminho/que/nao/existe", "Desmontado=" + raiz.resolve("proc")),
                raiz.resolve("smart.json").toString(), null, null), java.time.Clock.systemDefaultZone());
    }

    @Test
    void leContadoresDoProc() {
        LeiturasDoSistema.Contadores c = leitor().contadores();

        assertThat(c.cpu()).isEqualTo(new LeiturasDoSistema.CpuTempos(10000, 8500, 500));
        assertThat(c.nucleos()).hasSize(2);
        assertThat(c.discoLidos()).isEqualTo((100 + 1000) * 512L);
        assertThat(c.discoEscritos()).isEqualTo((200 + 2000) * 512L);
        assertThat(c.rede()).containsOnlyKeys("enP4p65s0");
        assertThat(c.rede().get("enP4p65s0")).isEqualTo(new LeiturasDoSistema.Trafego(5000, 9000));
    }

    @Test
    void leValoresInstantaneos() {
        LeiturasDoSistema.Instantaneo i = leitor().instantaneo();

        assertThat(i.memTotal()).isEqualTo(16_000_000L * 1024);
        assertThat(i.memUsada()).isEqualTo(4_000_000L * 1024);
        assertThat(i.memPct()).isEqualTo(25.0);
        assertThat(i.swapPct()).isEqualTo(25.0);
        assertThat(i.load1()).isEqualTo(1.11);
        assertThat(i.load15()).isEqualTo(1.83);
        assertThat(i.processos()).isEqualTo(1070);
        assertThat(i.uptimeSegundos()).isEqualTo(156239);
        assertThat(i.frequenciasMhz()).containsExactly(1800L, 408L);

        assertThat(i.temperaturas()).extracting(LeiturasDoSistema.Temperatura::sensor)
                .containsExactly("soc", "bigcore0", "gpu", "npu");
        assertThat(i.temperaturas().get(0).celsius()).isEqualTo(54.5);
        assertThat(i.temperaturaMax()).isEqualTo(61.0);
        assertThat(i.temperatura("soc")).isEqualTo(54.5);
        assertThat(i.temperatura("core", "cpu")).isEqualTo(61.0);
        assertThat(i.temperatura("gpu")).isEqualTo(50.0);
        assertThat(i.temperatura("inexistente")).isNull();

        assertThat(i.discos()).singleElement().satisfies(d -> {
            assertThat(d.nome()).isEqualTo("Raiz");
            assertThat(d.total()).isPositive();
            assertThat(d.pct()).isBetween(0.0, 100.0);
        });
    }

    @Test
    void identificaOServidor() {
        LeiturasDoSistema.Identificacao id = leitor().identificacao();
        assertThat(id.host()).isEqualTo("orangepi5plus");
        assertThat(id.modelo()).isEqualTo("Orange Pi 5 Plus");
        assertThat(id.kernel()).isEqualTo("5.10.160-rockchip-rk3588");
    }

    @Test
    void usoDeCpuEhADiferencaEntreLeituras() {
        var antes = new LeiturasDoSistema.CpuTempos(10_000, 8_500, 500);
        var depois = new LeiturasDoSistema.CpuTempos(11_000, 9_250, 600);

        assertThat(depois.usoPct(antes)).isEqualTo(25.0);
        assertThat(depois.iowaitPct(antes)).isEqualTo(10.0);
        assertThat(antes.usoPct(antes)).isZero();
    }

    @Test
    void amostraCalculaTaxasPorSegundo() {
        var inst = leitor().instantaneo();
        var antes = new LeiturasDoSistema.Contadores(0, new LeiturasDoSistema.CpuTempos(10_000, 8_500, 500), List.of(),
                Map.of("eth0", new LeiturasDoSistema.Trafego(1_000, 2_000)), 10_000, 20_000);
        var depois = new LeiturasDoSistema.Contadores(60_000_000_000L, new LeiturasDoSistema.CpuTempos(16_000, 13_000, 500), List.of(),
                Map.of("eth0", new LeiturasDoSistema.Trafego(61_000, 122_000), "nova0", new LeiturasDoSistema.Trafego(9_999, 9_999)),
                10_000 + 6_000, 20_000 + 12_000);

        Amostra a = Amostra.de(LocalDateTime.of(2026, 11, 15, 10, 0), antes, depois, inst);

        assertThat(a.intervaloSeg()).isEqualTo(60);
        assertThat(a.cpuPct()).isCloseTo(25.0, within(0.001));
        assertThat(a.redeRxBps()).isCloseTo(1_000, within(0.001));
        assertThat(a.redeTxBps()).isCloseTo(2_000, within(0.001));
        assertThat(a.discoLeituraBps()).isCloseTo(100, within(0.001));
        assertThat(a.discoEscritaBps()).isCloseTo(200, within(0.001));
        assertThat(a.memPct()).isEqualTo(25.0);
        assertThat(a.tempMax()).isEqualTo(61.0);
        assertThat(a.tempSoc()).isEqualTo(54.5);
    }

    @Test
    void contadorQueZerouNaoGeraTaxaNegativa() {
        var inst = leitor().instantaneo();
        var antes = new LeiturasDoSistema.Contadores(0, new LeiturasDoSistema.CpuTempos(100, 50, 0), List.of(),
                Map.of("eth0", new LeiturasDoSistema.Trafego(5_000, 5_000)), 5_000, 5_000);
        var depois = new LeiturasDoSistema.Contadores(1_000_000_000L, new LeiturasDoSistema.CpuTempos(200, 100, 0), List.of(),
                Map.of("eth0", new LeiturasDoSistema.Trafego(10, 10)), 10, 10);

        Amostra a = Amostra.de(LocalDateTime.now(), antes, depois, inst);

        assertThat(a.redeRxBps()).isZero();
        assertThat(a.discoEscritaBps()).isZero();
    }

    @Test
    void leituraAoVivoMontaNucleosERede() {
        var leitor = leitor();
        var antes = leitor.contadores();
        var depois = new LeiturasDoSistema.Contadores(antes.nanos() + 500_000_000L,
                new LeiturasDoSistema.CpuTempos(10_100, 8_550, 500),
                List.of(new LeiturasDoSistema.CpuTempos(5_050, 4_250, 250), new LeiturasDoSistema.CpuTempos(5_050, 4_300, 250)),
                Map.of("enP4p65s0", new LeiturasDoSistema.Trafego(5_500, 10_000)), antes.discoLidos(), antes.discoEscritos());

        ServidorAgoraResponse r = MontagemDoAgora.montar(LocalDateTime.now(), leitor.identificacao(), antes, depois, leitor.instantaneo());

        assertThat(r.host()).isEqualTo("orangepi5plus");
        assertThat(r.cpu().usoPct()).isEqualTo(50.0);
        assertThat(r.cpu().nucleos()).extracting(ServidorAgoraResponse.Nucleo::usoPct).containsExactly(100.0, 0.0);
        assertThat(r.cpu().nucleos()).extracting(ServidorAgoraResponse.Nucleo::mhz).containsExactly(1800L, 408L);
        assertThat(r.rede()).singleElement().satisfies(n -> {
            assertThat(n.interfaceRede()).isEqualTo("enP4p65s0");
            assertThat(n.recebidaBps()).isEqualTo(1_000);
            assertThat(n.enviadaBps()).isEqualTo(2_000);
        });
        assertThat(r.memoria().pct()).isEqualTo(25.0);
        assertThat(r.temperaturaMax()).isEqualTo(61.0);
    }

    @Test
    void decodificaMajorMinorDoDevT() {
        assertThat(MontagemDosDiscos.majorMinor(66305)).isEqualTo("259:1");
        assertThat(MontagemDosDiscos.majorMinor(2097)).isEqualTo("8:49");
        assertThat(MontagemDosDiscos.majorMinor(45826)).isEqualTo("179:2");
        assertThat(MontagemDosDiscos.majorMinor(makedev(4096, 256))).isEqualTo("4096:256");
        assertThat(MontagemDosDiscos.majorMinor(makedev(300, 70000))).isEqualTo("300:70000");
    }

    private static long makedev(long major, long minor) {
        return ((major & 0xfff) << 8) | ((major & ~0xfffL) << 32) | (minor & 0xff) | ((minor & ~0xffL) << 12);
    }

    private void smart(String lidoEm, String discos) throws IOException {
        escrever(raiz.resolve("smart.json"), "{\"lidoEm\":\"" + lidoEm + "\",\"discos\":[" + discos + "]}");
    }

    @Test
    void temperaturaDoDiscoVemDoSmartPeloDispositivo() throws IOException {
        String dev = MontagemDosDiscos.dispositivo(raiz).orElseThrow();
        assertThat(dev).matches("\\d+:\\d+");
        smart(java.time.OffsetDateTime.now().toString(), """
                {"dispositivo":"sdx","modelo":"OUTRO","tipo":"ssd","temperatura":30,"estado":"ativo","dispositivos":["999:0"]},
                {"dispositivo":"sdd","modelo":"WDC WD30PURX","tipo":"hdd","temperatura":56,"estado":"ativo","dispositivos":["0:0","%s"]}
                """.formatted(dev));

        LeiturasDoSistema.EspacoDisco d = leitor().instantaneo().discos().get(0);

        assertThat(d.dispositivo()).isEqualTo(dev);
        assertThat(d.modelo()).isEqualTo("WDC WD30PURX");
        assertThat(d.tipo()).isEqualTo("hdd");
        assertThat(d.temperatura()).isEqualTo(56.0);
        assertThat(d.estadoTemperatura()).isEqualTo("ativo");
    }

    @Test
    void discoEmRepousoFicaSemTemperatura() throws IOException {
        smart(java.time.OffsetDateTime.now().toString(), """
                {"dispositivo":"sdd","tipo":"hdd","temperatura":null,"estado":"repouso","dispositivos":["%s"]}
                """.formatted(MontagemDosDiscos.dispositivo(raiz).orElseThrow()));

        LeiturasDoSistema.EspacoDisco d = leitor().instantaneo().discos().get(0);

        assertThat(d.temperatura()).isNull();
        assertThat(d.estadoTemperatura()).isEqualTo("repouso");
    }

    @Test
    void espacoEDispositivoVemDasMontagensDoHost() throws IOException {
        escrever(raiz.resolve("smart.json"), """
                {"lidoEm":"%s","discos":[
                  {"dispositivo":"sdb","modelo":"WDC WD30PURX","tipo":"hdd","temperatura":57,"estado":"ativo",
                   "dispositivos":["8:16","8:17"]}],
                 "montagens":[
                  {"ponto":"/","dispositivo":"179:2","total":1000,"usado":100,"disponivel":850},
                  {"ponto":"%s","dispositivo":"8:17","total":4000,"usado":1000,"disponivel":3000},
                  {"ponto":"/sem/espaco","dispositivo":"8:1"}]}
                """.formatted(java.time.OffsetDateTime.now(), raiz + "/"));

        assertThat(leitor().instantaneo().discos()).singleElement().satisfies(d -> {
            assertThat(d.nome()).isEqualTo("Raiz");
            assertThat(d.total()).isEqualTo(4000);
            assertThat(d.usado()).isEqualTo(1000);
            assertThat(d.pct()).isEqualTo(25.0);
            assertThat(d.dispositivo()).isEqualTo("8:17");
            assertThat(d.modelo()).isEqualTo("WDC WD30PURX");
            assertThat(d.temperatura()).isEqualTo(57.0);
        });
        assertThat(LeituraSmart.lerArquivo(raiz.resolve("smart.json"), java.time.OffsetDateTime.now())
                .montagens()).hasSize(2);
    }

    private void escreverMontagens(java.time.OffsetDateTime lidoEm, String montagens) throws IOException {
        escrever(raiz.resolve("smart.json"), "{\"lidoEm\":\"%s\",\"discos\":[],\"montagens\":[%s]}".formatted(lidoEm, montagens));
    }

    private static String montagem(String ponto, String dispositivo, long total) {
        return "{\"ponto\":\"%s\",\"dispositivo\":\"%s\",\"total\":%d,\"usado\":0,\"disponivel\":%d}"
                .formatted(ponto, dispositivo, total, total);
    }

    @Test
    void discoQueNaoEstaNasMontagensDoHostSaiComoForaDoAr() throws IOException {
        escreverMontagens(java.time.OffsetDateTime.now(), montagem(raiz.toString(), "8:17", 4000));

        LeiturasDoSistema.Instantaneo i = leitor().instantaneo();

        assertThat(i.discosConferidos()).isTrue();
        assertThat(i.discos()).extracting(LeiturasDoSistema.EspacoDisco::nome).containsExactly("Raiz");
        assertThat(i.discosForaDoAr()).containsExactly(
                new LeiturasDoSistema.DiscoForaDoAr("Inexistente", "/caminho/que/nao/existe"),
                new LeiturasDoSistema.DiscoForaDoAr("Desmontado", raiz.resolve("proc").toString()));
    }

    @Test
    void discoMontadoSemTamanhoSaiComoForaDoAr() throws IOException {
        escreverMontagens(java.time.OffsetDateTime.now(), String.join(",", montagem(raiz.toString(), "8:17", 4000),
                montagem("/caminho/que/nao/existe", "8:33", 0),
                montagem(raiz.resolve("proc").toString(), "8:49", 1000)));

        assertThat(leitor().instantaneo().discosForaDoAr()).extracting(LeiturasDoSistema.DiscoForaDoAr::nome)
                .containsExactly("Inexistente");
    }

    @Test
    void doisCaminhosDoMesmoDispositivoNaoContamComoForaDoAr() throws IOException {
        escreverMontagens(java.time.OffsetDateTime.now(), String.join(",", montagem(raiz.toString(), "8:17", 4000),
                montagem("/caminho/que/nao/existe", "8:17", 4000),
                montagem(raiz.resolve("proc").toString(), "8:49", 1000)));

        LeiturasDoSistema.Instantaneo i = leitor().instantaneo();

        assertThat(i.discos()).extracting(LeiturasDoSistema.EspacoDisco::nome).containsExactly("Raiz", "Desmontado");
        assertThat(i.discosForaDoAr()).isEmpty();
    }

    @Test
    void semAsMontagensDoHostNaoAfirmaQueUmDiscoCaiu() throws IOException {
        LeiturasDoSistema.Instantaneo semArquivo = leitor().instantaneo();
        escreverMontagens(java.time.OffsetDateTime.now().minusMinutes(6), montagem(raiz.toString(), "8:17", 4000));
        LeiturasDoSistema.Instantaneo velho = leitor().instantaneo();
        escreverMontagens(java.time.OffsetDateTime.now(), "");
        LeiturasDoSistema.Instantaneo semMontagens = leitor().instantaneo();

        assertThat(List.of(semArquivo, velho, semMontagens)).allSatisfy(i -> {
            assertThat(i.discosConferidos()).isFalse();
            assertThat(i.discosForaDoAr()).isEmpty();
            assertThat(i.discos()).extracting(LeiturasDoSistema.EspacoDisco::nome).containsExactly("Raiz");
        });
    }

    @Test
    void smartVelhoInvalidoOuAusenteEhIgnorado() throws IOException {
        Path arquivo = raiz.resolve("smart.json");
        var agora = java.time.OffsetDateTime.parse("2026-11-15T12:00:00-03:00");
        String disco = "{\"dispositivo\":\"sda\",\"temperatura\":40,\"dispositivos\":[\"8:1\"]}";

        smart("2026-11-15T11:56:00-03:00", disco);
        assertThat(LeituraSmart.lerDiscos(arquivo, agora)).singleElement()
                .satisfies(s -> assertThat(s.temperatura()).isEqualTo(40.0));

        smart("2026-11-15T11:50:00-03:00", disco);
        assertThat(LeituraSmart.lerDiscos(arquivo, agora)).isEmpty();

        escrever(arquivo, "{ isto não é json");
        assertThat(LeituraSmart.lerDiscos(arquivo, agora)).isEmpty();
        assertThat(LeituraSmart.lerDiscos(raiz.resolve("nao-existe.json"), agora)).isEmpty();
        assertThat(LeituraSmart.lerDiscos(null, agora)).isEmpty();
    }

    @Test
    void leASaudeDoSmart() throws IOException {
        Path arquivo = raiz.resolve("smart.json");
        var agora = java.time.OffsetDateTime.parse("2026-11-15T12:00:00-03:00");
        smart("2026-11-15T11:59:40-03:00", """
                {"dispositivo":"sdc","temperatura":54,"dispositivos":["8:32"],"saude":{
                  "lidoEm":"2026-11-15T11:59:40-03:00","aprovado":true,"horasLigado":7881,"vezesLigado":2395,
                  "temperaturaMinVida":0,"temperaturaMaxVida":61,"temperaturaLimite":55,"temperaturaLimiteAbsoluto":60,
                  "vezesAcimaLimite":106,"atributos":{"5":0,"187":56928,"199":18,"x":1},
                  "falhas":[{"atributo":"Airflow_Temperature_Cel","quando":"past"}],"nvme":null}}
                """);

        SaudeSmart s = LeituraSmart.lerDiscos(arquivo, agora).get(0).saude();

        assertThat(s.aprovado()).isTrue();
        assertThat(s.horasLigado()).isEqualTo(7881L);
        assertThat(s.temperaturaMinVidaValida()).isNull();
        assertThat(s.temperaturaLimite()).isEqualTo(55.0);
        assertThat(s.atributo(SaudeSmart.ERROS_NAO_CORRIGIDOS)).isEqualTo(56_928L);
        assertThat(s.atributos()).hasSize(3);
        assertThat(s.falhas()).singleElement().satisfies(f -> assertThat(f.agora()).isFalse());
        assertThat(s.nvme()).isNull();
    }

    @Test
    void smartSemSaudeContinuaFuncionando() throws IOException {
        Path arquivo = raiz.resolve("smart.json");
        var agora = java.time.OffsetDateTime.parse("2026-11-15T12:00:00-03:00");
        smart("2026-11-15T11:59:40-03:00", "{\"dispositivo\":\"sda\",\"temperatura\":40,\"dispositivos\":[\"8:1\"]}");
        assertThat(LeituraSmart.lerDiscos(arquivo, agora).get(0).saude()).isNull();
    }

    @Test
    void nomeDoSensorSemSufixoThermal() {
        assertThat(LeitorSistema.nomeSensor("soc-thermal")).isEqualTo("soc");
        assertThat(LeitorSistema.nomeSensor("bigcore0_thermal")).isEqualTo("bigcore0");
        assertThat(LeitorSistema.nomeSensor("cpu")).isEqualTo("cpu");
    }

    @Test
    void discosConfiguradosComNome() {
        var props = new MonitorProperties(null, null, null, null, null,
                List.of("NVMe=/", " Mídia = /host/discos/media ", "/sem/nome"), " ", null, null);
        assertThat(props.discosMonitorados()).containsExactly(
                new MonitorProperties.DiscoMonitorado("NVMe", "/"),
                new MonitorProperties.DiscoMonitorado("Mídia", "/host/discos/media"),
                new MonitorProperties.DiscoMonitorado("/sem/nome", "/sem/nome"));
        assertThat(props.retencaoDias()).isEqualTo(365);
        assertThat(props.habilitado()).isTrue();
        assertThat(props.smartArquivo()).isNull();
    }

    @Test
    void clustersVemNaOrdemDaPoliticaComOsNucleosEAsFrequencias() throws IOException {
        Path cpufreq = sys.resolve("devices/system/cpu/cpufreq");
        escrever(cpufreq.resolve("policy4/related_cpus"), "4 5\n");
        escrever(cpufreq.resolve("policy4/scaling_cur_freq"), "2256000\n");
        escrever(cpufreq.resolve("policy4/cpuinfo_max_freq"), "2400000\n");
        escrever(cpufreq.resolve("policy4/scaling_max_freq"), "2400000\n");
        escrever(cpufreq.resolve("policy0/related_cpus"), "0 1 x 3\n");
        escrever(cpufreq.resolve("policy0/scaling_cur_freq"), "1800000\n");

        List<LeiturasDoSistema.Cluster> clusters = leitor().instantaneo().clusters();

        assertThat(clusters).extracting(LeiturasDoSistema.Cluster::nome).containsExactly("policy0", "policy4");
        assertThat(clusters.get(0)).isEqualTo(new LeiturasDoSistema.Cluster("policy0", List.of(0, 1, 3), 1800L, null, null));
        assertThat(clusters.get(1)).isEqualTo(new LeiturasDoSistema.Cluster("policy4", List.of(4, 5), 2256L, 2400L, 2400L));
    }

    @Test
    void semCpufreqNaoHaClusters() {
        assertThat(leitor().instantaneo().clusters()).isEmpty();
    }

    @Test
    void cargaDaGpuVemDoDevfreqDaGpu() throws IOException {
        escrever(sys.resolve("class/devfreq/dmc/load"), "90@2112000000Hz\n");
        escrever(sys.resolve("class/devfreq/fb000000.gpu/load"), "35@300000000Hz\n");

        assertThat(leitor().instantaneo().gpuPct()).isEqualTo(35.0);
    }

    @Test
    void semGpuOuComCargaIlegivelFicaSemCarga() throws IOException {
        assertThat(leitor().instantaneo().gpuPct()).isNull();

        escrever(sys.resolve("class/devfreq/fb000000.gpu/load"), "lixo\n");
        assertThat(leitor().instantaneo().gpuPct()).isNull();
    }

    @Test
    void errosDeRedeSomamSoAsInterfacesFisicas() throws IOException {
        Path fisica = sys.resolve("class/net/enP4p65s0/statistics");
        escrever(fisica.resolve("rx_errors"), "2\n");
        escrever(fisica.resolve("tx_dropped"), "3\n");
        escrever(fisica.resolve("rx_dropped"), "lixo\n");
        escrever(sys.resolve("class/net/tailscale0/statistics/rx_errors"), "100\n");

        assertThat(leitor().contadores().redeErros()).isEqualTo(5);
    }

    @Test
    void modeloVemDoFirmwareQuandoNaoHaDeviceTreeEFicaSemQuandoNenhumExiste() throws IOException {
        Files.delete(proc.resolve("device-tree/model"));
        assertThat(leitor().identificacao().modelo()).isNull();

        escrever(sys.resolve("devices/virtual/dmi/id/product_name"), "Mini PC\n");
        assertThat(leitor().identificacao().modelo()).isEqualTo("Mini PC");

        escrever(sys.resolve("firmware/devicetree/base/model"), "Placa do firmware\0");
        assertThat(leitor().identificacao().modelo()).isEqualTo("Placa do firmware");
    }

    @Test
    void zonaComTemperaturaZeradaOuIlegivelFicaDeFora() throws IOException {
        zona(3, "zerada-thermal", 0);
        escrever(sys.resolve("class/thermal/thermal_zone4/type"), "ilegivel-thermal\n");
        escrever(sys.resolve("class/thermal/thermal_zone4/temp"), "lixo\n");

        assertThat(leitor().instantaneo().temperaturas()).extracting(LeiturasDoSistema.Temperatura::sensor)
                .containsExactly("soc", "bigcore0", "gpu", "npu");
    }

    private void zona(int n, String tipo, int miliGraus) throws IOException {
        Path z = sys.resolve("class/thermal/thermal_zone" + n);
        escrever(z.resolve("type"), tipo + "\n");
        escrever(z.resolve("temp"), miliGraus + "\n");
    }

    private void interfaceRede(String nome, boolean fisica, long rx, long tx) throws IOException {
        Path i = sys.resolve("class/net/" + nome);
        escrever(i.resolve("statistics/rx_bytes"), rx + "\n");
        escrever(i.resolve("statistics/tx_bytes"), tx + "\n");
        if (fisica) Files.createDirectories(i.resolve("device"));
    }

    private static void escrever(Path p, String conteudo) throws IOException {
        Files.createDirectories(p.getParent());
        Files.writeString(p, conteudo);
    }
}
