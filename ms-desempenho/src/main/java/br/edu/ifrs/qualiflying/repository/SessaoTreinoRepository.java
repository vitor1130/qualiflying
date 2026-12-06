package br.edu.ifrs.qualiflying.repository;

import br.edu.ifrs.qualiflying.entity.SessaoTreino;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class SessaoTreinoRepository implements PanacheRepository<SessaoTreino> {

    public List<SessaoTreino> findByAtletaId(Long atletaId) {
        return list("atletaId", Sort.by("data").and("id"), atletaId);
    }
}
