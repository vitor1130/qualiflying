package br.edu.ifrs.qualiflying.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Dados de entrada para cadastro de prova ({@code distancia} em km). */
public record ProvaRequest(
        @NotBlank(message = "nome e obrigatorio") @Size(max = 120) String nome,
        @NotNull(message = "data e obrigatoria") LocalDate data,
        @NotNull(message = "distancia e obrigatoria") @Positive(message = "distancia deve ser positiva") Double distancia,
        @Size(max = 150) String local,
        @Size(max = 255) String objetivo) {

    public ProvaRequest {
        nome = nome == null ? null : nome.trim();
        local = local == null ? null : local.trim();
        objetivo = objetivo == null ? null : objetivo.trim();
    }
}
