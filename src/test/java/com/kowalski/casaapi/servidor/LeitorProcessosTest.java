package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.config.monitor.ProcessosProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LeitorProcessosTest {

    private static final String ID = "a".repeat(64);

    @TempDir Path raiz;

    @Test
    void leProcessosDoProcDoHost() throws IOException {
        escreverProcGeral("cpu  100 0 100 800 0 0 0 0 0 0\ncpu0 50 0 50 400 0 0 0 0 0 0\n");
        escreverProcesso(1, "1 (systemd) S 0 1 1 0 -1 0 0 0 0 0 30 20 0 0 20 0 1 0 1 1000 10",
                "systemd\0--system\0", "0::/init.scope", 0);
        escreverProcesso(42, "42 (java (app)) R 1 42 42 0 -1 0 0 0 0 0 500 100 0 0 20 0 30 0 5 2000 20",
                "java\0-jar\0app.jar\0--senha=segredo123\0", "0::/system.slice/docker-" + ID + ".scope", 1000);
        escreverProcesso(7, "7 (kworker/0:1) I 2 0 0 0 -1 0 0 0 0 0 0 0 0 0 20 0 1 0 2 0 0", "", "0::/", 0);
        Files.writeString(raiz.resolve("passwd"), "root:x:0:0::/root:/bin/bash\napp:x:1000:1000::/home/app:/bin/sh\n");

        LeitorProcessos leitor = new LeitorProcessos(new ProcessosProperties(raiz.resolve("proc").toString(),
                raiz.resolve("passwd").toString()));
        LeitorProcessos.Amostra amostra = leitor.ler();

        assertThat(leitor.habilitado()).isTrue();
        assertThat(amostra.carga()).containsExactly(0.5, 0.75, 1.0);
        assertThat(amostra.uptimeSegundos()).isEqualTo(3600.5);
        assertThat(amostra.processos()).hasSize(3);
        LeitorProcessos.Processo java = amostra.processos().stream().filter(p -> p.pid() == 42).findFirst().orElseThrow();
        assertThat(java.nome()).isEqualTo("java (app)");
        assertThat(java.estado()).isEqualTo("R");
        assertThat(java.jiffies()).isEqualTo(600);
        assertThat(java.threads()).isEqualTo(30);
        assertThat(java.memoriaBytes()).isEqualTo(2048L * 1024);
        assertThat(java.uid()).isEqualTo(1000);
        assertThat(java.containerId()).isEqualTo(ID);
        assertThat(java.comando()).isEqualTo("java -jar app.jar --senha=***").doesNotContain("segredo123");
        LeitorProcessos.Processo kworker = amostra.processos().stream().filter(p -> p.pid() == 7).findFirst().orElseThrow();
        assertThat(kworker.kernel()).isTrue();
        assertThat(kworker.comando()).isNull();
        assertThat(leitor.usuarios()).containsEntry(0, "root").containsEntry(1000, "app");
    }

    @Test
    void mascaraOsFormatosComunsDeSenhaNaLinhaDeComando() {
        assertThat(LeitorProcessos.mascararSegredos("app --senha=s1 --password s2 -token:s3 API_KEY=s4"))
                .isEqualTo("app --senha=*** --password *** -token:*** API_KEY=***");
        assertThat(LeitorProcessos.mascararSegredos(
                "env DB_PASSWORD=s7 GITHUB_TOKEN=s8 JWT_SECRET=s9 app --dbPassword=s10"))
                .isEqualTo("env DB_PASSWORD=*** GITHUB_TOKEN=*** JWT_SECRET=*** app --dbPassword=***");
        assertThat(LeitorProcessos.mascararSegredos("curl -H Authorization: Bearer abc.def"))
                .doesNotContain("abc.def");
        assertThat(LeitorProcessos.mascararSegredos("java -jar app.jar postgres://casa:s5@db:5432/casa"))
                .isEqualTo("java -jar app.jar postgres://casa:***@db:5432/casa");
        assertThat(LeitorProcessos.mascararSegredos("mysql -u root -ps6 casa")).isEqualTo("mysql -u root -p*** casa");
        assertThat(LeitorProcessos.mascararSegredos("docker-proxy -proto tcp -host-port 8080"))
                .isEqualTo("docker-proxy -proto tcp -host-port 8080");
    }

    @Test
    void semCaminhoFicaDesligado() {
        assertThat(new LeitorProcessos(new ProcessosProperties(null, null)).habilitado()).isFalse();
    }

    @Test
    void calculaCpuDoProcessoEntreDuasLeituras() {
        var antes = amostra(0, List.of(new LeiturasDoSistema.CpuTempos(1000, 800, 0), new LeiturasDoSistema.CpuTempos(500, 400, 0)),
                List.of(processo(42, 100, "S", ID)));
        var depois = amostra(2_000_000_000L,
                List.of(new LeiturasDoSistema.CpuTempos(1200, 900, 0), new LeiturasDoSistema.CpuTempos(600, 420, 0)),
                List.of(processo(42, 250, "R", ID), processo(99, 10, "S", null)));

        ServidorProcessosResponse r = ProcessosService.montar(antes, depois, Map.of(1000, "app"),
                Map.of(ID, "casa-api"), LocalDateTime.of(2026, 12, 2, 10, 0));

        assertThat(r.cpuPct()).isEqualTo(50.0);
        assertThat(r.nucleosPct()).containsExactly(80.0);
        assertThat(r.memoriaTotal()).isEqualTo(1000);
        assertThat(r.memoriaUsada()).isEqualTo(600);
        assertThat(r.swapUsada()).isEqualTo(10);
        assertThat(r.tarefas()).isEqualTo(2);
        assertThat(r.rodando()).isEqualTo(1);
        ServidorProcessosResponse.Processo primeiro = r.processos().getFirst();
        assertThat(primeiro.pid()).isEqualTo(42);
        assertThat(primeiro.cpuPct()).isEqualTo(75.0);
        assertThat(primeiro.container()).isEqualTo("casa-api");
        assertThat(primeiro.usuario()).isEqualTo("app");
        assertThat(primeiro.memoriaPct()).isEqualTo(10.0);
        assertThat(r.processos().get(1).cpuPct()).isZero();
    }

    private static LeitorProcessos.Amostra amostra(long nanos, List<LeiturasDoSistema.CpuTempos> cpus,
                                                   List<LeitorProcessos.Processo> processos) {
        return new LeitorProcessos.Amostra(nanos, cpus,
                Map.of("MemTotal", 1000L, "MemAvailable", 400L, "SwapTotal", 100L, "SwapFree", 90L),
                List.of(0.1, 0.2, 0.3), 60, processos);
    }

    private static LeitorProcessos.Processo processo(int pid, long jiffies, String estado, String container) {
        return new LeitorProcessos.Processo(pid, 1, "p" + pid, estado, jiffies, 100, 200, 20, 0, 1, 1000,
                container, "p" + pid, false);
    }

    private void escreverProcGeral(String stat) throws IOException {
        Path proc = Files.createDirectories(raiz.resolve("proc"));
        Files.writeString(proc.resolve("stat"), stat);
        Files.writeString(proc.resolve("meminfo"), "MemTotal: 1000 kB\nMemFree: 100 kB\nMemAvailable: 400 kB\n");
        Files.writeString(proc.resolve("loadavg"), "0.50 0.75 1.00 2/300 1234\n");
        Files.writeString(proc.resolve("uptime"), "3600.50 7000.00\n");
    }

    private void escreverProcesso(int pid, String stat, String cmdline, String cgroup, int uid) throws IOException {
        Path dir = Files.createDirectories(raiz.resolve("proc").resolve(String.valueOf(pid)));
        Files.writeString(dir.resolve("stat"), stat + "\n");
        Files.writeString(dir.resolve("status"), "Name:\tx\nUid:\t" + uid + "\t" + uid + "\t" + uid + "\t" + uid
                + "\nVmSize:\t4096 kB\nVmRSS:\t2048 kB\n");
        Files.write(dir.resolve("cmdline"), cmdline.getBytes(StandardCharsets.UTF_8));
        Files.writeString(dir.resolve("cgroup"), cgroup + "\n");
    }
}
