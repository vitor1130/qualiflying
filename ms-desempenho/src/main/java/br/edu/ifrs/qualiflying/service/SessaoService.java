package br.edu.ifrs.qualiflying.service;

import br.edu.ifrs.qualiflying.client.TreinoGateway;
import br.edu.ifrs.qualiflying.dto.SessaoRequest;
import br.edu.ifrs.qualiflying.dto.SessaoResponse;
import br.edu.ifrs.qualiflying.entity.SessaoTreino;
import br.edu.ifrs.qualiflying.exception.RecursoNaoEncontradoException;
import br.edu.ifrs.qualiflying.repository.SessaoTreinoRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.ForbiddenException;
import org.jboss.logging.Logger;

import java.util.List;

/**
 * CRUD de sessoes realizadas. O treino referenciado e validado no ms-treinamentos
 * (via {@link TreinoGateway}) antes de qualquer escrita; apos cada alteracao os resumos
 * do atleta sao recalculados.
 */
@ApplicationScoped
public class SessaoService {

    private static final Logger LOG = Logger.getLogger(SessaoService.class);

    @Inject
    SessaoTreinoRepository repository;

    @Inject
    TreinoGateway treinoGateway;

    @Inject
    ResumoService resumoService;

    @Inject
    ControleAcessoService acesso;

    @Transactional
    public SessaoResponse criar(SessaoRequest req) {
        verificarProprioAtleta(req.atletaId());
        treinoGateway.verificarTreinoExiste(req.treinoId());

        SessaoTreino s = new SessaoTreino();
        aplicar(s, req);
        repository.persist(s);
        resumoService.recalcular(s.atletaId);
        LOG.infof("Sessao criada id=%d atletaId=%d treinoId=%d", s.id, s.atletaId, s.treinoId);
        return SessaoResponse.from(s);
    }

    public SessaoResponse buscar(Long id) {
        SessaoTreino s = buscarEntidade(id);
        acesso.verificarAcessoAoAtleta(s.atletaId);
        return SessaoResponse.from(s);
    }

    public List<SessaoResponse> listarPorAtleta(Long atletaId) {
        acesso.verificarAcessoAoAtleta(atletaId);
        return repository.findByAtletaId(atletaId).stream().map(SessaoResponse::from).toList();
    }

    @Transactional
    public SessaoResponse atualizar(Long id, SessaoRequest req) {
        SessaoTreino s = buscarEntidade(id);
        verificarProprioAtleta(s.atletaId);
        verificarProprioAtleta(req.atletaId());
        treinoGateway.verificarTreinoExiste(req.treinoId());

        aplicar(s, req);
        resumoService.recalcular(s.atletaId);
        LOG.infof("Sessao atualizada id=%d", s.id);
        return SessaoResponse.from(s);
    }

    @Transactional
    public void remover(Long id) {
        SessaoTreino s = buscarEntidade(id);
        verificarProprioAtleta(s.atletaId);
        Long atletaId = s.atletaId;
        repository.delete(s);
        resumoService.recalcular(atletaId);
        LOG.infof("Sessao removida id=%d", id);
    }

    /** Apenas o proprio atleta (claim {@code sub}) registra/altera/remove suas sessoes. */
    private void verificarProprioAtleta(Long atletaId) {
        if (!acesso.usuarioId().equals(atletaId)) {
            throw new ForbiddenException("Atleta so pode gerenciar as proprias sessoes");
        }
    }

    private static void aplicar(SessaoTreino s, SessaoRequest req) {
        s.atletaId = req.atletaId();
        s.treinoId = req.treinoId();
        s.data = req.data();
        s.distancia = req.distancia();
        s.tempo = req.tempo();
        s.paceMedio = CalculoDesempenho.calcularPace(req.tempo(), req.distancia());
        s.frequenciaCardiaca = req.frequenciaCardiaca();
        s.calorias = req.calorias();
        s.percepcaoEsforco = req.percepcaoEsforco();
        s.observacoes = req.observacoes();
    }

    private SessaoTreino buscarEntidade(Long id) {
        return repository.findByIdOptional(id).orElseThrow(() -> naoEncontrado(id));
    }

    private static RecursoNaoEncontradoException naoEncontrado(Long id) {
        return new RecursoNaoEncontradoException("Sessao nao encontrada: " + id);
    }
}
