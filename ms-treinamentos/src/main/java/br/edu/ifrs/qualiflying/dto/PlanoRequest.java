package br.edu.ifrs.qualiflying.dto;

import br.edu.ifrs.qualiflying.entity.StatusPlano;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Dados de entrada para criacao/atualizacao de plano de treinamento.
 * O {@code treinadorId} nao faz parte do corpo: e obtido do claim {@code sub} do JWT.
 * Se {@code status} for omitido, assume {@link StatusPlano#ATIVO}.
 */
public record PlanoRequest(
        @NotNull(message = "atletaId e obrigatorio") @Positive(message = "atletaId deve ser positivo") Long atletaId,
        @Positive(message = "provaId deve ser positivo") Long provaId,
        @NotBlank(message = "nome e obrigatorio") @Size(max = 120) String nome,
        @Size(max = 255) String objetivo,
        @NotNull(message = "dataInicio e obrigatoria") LocalDate dataInicio,
        @NotNull(message = "dataFim e obrigatoria") LocalDate dataFim,
        StatusPlano status) {

    public PlanoRequest {
        nome = nome == null ? null : nome.trim();
        objetivo = objetivo == null ? null : objetivo.trim();
        status = status == null ? StatusPlano.ATIVO : status;
    }

    @JsonIgnore
    @AssertTrue(message = "dataFim nao pode ser anterior a dataInicio")
    public boolean isPeriodoValido() {
        return dataInicio == null || dataFim == null || !dataFim.isBefore(dataInicio);
    }
}
