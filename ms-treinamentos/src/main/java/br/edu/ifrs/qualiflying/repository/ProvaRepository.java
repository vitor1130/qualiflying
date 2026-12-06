package br.edu.ifrs.qualiflying.repository;

import br.edu.ifrs.qualiflying.entity.Prova;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class ProvaRepository implements PanacheRepository<Prova> {
}
