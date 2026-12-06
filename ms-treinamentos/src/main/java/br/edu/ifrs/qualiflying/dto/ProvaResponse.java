package br.edu.ifrs.qualiflying.dto;

import br.edu.ifrs.qualiflying.entity.Prova;

import java.time.LocalDate;

public record ProvaResponse(Long id, String nome, LocalDate data, Double distancia, String local, String objetivo) {

    public static ProvaResponse from(Prova p) {
        return new ProvaResponse(p.id, p.nome, p.data, p.distancia, p.local, p.objetivo);
    }
}
