package br.edu.ifrs.qualiflying.service;

import br.edu.ifrs.qualiflying.dto.ProvaRequest;
import br.edu.ifrs.qualiflying.dto.ProvaResponse;
import br.edu.ifrs.qualiflying.entity.Prova;
import br.edu.ifrs.qualiflying.exception.RecursoNaoEncontradoException;
import br.edu.ifrs.qualiflying.exception.RegraNegocioException;
import br.edu.ifrs.qualiflying.repository.ProvaRepository;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

import java.util.List;

@ApplicationScoped
public class ProvaService {

    private static final Logger LOG = Logger.getLogger(ProvaService.class);

    @Inject
    ProvaRepository repository;

    @Transactional
    public ProvaResponse criar(ProvaRequest req) {
        Prova p = new Prova();
        p.nome = req.nome();
        p.data = req.data();
        p.distancia = req.distancia();
        p.local = req.local();
        p.objetivo = req.objetivo();
        repository.persist(p);
        LOG.infof("Prova criada id=%d", p.id);
        return ProvaResponse.from(p);
    }

    public List<ProvaResponse> listar() {
        return repository.listAll(Sort.by("data").and("id")).stream().map(ProvaResponse::from).toList();
    }

    /** Usado quando a prova e o recurso do path: inexistente gera 404. */
    public void garantirExiste(Long id) {
        if (repository.findByIdOptional(id).isEmpty()) {
            throw new RecursoNaoEncontradoException("Prova nao encontrada: " + id);
        }
    }

    /** Usado quando a prova e referenciada no corpo: inexistente gera 422. */
    public void validarReferencia(Long id) {
        if (id != null && repository.findByIdOptional(id).isEmpty()) {
            throw new RegraNegocioException("Prova informada nao existe: " + id);
        }
    }
}
