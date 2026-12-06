package br.edu.ifrs.qualiflying.service;

import br.edu.ifrs.qualiflying.dto.TreinoRequest;
import br.edu.ifrs.qualiflying.dto.TreinoResponse;
import br.edu.ifrs.qualiflying.entity.Treino;
import br.edu.ifrs.qualiflying.exception.RecursoNaoEncontradoException;
import br.edu.ifrs.qualiflying.repository.TreinoRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

import java.util.List;

@ApplicationScoped
public class TreinoService {

    private static final Logger LOG = Logger.getLogger(TreinoService.class);

    @Inject
    TreinoRepository repository;

    @Inject
    PlanoService planoService;

    @Transactional
    public TreinoResponse criar(TreinoRequest req) {
        planoService.validarReferencia(req.planoId());
        Treino t = new Treino();
        aplicar(t, req);
        repository.persist(t);
        LOG.infof("Treino criado id=%d planoId=%d", t.id, t.planoId);
        return TreinoResponse.from(t);
    }

    public TreinoResponse buscar(Long id) {
        return TreinoResponse.from(buscarEntidade(id));
    }

    public List<TreinoResponse> listarPorPlano(Long planoId) {
        return repository.findByPlanoId(planoId).stream().map(TreinoResponse::from).toList();
    }

    @Transactional
    public TreinoResponse atualizar(Long id, TreinoRequest req) {
        Treino t = buscarEntidade(id);
        planoService.validarReferencia(req.planoId());
        aplicar(t, req);
        LOG.infof("Treino atualizado id=%d", t.id);
        return TreinoResponse.from(t);
    }

    @Transactional
    public void remover(Long id) {
        if (!repository.deleteById(id)) {
            throw naoEncontrado(id);
        }
        LOG.infof("Treino removido id=%d", id);
    }

    private static void aplicar(Treino t, TreinoRequest req) {
        t.planoId = req.planoId();
        t.data = req.data();
        t.tipo = req.tipo();
        t.distancia = req.distancia();
        t.duracao = req.duracao();
        t.paceAlvo = req.paceAlvo();
        t.descricao = req.descricao();
        t.status = req.status();
    }

    private Treino buscarEntidade(Long id) {
        return repository.findByIdOptional(id).orElseThrow(() -> naoEncontrado(id));
    }

    private static RecursoNaoEncontradoException naoEncontrado(Long id) {
        return new RecursoNaoEncontradoException("Treino nao encontrado: " + id);
    }
}
