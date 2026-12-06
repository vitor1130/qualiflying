package br.edu.ifrs.qualiflying.service;

import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.ForbiddenException;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * Regras de acesso baseadas no JWT da requisicao: o claim {@code sub} e o id do usuario
 * (atleta ou treinador) no ms-atletas e {@code groups} contem ATLETA ou TREINADOR.
 */
@RequestScoped
public class ControleAcessoService {

    public static final String ATLETA = "ATLETA";
    public static final String TREINADOR = "TREINADOR";

    @Inject
    JsonWebToken jwt;

    @Inject
    SecurityIdentity identity;

    public boolean isTreinador() {
        return identity.hasRole(TREINADOR);
    }

    /** Id do usuario autenticado (claim {@code sub}). */
    public Long usuarioId() {
        String sub = jwt.getSubject();
        try {
            return Long.valueOf(sub);
        } catch (NumberFormatException | NullPointerException e) {
            throw new ForbiddenException("Token sem identificador de usuario valido");
        }
    }

    /**
     * Treinadores acessam dados de qualquer atleta; atletas acessam apenas os proprios
     * (claim {@code sub} do JWT igual ao {@code atletaId}).
     */
    public void verificarAcessoAoAtleta(Long atletaId) {
        if (isTreinador()) {
            return;
        }
        if (identity.hasRole(ATLETA) && String.valueOf(atletaId).equals(jwt.getSubject())) {
            return;
        }
        throw new ForbiddenException("Acesso negado aos dados do atleta " + atletaId);
    }
}
