package br.edu.ifrs.qualiflying.dto;

import br.edu.ifrs.qualiflying.entity.StatusTreino;
import br.edu.ifrs.qualiflying.entity.TipoTreino;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Dados de entrada para criacao/atualizacao de treino prescrito.
 * {@code distancia} em km, {@code duracao} em minutos e {@code paceAlvo} no formato mm:ss.
 * Se {@code status} for omitido, assume {@link StatusTreino#PLANEJADO}.
 */
public record TreinoRequest(
        @NotNull(message = "planoId e obrigatorio") @Positive(message = "planoId deve ser positivo") Long planoId,
        @NotNull(message = "data e obrigatoria") LocalDate data,
        @NotNull(message = "tipo e obrigatorio") TipoTreino tipo,
        @Positive(message = "distancia deve ser positiva") Double distancia,
        @Positive(message = "duracao deve ser positiva") Integer duracao,
        @Pattern(regexp = "^[0-5]?\\d:[0-5]\\d$", message = "paceAlvo deve estar no formato mm:ss") String paceAlvo,
        @Size(max = 500) String descricao,
        StatusTreino status) {

    public TreinoRequest {
        paceAlvo = paceAlvo == null || paceAlvo.isBlank() ? null : paceAlvo.trim();
        descricao = descricao == null ? null : descricao.trim();
        status = status == null ? StatusTreino.PLANEJADO : status;
    }
}
