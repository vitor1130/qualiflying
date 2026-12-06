package br.edu.ifrs.qualiflying.service;

import br.edu.ifrs.qualiflying.dto.LoginRequest;
import br.edu.ifrs.qualiflying.dto.TokenResponse;
import br.edu.ifrs.qualiflying.entity.Atleta;
import br.edu.ifrs.qualiflying.entity.Role;
import br.edu.ifrs.qualiflying.entity.Treinador;
import br.edu.ifrs.qualiflying.exception.CredenciaisInvalidasException;
import br.edu.ifrs.qualiflying.repository.AtletaRepository;
import br.edu.ifrs.qualiflying.repository.TreinadorRepository;
import io.smallrye.jwt.build.Jwt;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.util.Optional;
import java.util.Set;

/** Autentica atletas e treinadores e emite tokens JWT assinados (RS256). */
@ApplicationScoped
public class AuthService {

    private static final Logger LOG = Logger.getLogger(AuthService.class);
    private static final String MENSAGEM_INVALIDA = "E-mail ou senha invalidos";

    @Inject
    AtletaRepository atletaRepository;

    @Inject
    TreinadorRepository treinadorRepository;

    @Inject
    SenhaService senhaService;

    @ConfigProperty(name = "smallrye.jwt.new-token.issuer")
    String issuer;

    @ConfigProperty(name = "smallrye.jwt.new-token.lifespan")
    long lifespan;

    public TokenResponse login(LoginRequest req) {
        String email = EmailService.normalizar(req.email());

        Optional<Atleta> atleta = atletaRepository.findByEmail(email);
        if (atleta.isPresent()) {
            Atleta a = atleta.get();
            validarSenha(req.senha(), a.senha);
            return gerarToken(a.id, a.email, a.nome, Role.ATLETA);
        }

        Optional<Treinador> treinador = treinadorRepository.findByEmail(email);
        if (treinador.isPresent()) {
            Treinador t = treinador.get();
            validarSenha(req.senha(), t.senha);
            return gerarToken(t.id, t.email, t.nome, Role.TREINADOR);
        }

        throw new CredenciaisInvalidasException(MENSAGEM_INVALIDA);
    }

    private void validarSenha(String senha, String hash) {
        if (!senhaService.confere(senha, hash)) {
            throw new CredenciaisInvalidasException(MENSAGEM_INVALIDA);
        }
    }

    private TokenResponse gerarToken(Long id, String email, String nome, Role role) {
        String token = Jwt.issuer(issuer)
                .upn(email)
                .subject(String.valueOf(id))
                .groups(Set.of(role.name()))
                .claim("nome", nome)
                .expiresIn(lifespan)
                .sign();
        LOG.infof("Login efetuado: usuarioId=%d role=%s", id, role);
        return TokenResponse.bearer(token, lifespan, role.name(), id);
    }
}
