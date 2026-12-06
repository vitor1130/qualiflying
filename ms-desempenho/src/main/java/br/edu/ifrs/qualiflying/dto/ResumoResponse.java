package br.edu.ifrs.qualiflying.dto;

import br.edu.ifrs.qualiflying.entity.ResumoDesempenho;
import br.edu.ifrs.qualiflying.service.CalculoDesempenho;

public record ResumoResponse(
        Long id,
        Long atletaId,
        String periodo,
        Double distanciaTotal,
        Long tempoTotal,
        Double paceMedio,
        String paceFormatado,
        Integer treinosRealizados,
        Double maiorDistancia) {

    public static ResumoResponse from(ResumoDesempenho r) {
        return new ResumoResponse(r.id, r.atletaId, r.periodo, r.distanciaTotal, r.tempoTotal, r.paceMedio,
                CalculoDesempenho.formatarPace(r.paceMedio), r.treinosRealizados, r.maiorDistancia);
    }

    /** Resumo zerado para atleta sem sessoes registradas. */
    public static ResumoResponse vazio(Long atletaId, String periodo) {
        return new ResumoResponse(null, atletaId, periodo, 0.0, 0L, 0.0,
                CalculoDesempenho.formatarPace(0.0), 0, 0.0);
    }
}
