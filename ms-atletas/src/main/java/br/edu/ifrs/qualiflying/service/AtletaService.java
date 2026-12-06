package br.edu.ifrs.qualiflying.service;

import br.edu.ifrs.qualiflying.dto.AtletaRequest;
import br.edu.ifrs.qualiflying.dto.AtletaResponse;
import br.edu.ifrs.qualiflying.dto.AtletaUpdateRequest;
import br.edu.ifrs.qualiflying.entity.Atleta;
import br.edu.ifrs.qualiflying.exception.RecursoNaoEncontradoException;
import br.edu.ifrs.qualiflying.repository.AtletaRepository;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

import java.util.List;

@ApplicationScoped
public class AtletaService {

    private static final Logger LOG = Logger.getLogger(AtletaService.class);

    @Inject
    AtletaRepository repository;

    @Inject
    EmailService emailService;

    @Inject
    SenhaService senhaService;

    @Transactional
    public AtletaResponse criar(AtletaRequest req) {
        String email = EmailService.normalizar(req.email());
        emailService.validarDisponivel(email, null, null);

        Atleta a = new Atleta();
        a.nome = req.nome().trim();
        a.email = email;
        a.senha = senhaService.hash(req.senha());
        a.dataNascimento = req.dataNascimento();
        a.peso = req.peso();
        a.altura = req.altura();
        a.nivel = req.nivel();
        a.objetivo = req.objetivo();
        repository.persist(a);
        LOG.infof("Atleta criado id=%d", a.id);
        return AtletaResponse.from(a);
    }

    public List<AtletaResponse> listar() {
        return repository.listAll(Sort.by("id")).stream().map(AtletaResponse::from).toList();
    }

    public AtletaResponse buscar(Long id) {
        return AtletaResponse.from(buscarEntidade(id));
    }

    @Transactional
    public AtletaResponse atualizar(Long id, AtletaUpdateRequest req) {
        Atleta a = buscarEntidade(id);
        String email = EmailService.normalizar(req.email());
        emailService.validarDisponivel(email, a.id, null);

        a.nome = req.nome().trim();
        a.email = email;
        if (req.senha() != null && !req.senha().isBlank()) {
            a.senha = senhaService.hash(req.senha());
        }
        a.dataNascimento = req.dataNascimento();
        a.peso = req.peso();
        a.altura = req.altura();
        a.nivel = req.nivel();
        a.objetivo = req.objetivo();
        LOG.infof("Atleta atualizado id=%d", a.id);
        return AtletaResponse.from(a);
    }

    @Transactional
    public void remover(Long id) {
        if (!repository.deleteById(id)) {
            throw naoEncontrado(id);
        }
        LOG.infof("Atleta removido id=%d", id);
    }

    private Atleta buscarEntidade(Long id) {
        return repository.findByIdOptional(id).orElseThrow(() -> naoEncontrado(id));
    }

    private static RecursoNaoEncontradoException naoEncontrado(Long id) {
        return new RecursoNaoEncontradoException("Atleta nao encontrado: " + id);
    }
}
