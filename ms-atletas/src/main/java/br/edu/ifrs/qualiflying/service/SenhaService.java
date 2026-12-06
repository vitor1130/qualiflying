package br.edu.ifrs.qualiflying.service;

import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.enterprise.context.ApplicationScoped;

/** Encapsula o hash seguro de senhas com BCrypt. */
@ApplicationScoped
public class SenhaService {

    public String hash(String senhaEmTextoPuro) {
        return BcryptUtil.bcryptHash(senhaEmTextoPuro);
    }

    public boolean confere(String senhaEmTextoPuro, String hash) {
        if (senhaEmTextoPuro == null || hash == null) {
            return false;
        }
        return BcryptUtil.matches(senhaEmTextoPuro, hash);
    }
}
