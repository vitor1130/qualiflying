package br.edu.ifrs.qualiflying.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Dados de entrada de uma sessao realizada. O {@code paceMedio} nao e aceito do cliente:
 * e sempre calculado a partir de {@code tempo} (segundos) e {@code distancia} (km).
 */
public record SessaoRequest(
        @NotNull(message = "e obrigatorio") Long atletaId,
        @NotNull(message = "e obrigatorio") Long treinoId,
        @NotNull(message = "e obrigatoria") LocalDate data,
        @NotNull(message = "e obrigatoria") @Positive(message = "deve ser maior que zero") Double distancia,
        @NotNull(message = "e obrigatorio") @Positive(message = "deve ser maior que zero") Integer tempo,
        @Positive(message = "deve ser maior que zero") Integer frequenciaCardiaca,
        @PositiveOrZero(message = "nao pode ser negativo") Integer calorias,
        @Min(value = 1, message = "deve estar entre 1 e 10") @Max(value = 10, message = "deve estar entre 1 e 10") Integer percepcaoEsforco,
        @Size(max = 500, message = "deve ter no maximo 500 caracteres") String observacoes) {
}
