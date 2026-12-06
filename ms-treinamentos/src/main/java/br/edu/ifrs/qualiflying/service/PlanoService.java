package br.edu.ifrs.qualiflying.service;

import br.edu.ifrs.qualiflying.client.AtletaGateway;
import br.edu.ifrs.qualiflying.dto.PlanoRequest;
import br.edu.ifrs.qualiflying.dto.PlanoResponse;
import br.edu.ifrs.qualiflying.entity.PlanoTreinamento;
import br.edu.ifrs.qualiflying.exception.RecursoNaoEncontradoException;
import br.edu.ifrs.qualiflying.exception.RegraNegocioException;
import br.edu.ifrs.qualiflying.repository.PlanoTreinamentoRepository;
import br.edu.ifrs.qualiflying.repository.TreinoRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

import java.util.List;
import java.util.Objects;

@ApplicationScoped
public class PlanoService {

    private static final Logger LOG = Logger.getLogger(PlanoService.class);

    @Inject
    PlanoTreinamentoRepository repository;

    @Inject
    TreinoRepository treinoRepository;

    @Inject
    ProvaService provaService;

    @Inject
    AtletaGateway atletaGateway;

    /**
     * Cria o plano. O atleta e validado no ms-atletas antes de persistir:
     * inexistente gera 422; ms-atletas indisponivel gera 503 e nada e salvo.
     */
    @Transactional
    public PlanoResponse criar(PlanoRequest req, Long treinadorId) {
        provaService.validarReferencia(req.provaId());
        atletaGateway.verificarAtletaExiste(req.atletaId());

        PlanoTreinamento p = new PlanoTreinamento();
        p.treinadorId = treinadorId;
        aplicar(p, req);
        repository.persist(p);
        LOG.infof("Plano criado id=%d atletaId=%d treinadorId=%d", p.id, p.atletaId, p.treinadorId);
        return PlanoResponse.from(p);
    }

    public PlanoResponse buscar(Long id) {
        return PlanoResponse.from(buscarEntidade(id));
    }

    public List<PlanoResponse> listarPorAtleta(Long atletaId) {
        return repository.findByAtletaId(atletaId).stream().map(PlanoResponse::from).toList();
    }

    /** Lista os planos da prova; se {@code atletaId} for informado, filtra pelos planos desse atleta. */
    public List<PlanoResponse> listarPorProva(Long provaId, Long atletaId) {
        provaService.garantirExiste(provaId);
        List<PlanoTreinamento> planos = atletaId == null
                ? repository.findByProvaId(provaId)
                : repository.findByProvaIdAndAtletaId(provaId, atletaId);
        return planos.stream().map(PlanoResponse::from).toList();
    }

    /** Atualiza o plano; o ms-atletas so e consultado quando o {@code atletaId} muda. */
    @Transactional
    public PlanoResponse atualizar(Long id, PlanoRequest req) {
        PlanoTreinamento p = buscarEntidade(id);
        provaService.validarReferencia(req.provaId());
        if (!Objects.equals(p.atletaId, req.atletaId())) {
            atletaGateway.verificarAtletaExiste(req.atletaId());
        }
        aplicar(p, req);
        LOG.infof("Plano atualizado id=%d", p.id);
        return PlanoResponse.from(p);
    }

    /** Remove o plano e todos os treinos vinculados a ele. */
    @Transactional
    public void remover(Long id) {
        PlanoTreinamento p = buscarEntidade(id);
        long treinos = treinoRepository.deleteByPlanoId(p.id);
        repository.delete(p);
        LOG.infof("Plano removido id=%d (treinos removidos=%d)", id, treinos);
    }

    /** Id do atleta dono do plano (404 se o plano nao existir). */
    public Long atletaDoPlano(Long planoId) {
        return buscarEntidade(planoId).atletaId;
    }

    /** Usado quando o plano e referenciado no corpo: inexistente gera 422. */
    public void validarReferencia(Long planoId) {
        if (repository.findByIdOptional(planoId).isEmpty()) {
            throw new RegraNegocioException("Plano informado nao existe: " + planoId);
        }
    }

    private static void aplicar(PlanoTreinamento p, PlanoRequest req) {
        p.atletaId = req.atletaId();
        p.provaId = req.provaId();
        p.nome = req.nome();
        p.objetivo = req.objetivo();
        p.dataInicio = req.dataInicio();
        p.dataFim = req.dataFim();
        p.status = req.status();
    }

    private PlanoTreinamento buscarEntidade(Long id) {
        return repository.findByIdOptional(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Plano nao encontrado: " + id));
    }
}
