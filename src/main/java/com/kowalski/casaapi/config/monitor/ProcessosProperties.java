package com.kowalski.casaapi.config.monitor;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "monitor.processos")
public record ProcessosProperties(String procPath, String passwdArquivo) {

    public ProcessosProperties {
        procPath = vazio(procPath) ? null : procPath.trim();
        passwdArquivo = vazio(passwdArquivo) ? null : passwdArquivo.trim();
    }

    public boolean habilitado() {
        return procPath != null;
    }

    private static boolean vazio(String s) {
        return s == null || s.isBlank();
    }
}
