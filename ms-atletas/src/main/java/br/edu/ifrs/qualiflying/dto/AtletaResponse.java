package br.edu.ifrs.qualiflying.dto;

import br.edu.ifrs.qualiflying.entity.Atleta;
import br.edu.ifrs.qualiflying.entity.NivelAtleta;

import java.time.LocalDate;

/** Representacao de saida de atleta (sem senha). */
public record AtletaResponse(
        Long id,
        String nome,
        String email,
        LocalDate dataNascimento,
        Double peso,
        Double altura,
        NivelAtleta nivel,
        String objetivo) {

    public static AtletaResponse from(Atleta a) {
        return new AtletaResponse(a.id, a.nome, a.email, a.dataNascimento, a.peso, a.altura, a.nivel, a.objetivo);
    }
}
