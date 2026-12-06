package br.edu.ifrs.qualiflying.dto;

/**
 * Indicadores de um mes ("yyyy-MM") e a variacao percentual em relacao ao mes anterior
 * ({@code null} no primeiro mes). Variacao de pace negativa significa que o atleta ficou mais rapido.
 */
public record EvolucaoItem(
        String periodo,
        Double distanciaTotal,
        Long tempoTotal,
        Double paceMedio,
        String paceFormatado,
        Integer treinosRealizados,
        Double maiorDistancia,
        Double variacaoPacePercentual,
        Double variacaoDistanciaPercentual) {
}
