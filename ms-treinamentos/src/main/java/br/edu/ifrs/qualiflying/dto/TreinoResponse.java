package br.edu.ifrs.qualiflying.dto;

import br.edu.ifrs.qualiflying.entity.StatusTreino;
import br.edu.ifrs.qualiflying.entity.TipoTreino;
import br.edu.ifrs.qualiflying.entity.Treino;

import java.time.LocalDate;

public record TreinoResponse(
        Long id,
        Long planoId,
        LocalDate data,
        TipoTreino tipo,
        Double distancia,
        Integer duracao,
        String paceAlvo,
        String descricao,
        StatusTreino status) {

    public static TreinoResponse from(Treino t) {
        return new TreinoResponse(t.id, t.planoId, t.data, t.tipo, t.distancia, t.duracao, t.paceAlvo,
                t.descricao, t.status);
    }
}
