package br.edu.ifrs.qualiflying.service;

import br.edu.ifrs.qualiflying.exception.EmailJaCadastradoException;
import br.edu.ifrs.qualiflying.repository.AtletaRepository;
import br.edu.ifrs.qualiflying.repository.TreinadorRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.Locale;

/**
 * Garante a unicidade de e-mail entre as tabelas de atletas e treinadores,
 * evitando ambiguidade no login.
 */
@ApplicationScoped
public class EmailService {

    @Inject
    AtletaRepository atletaRepository;

    @Inject
    TreinadorRepository treinadorRepository;

    public static String normalizar(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Lanca {@link EmailJaCadastradoException} se o e-mail ja pertence a outro usuario.
     *
     * @param atletaIdAtual    id do atleta sendo atualizado (ou null)
     * @param treinadorIdAtual id do treinador sendo atualizado (ou null)
     */
    public void validarDisponivel(String email, Long atletaIdAtual, Long treinadorIdAtual) {
        boolean usadoPorAtleta = atletaRepository.findByEmail(email)
                .filter(a -> !a.id.equals(atletaIdAtual))
                .isPresent();
        boolean usadoPorTreinador = treinadorRepository.findByEmail(email)
                .filter(t -> !t.id.equals(treinadorIdAtual))
                .isPresent();
        if (usadoPorAtleta || usadoPorTreinador) {
            throw new EmailJaCadastradoException("E-mail ja cadastrado: " + email);
        }
    }
}
