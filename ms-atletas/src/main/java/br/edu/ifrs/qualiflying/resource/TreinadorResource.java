package br.edu.ifrs.qualiflying.resource;

import br.edu.ifrs.qualiflying.dto.TreinadorRequest;
import br.edu.ifrs.qualiflying.dto.TreinadorResponse;
import br.edu.ifrs.qualiflying.service.TreinadorService;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.net.URI;

@Path("/treinadores")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class TreinadorResource {

    @Inject
    TreinadorService service;

    /** Cadastro publico: permite criar o primeiro usuario (bootstrap) do sistema. */
    @POST
    @PermitAll
    public Response criar(@Valid @NotNull(message = "corpo da requisicao e obrigatorio") TreinadorRequest req,
                          @Context UriInfo uriInfo) {
        TreinadorResponse criado = service.criar(req);
        URI location = uriInfo.getAbsolutePathBuilder().path(String.valueOf(criado.id())).build();
        return Response.created(location).entity(criado).build();
    }

    @GET
    @Path("/{id}")
    @RolesAllowed({"ATLETA", "TREINADOR"})
    public TreinadorResponse buscar(@PathParam("id") Long id) {
        return service.buscar(id);
    }
}
