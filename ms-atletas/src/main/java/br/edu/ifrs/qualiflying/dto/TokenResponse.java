package br.edu.ifrs.qualiflying.dto;

/**
 * Resposta do login.
 *
 * @param token     JWT assinado
 * @param tipo      sempre "Bearer"
 * @param expiresIn validade em segundos
 * @param role      ATLETA ou TREINADOR
 * @param usuarioId id do atleta ou do treinador autenticado
 */
public record TokenResponse(String token, String tipo, long expiresIn, String role, Long usuarioId) {

    public static final String TIPO_BEARER = "Bearer";

    public static TokenResponse bearer(String token, long expiresIn, String role, Long usuarioId) {
        return new TokenResponse(token, TIPO_BEARER, expiresIn, role, usuarioId);
    }
}
