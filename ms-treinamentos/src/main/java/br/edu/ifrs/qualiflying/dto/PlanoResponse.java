package br.edu.ifrs.qualiflying.dto;

import br.edu.ifrs.qualiflying.entity.PlanoTreinamento;
import br.edu.ifrs.qualiflying.entity.StatusPlano;

import java.time.LocalDate;

public record PlanoResponse(
        Long id,
        Long atletaId,
        Long treinadorId,
        Long provaId,
        String nome,
        String objetivo,
        LocalDate dataInicio,
        LocalDate dataFim,
        StatusPlano status) {

    public static PlanoResponse from(PlanoTreinamento p) {
        return new PlanoResponse(p.id, p.atletaId, p.treinadorId, p.provaId, p.nome, p.objetivo,
                p.dataInicio, p.dataFim, p.status);
    }
}
