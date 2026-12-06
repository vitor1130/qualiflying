package br.edu.ifrs.qualiflying.exception;

import br.edu.ifrs.qualiflying.dto.ErroResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.util.stream.Collectors;

/**
 * Converte as excecoes de dominio e de validacao em respostas JSON padronizadas ({@link ErroResponse}).
 */
public class ApiExceptionMappers {

    private static final Logger LOG = Logger.getLogger(ApiExceptionMappers.class);

    @ServerExceptionMapper
    public Response naoEncontrado(RecursoNaoEncontradoException e) {
        return erro(Response.Status.NOT_FOUND, e.getMessage());
    }

    @ServerExceptionMapper
    public Response treinoNaoEncontrado(TreinoNaoEncontradoException e) {
        return erro422(e.getMessage());
    }

    @ServerExceptionMapper
    public Response acessoTreinoNegado(AcessoTreinoNegadoException e) {
        return erro(Response.Status.FORBIDDEN, e.getMessage());
    }

    @ServerExceptionMapper
    public Response servicoIndisponivel(ServicoIndisponivelException e) {
        LOG.warn(e.getMessage());
        return erro(Response.Status.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ServerExceptionMapper
    public Response validacao(ConstraintViolationException e) {
        String mensagem = e.getConstraintViolations().stream()
                .map(ApiExceptionMappers::descrever)
                .sorted()
                .collect(Collectors.joining("; "));
        return erro(Response.Status.BAD_REQUEST, mensagem.isBlank() ? "Requisicao invalida" : mensagem);
    }

    private static String descrever(ConstraintViolation<?> v) {
        String caminho = v.getPropertyPath().toString();
        int ultimoPonto = caminho.lastIndexOf('.');
        String campo = ultimoPonto >= 0 ? caminho.substring(ultimoPonto + 1) : caminho;
        return campo + ": " + v.getMessage();
    }

    private static Response erro422(String mensagem) {
        return Response.status(422)
                .type(MediaType.APPLICATION_JSON)
                .entity(ErroResponse.of(422, mensagem))
                .build();
    }

    private static Response erro(Response.Status status, String mensagem) {
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(ErroResponse.of(status.getStatusCode(), mensagem))
                .build();
    }
}
