package br.edu.ifrs.qualiflying.dto;

import br.edu.ifrs.qualiflying.entity.NivelAtleta;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Dados de atualizacao de atleta. A senha e opcional; se informada, gera novo hash. */
public record AtletaUpdateRequest(
        @NotBlank(message = "nome e obrigatorio") @Size(max = 120) String nome,
        @NotBlank(message = "email e obrigatorio") @Email(message = "email invalido") @Size(max = 150) String email,
        @Size(min = 6, max = 72, message = "senha deve ter entre 6 e 72 caracteres") String senha,
        @Past(message = "dataNascimento deve estar no passado") LocalDate dataNascimento,
        @Positive(message = "peso deve ser positivo") Double peso,
        @Positive(message = "altura deve ser positiva") Double altura,
        @NotNull(message = "nivel e obrigatorio") NivelAtleta nivel,
        @Size(max = 255) String objetivo) {

    public AtletaUpdateRequest {
        email = email == null ? null : email.trim().toLowerCase(java.util.Locale.ROOT);
        if (senha != null && senha.isBlank()) {
            senha = null;
        }
    }
}
