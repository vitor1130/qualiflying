package br.edu.ifrs.qualiflying.service;

import br.edu.ifrs.qualiflying.dto.TreinadorRequest;
import br.edu.ifrs.qualiflying.dto.TreinadorResponse;
import br.edu.ifrs.qualiflying.entity.Treinador;
import br.edu.ifrs.qualiflying.exception.RecursoNaoEncontradoException;
import br.edu.ifrs.qualiflying.repository.TreinadorRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

@ApplicationScoped
public class TreinadorService {

    private static final Logger LOG = Logger.getLogger(TreinadorService.class);

    @Inject
    TreinadorRepository repository;

    @Inject
    EmailService emailService;

    @Inject
    SenhaService senhaService;

    @Transactional
    public TreinadorResponse criar(TreinadorRequest req) {
        String email = EmailService.normalizar(req.email());
        emailService.validarDisponivel(email, null, null);

        Treinador t = new Treinador();
        t.nome = req.nome().trim();
        t.email = email;
        t.senha = senhaService.hash(req.senha());
        t.especialidade = req.especialidade();
        repository.persist(t);
        LOG.infof("Treinador criado id=%d", t.id);
        return TreinadorResponse.from(t);
    }

    public TreinadorResponse buscar(Long id) {
        return repository.findByIdOptional(id)
                .map(TreinadorResponse::from)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Treinador nao encontrado: " + id));
    }
}
