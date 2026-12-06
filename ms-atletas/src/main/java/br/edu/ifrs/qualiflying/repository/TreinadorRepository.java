package br.edu.ifrs.qualiflying.repository;

import br.edu.ifrs.qualiflying.entity.Treinador;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Optional;

@ApplicationScoped
public class TreinadorRepository implements PanacheRepository<Treinador> {

    public Optional<Treinador> findByEmail(String email) {
        return find("email", email).firstResultOptional();
    }
}
