package br.edu.ifrs.qualiflying.client;

import br.edu.ifrs.qualiflying.dto.TreinoDTO;
import br.edu.ifrs.qualiflying.exception.AcessoTreinoNegadoException;
import br.edu.ifrs.qualiflying.exception.ServicoIndisponivelException;
import br.edu.ifrs.qualiflying.exception.TreinoNaoEncontradoException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import org.eclipse.microprofile.faulttolerance.Fallback;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.Logger;

/**
 * Fachada resiliente sobre o {@link TreinoClient}.
 * <ul>
 *   <li>404 do ms-treinamentos: {@link TreinoNaoEncontradoException} (422), sem retry e sem fallback;</li>
 *   <li>403 do ms-treinamentos (treino de plano de outro atleta): {@link AcessoTreinoNegadoException} (403),
 *       sem retry e sem fallback;</li>
 *   <li>timeout, conexao recusada, 5xx, 401 etc.: novas tentativas e, ao final,
 *       fallback que lanca {@link ServicoIndisponivelException} (503).</li>
 * </ul>
 * Os valores de timeout/retry sao sobrescritos em {@code application.properties}
 * ({@code quarkus.fault-tolerance."...TreinoGateway/verificarTreinoExiste".*}).
 */
@ApplicationScoped
public class TreinoGateway {

    private static final Logger LOG = Logger.getLogger(TreinoGateway.class);

    @Inject
    @RestClient
    TreinoClient treinoClient;

    @Timeout(2000)
    @Retry(maxRetries = 2, delay = 200,
            abortOn = {TreinoNaoEncontradoException.class, AcessoTreinoNegadoException.class})
    @Fallback(fallbackMethod = "treinamentosIndisponivel",
            skipOn = {TreinoNaoEncontradoException.class, AcessoTreinoNegadoException.class})
    public TreinoDTO verificarTreinoExiste(Long treinoId) {
        try {
            TreinoDTO treino = treinoClient.buscarPorId(treinoId);
            LOG.debugf("Treino %d confirmado no ms-treinamentos", treinoId);
            return treino;
        } catch (WebApplicationException e) {
            int status = e.getResponse() != null ? e.getResponse().getStatus() : -1;
            if (status == 404) {
                throw new TreinoNaoEncontradoException("Treino nao encontrado: " + treinoId);
            }
            if (status == 403) {
                throw new AcessoTreinoNegadoException("Acesso negado ao treino " + treinoId);
            }
            throw e;
        }
    }

    TreinoDTO treinamentosIndisponivel(Long treinoId, Throwable causa) {
        LOG.warnf("Falha ao consultar ms-treinamentos para treino %d: %s", treinoId, causa.toString());
        throw new ServicoIndisponivelException(
                "Servico de treinamentos indisponivel; nao foi possivel validar o treino " + treinoId);
    }
}
