package br.edu.ifrs.qualiflying.dto;

import java.util.List;

/** Evolucao mensal do atleta em ordem cronologica. */
public record EvolucaoResponse(Long atletaId, List<EvolucaoItem> meses) {
}
