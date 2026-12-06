package br.edu.ifrs.qualiflying.resource;

import br.edu.ifrs.qualiflying.dto.SessaoRequest;
import br.edu.ifrs.qualiflying.dto.SessaoResponse;
import br.edu.ifrs.qualiflying.service.SessaoService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.net.URI;
import java.util.List;

@Path("/sessoes")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SessaoResource {

    @Inject
    SessaoService service;

    /** Atleta registra uma sessao propria ({@code atletaId} deve ser o {@code sub} do JWT). */
    @POST
    @RolesAllowed("ATLETA")
    public Response criar(@Valid @NotNull(message = "corpo da requisicao e obrigatorio") SessaoRequest req,
                          @Context UriInfo uriInfo) {
        SessaoResponse criada = service.criar(req);
        URI location = uriInfo.getAbsolutePathBuilder().path(String.valueOf(criada.id())).build();
        return Response.created(location).entity(criada).build();
    }

    @GET
    @Path("/{id}")
    @RolesAllowed({"ATLETA", "TREINADOR"})
    public SessaoResponse buscar(@PathParam("id") Long id) {
        return service.buscar(id);
    }

    @GET
    @Path("/atleta/{atletaId}")
    @RolesAllowed({"ATLETA", "TREINADOR"})
    public List<SessaoResponse> listarPorAtleta(@PathParam("atletaId") Long atletaId) {
        return service.listarPorAtleta(atletaId);
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed("ATLETA")
    public SessaoResponse atualizar(@PathParam("id") Long id,
                                    @Valid @NotNull(message = "corpo da requisicao e obrigatorio") SessaoRequest req) {
        return service.atualizar(id, req);
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed("ATLETA")
    public Response remover(@PathParam("id") Long id) {
        service.remover(id);
        return Response.noContent().build();
    }
}
