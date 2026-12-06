package br.edu.ifrs.qualiflying.client;

import br.edu.ifrs.qualiflying.dto.AtletaDTO;
import br.edu.ifrs.qualiflying.exception.AtletaNaoEncontradoException;
import br.edu.ifrs.qualiflying.exception.ServicoIndisponivelException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import org.eclipse.microprofile.faulttolerance.Fallback;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.Logger;

/**
 * Fachada resiliente sobre o {@link AtletaClient}.
 * <ul>
 *   <li>404 do ms-atletas: {@link AtletaNaoEncontradoException} (422), sem retry e sem fallback;</li>
 *   <li>timeout, conexao recusada, 5xx, 401, 403 etc.: novas tentativas e, ao final,
 *       fallback que lanca {@link ServicoIndisponivelException} (503).</li>
 * </ul>
 * Os valores de timeout/retry sao sobrescritos em {@code application.properties}
 * ({@code quarkus.fault-tolerance."...AtletaGateway/verificarAtletaExiste".*}).
 */
@ApplicationScoped
public class AtletaGateway {

    private static final Logger LOG = Logger.getLogger(AtletaGateway.class);

    @Inject
    @RestClient
    AtletaClient atletaClient;

    @Timeout(2000)
    @Retry(maxRetries = 2, delay = 200, abortOn = AtletaNaoEncontradoException.class)
    @Fallback(fallbackMethod = "atletasIndisponivel", skipOn = AtletaNaoEncontradoException.class)
    public AtletaDTO verificarAtletaExiste(Long atletaId) {
        try {
            AtletaDTO atleta = atletaClient.buscarPorId(atletaId);
            LOG.debugf("Atleta %d confirmado no ms-atletas", atletaId);
            return atleta;
        } catch (WebApplicationException e) {
            if (e.getResponse() != null && e.getResponse().getStatus() == 404) {
                throw new AtletaNaoEncontradoException("Atleta nao encontrado: " + atletaId);
            }
            throw e;
        }
    }

    AtletaDTO atletasIndisponivel(Long atletaId, Throwable causa) {
        LOG.warnf("Falha ao consultar ms-atletas para atleta %d: %s", atletaId, causa.toString());
        throw new ServicoIndisponivelException(
                "Servico de atletas indisponivel; nao foi possivel validar o atleta " + atletaId);
    }
}
