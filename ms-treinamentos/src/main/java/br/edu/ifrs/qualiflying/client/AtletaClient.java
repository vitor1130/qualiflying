package br.edu.ifrs.qualiflying.client;

import br.edu.ifrs.qualiflying.dto.AtletaDTO;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.annotation.RegisterClientHeaders;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

/**
 * REST Client para o ms-atletas. A URL base vem de {@code quarkus.rest-client.atletas-api.url}
 * e o cabecalho {@code Authorization} da requisicao de entrada e repassado
 * (ver {@code org.eclipse.microprofile.rest.client.propagateHeaders}).
 */
@Path("/atletas")
@RegisterRestClient(configKey = "atletas-api")
@RegisterClientHeaders
@Produces(MediaType.APPLICATION_JSON)
public interface AtletaClient {

    @GET
    @Path("/{id}")
    AtletaDTO buscarPorId(@PathParam("id") Long id);
}
