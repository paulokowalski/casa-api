package com.kowalski.casaapi.compra;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Builder
@Getter
@Setter
@Table
@AllArgsConstructor
@RequiredArgsConstructor
public class TipoLancamento {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String nome;

    @Column(name = "dia_vencimento")
    private Integer diaVencimento;

}
