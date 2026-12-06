package br.edu.ifrs.qualiflying.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dados de entrada para cadastro de treinador. */
public record TreinadorRequest(
        @NotBlank(message = "nome e obrigatorio") @Size(max = 120) String nome,
        @NotBlank(message = "email e obrigatorio") @Email(message = "email invalido") @Size(max = 150) String email,
        @NotBlank(message = "senha e obrigatoria") @Size(min = 6, max = 72, message = "senha deve ter entre 6 e 72 caracteres") String senha,
        @Size(max = 120) String especialidade) {

    public TreinadorRequest {
        email = email == null ? null : email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
