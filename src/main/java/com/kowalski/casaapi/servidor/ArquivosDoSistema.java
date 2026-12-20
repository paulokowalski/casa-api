package com.kowalski.casaapi.servidor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ArquivosDoSistema {

    private ArquivosDoSistema() {
    }

    static List<String> linhasOuVazio(Path p) {
        try {
            return Files.readAllLines(p, StandardCharsets.UTF_8);
        } catch (IOException _) {
            return List.of();
        }
    }

    static List<Path> numerados(Path dir, Pattern padrao) {
        return ordenados(dir).stream()
                .filter(p -> padrao.matcher(p.getFileName().toString()).matches())
                .sorted(Comparator.comparingInt(p -> numeroNoNome(padrao, p)))
                .toList();
    }

    private static int numeroNoNome(Pattern padrao, Path p) {
        Matcher m = padrao.matcher(p.getFileName().toString());
        return m.matches() ? Integer.parseInt(m.group(1)) : Integer.MAX_VALUE;
    }

    static List<Path> ordenados(Path dir) {
        List<Path> itens = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir)) {
            ds.forEach(itens::add);
        } catch (IOException _) {
            return itens;
        }
        itens.sort(Comparator.comparing(p -> p.getFileName().toString()));
        return itens;
    }

    static List<String> linhas(Path p) {
        try {
            return Files.readAllLines(p, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler " + p, e);
        }
    }

    static String texto(Path p) {
        return String.join("\n", linhas(p)).trim();
    }

    static Optional<String> textoSeExistir(Path p) {
        try {
            String s = new String(Files.readAllBytes(p), StandardCharsets.UTF_8).replace("\0", "").trim();
            return s.isEmpty() ? Optional.empty() : Optional.of(s);
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    static Optional<Long> numero(Path p) {
        return textoSeExistir(p).flatMap(s -> {
            try {
                return Optional.of(Long.parseLong(s));
            } catch (NumberFormatException _) {
                return Optional.empty();
            }
        });
    }
}
