package br.edu.ifrs.qualiflying.client;

import br.edu.ifrs.qualiflying.dto.TreinoDTO;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.annotation.RegisterClientHeaders;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

/**
 * REST Client para o ms-treinamentos. A URL base vem de {@code quarkus.rest-client.treinamentos-api.url}
 * e o cabecalho {@code Authorization} da requisicao de entrada e repassado
 * (ver {@code org.eclipse.microprofile.rest.client.propagateHeaders}).
 */
@Path("/treinos")
@RegisterRestClient(configKey = "treinamentos-api")
@RegisterClientHeaders
@Produces(MediaType.APPLICATION_JSON)
public interface TreinoClient {

    @GET
    @Path("/{id}")
    TreinoDTO buscarPorId(@PathParam("id") Long id);
}
