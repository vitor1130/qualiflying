package br.edu.ifrs.qualiflying.dto;

import br.edu.ifrs.qualiflying.entity.Treinador;

/** Representacao de saida de treinador (sem senha). */
public record TreinadorResponse(Long id, String nome, String email, String especialidade) {

    public static TreinadorResponse from(Treinador t) {
        return new TreinadorResponse(t.id, t.nome, t.email, t.especialidade);
    }
}
