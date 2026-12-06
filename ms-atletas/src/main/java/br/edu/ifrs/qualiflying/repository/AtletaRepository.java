package br.edu.ifrs.qualiflying.repository;

import br.edu.ifrs.qualiflying.entity.Atleta;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Optional;

@ApplicationScoped
public class AtletaRepository implements PanacheRepository<Atleta> {

    public Optional<Atleta> findByEmail(String email) {
        return find("email", email).firstResultOptional();
    }
}
