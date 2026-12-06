package br.edu.ifrs.qualiflying.repository;

import br.edu.ifrs.qualiflying.entity.ResumoDesempenho;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class ResumoDesempenhoRepository implements PanacheRepository<ResumoDesempenho> {

    public Optional<ResumoDesempenho> findByAtletaIdAndPeriodo(Long atletaId, String periodo) {
        return find("atletaId = ?1 and periodo = ?2", atletaId, periodo).firstResultOptional();
    }

    public long deleteByAtletaId(Long atletaId) {
        return delete("atletaId", atletaId);
    }

    /** Resumos mensais ("yyyy-MM") do atleta em ordem cronologica. */
    public List<ResumoDesempenho> listarMensais(Long atletaId) {
        return list("atletaId = ?1 and periodo <> ?2", Sort.by("periodo"), atletaId, ResumoDesempenho.PERIODO_GERAL);
    }
}
