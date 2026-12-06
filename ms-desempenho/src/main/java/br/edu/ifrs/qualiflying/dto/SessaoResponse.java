package br.edu.ifrs.qualiflying.dto;

import br.edu.ifrs.qualiflying.entity.SessaoTreino;
import br.edu.ifrs.qualiflying.service.CalculoDesempenho;

import java.time.LocalDate;

public record SessaoResponse(
        Long id,
        Long atletaId,
        Long treinoId,
        LocalDate data,
        Double distancia,
        Integer tempo,
        Double paceMedio,
        String paceFormatado,
        Integer frequenciaCardiaca,
        Integer calorias,
        Integer percepcaoEsforco,
        String observacoes) {

    public static SessaoResponse from(SessaoTreino s) {
        return new SessaoResponse(s.id, s.atletaId, s.treinoId, s.data, s.distancia, s.tempo, s.paceMedio,
                CalculoDesempenho.formatarPace(s.paceMedio), s.frequenciaCardiaca, s.calorias,
                s.percepcaoEsforco, s.observacoes);
    }
}
