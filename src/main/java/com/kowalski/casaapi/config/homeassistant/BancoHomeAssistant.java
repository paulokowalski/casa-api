package com.kowalski.casaapi.config.homeassistant;

import com.zaxxer.hikari.HikariDataSource;

import javax.sql.DataSource;

public record BancoHomeAssistant(DataSource dataSource) implements AutoCloseable {

    @Override
    public void close() {
        if (dataSource instanceof HikariDataSource hikari) hikari.close();
    }
}
