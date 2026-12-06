package br.edu.ifrs.qualiflying.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Projecao minima do atleta retornado pelo ms-atletas ({@code GET /atletas/{id}}). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AtletaDTO(Long id, String nome, String email) {
}
