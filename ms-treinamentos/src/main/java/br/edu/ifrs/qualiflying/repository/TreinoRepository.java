package br.edu.ifrs.qualiflying.repository;

import br.edu.ifrs.qualiflying.entity.Treino;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class TreinoRepository implements PanacheRepository<Treino> {

    public List<Treino> findByPlanoId(Long planoId) {
        return list("planoId", Sort.by("data").and("id"), planoId);
    }

    public long deleteByPlanoId(Long planoId) {
        return delete("planoId", planoId);
    }
}
