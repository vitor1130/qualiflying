package br.edu.ifrs.qualiflying.resource;

import br.edu.ifrs.qualiflying.dto.ProvaRequest;
import br.edu.ifrs.qualiflying.dto.ProvaResponse;
import br.edu.ifrs.qualiflying.service.ProvaService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.net.URI;
import java.util.List;

@Path("/provas")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ProvaResource {

    @Inject
    ProvaService service;

    @POST
    @RolesAllowed("TREINADOR")
    public Response criar(@Valid @NotNull(message = "corpo da requisicao e obrigatorio") ProvaRequest req,
                          @Context UriInfo uriInfo) {
        ProvaResponse criada = service.criar(req);
        URI location = uriInfo.getAbsolutePathBuilder().path(String.valueOf(criada.id())).build();
        return Response.created(location).entity(criada).build();
    }

    @GET
    @RolesAllowed({"ATLETA", "TREINADOR"})
    public List<ProvaResponse> listar() {
        return service.listar();
    }
}
