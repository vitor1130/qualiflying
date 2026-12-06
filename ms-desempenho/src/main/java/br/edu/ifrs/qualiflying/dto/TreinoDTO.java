package br.edu.ifrs.qualiflying.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;

/** Subconjunto do {@code TreinoResponse} devolvido pelo ms-treinamentos em {@code GET /treinos/{id}}. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TreinoDTO(
        Long id,
        Long planoId,
        LocalDate data,
        String tipo,
        Double distancia,
        Integer duracao,
        String paceAlvo,
        String status) {
}
