package com.kowalski.casaapi.geracao;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface GeracaoSolarMensalRepository extends JpaRepository<GeracaoSolarMensal, LocalDate> {

    List<GeracaoSolarMensal> findByMesBetweenOrderByMes(LocalDate inicio, LocalDate fim);
}
