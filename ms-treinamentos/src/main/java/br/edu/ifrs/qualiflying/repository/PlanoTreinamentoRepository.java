package br.edu.ifrs.qualiflying.repository;

import br.edu.ifrs.qualiflying.entity.PlanoTreinamento;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class PlanoTreinamentoRepository implements PanacheRepository<PlanoTreinamento> {

    public List<PlanoTreinamento> findByAtletaId(Long atletaId) {
        return list("atletaId", Sort.by("id"), atletaId);
    }

    public List<PlanoTreinamento> findByProvaId(Long provaId) {
        return list("provaId", Sort.by("id"), provaId);
    }

    public List<PlanoTreinamento> findByProvaIdAndAtletaId(Long provaId, Long atletaId) {
        return list("provaId = ?1 and atletaId = ?2", Sort.by("id"), provaId, atletaId);
    }
}
