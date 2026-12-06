package br.edu.ifrs.qualiflying.dto;

import java.time.LocalDateTime;

/** Corpo padrao de erro devolvido pela API. */
public record ErroResponse(int status, String mensagem, LocalDateTime timestamp) {

    public static ErroResponse of(int status, String mensagem) {
        return new ErroResponse(status, mensagem, LocalDateTime.now());
    }
}
