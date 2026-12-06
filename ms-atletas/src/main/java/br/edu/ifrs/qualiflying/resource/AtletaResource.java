package br.edu.ifrs.qualiflying.resource;

import br.edu.ifrs.qualiflying.dto.AtletaRequest;
import br.edu.ifrs.qualiflying.dto.AtletaResponse;
import br.edu.ifrs.qualiflying.dto.AtletaUpdateRequest;
import br.edu.ifrs.qualiflying.entity.Role;
import br.edu.ifrs.qualiflying.service.AtletaService;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.ForbiddenException;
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
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.net.URI;
import java.util.List;

@Path("/atletas")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AtletaResource {

    @Inject
    AtletaService service;

    @Inject
    JsonWebToken jwt;

    @Inject
    SecurityIdentity identity;

    @POST
    @RolesAllowed("TREINADOR")
    public Response criar(@Valid @NotNull(message = "corpo da requisicao e obrigatorio") AtletaRequest req,
                          @Context UriInfo uriInfo) {
        AtletaResponse criado = service.criar(req);
        URI location = uriInfo.getAbsolutePathBuilder().path(String.valueOf(criado.id())).build();
        return Response.created(location).entity(criado).build();
    }

    @GET
    @RolesAllowed("TREINADOR")
    public List<AtletaResponse> listar() {
        return service.listar();
    }

    @GET
    @Path("/{id}")
    @RolesAllowed({"ATLETA", "TREINADOR"})
    public AtletaResponse buscar(@PathParam("id") Long id) {
        verificarAcessoAoAtleta(id);
        return service.buscar(id);
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed({"ATLETA", "TREINADOR"})
    public AtletaResponse atualizar(@PathParam("id") Long id,
                                    @Valid @NotNull(message = "corpo da requisicao e obrigatorio") AtletaUpdateRequest req) {
        verificarAcessoAoAtleta(id);
        return service.atualizar(id, req);
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed("TREINADOR")
    public Response remover(@PathParam("id") Long id) {
        service.remover(id);
        return Response.noContent().build();
    }

    /**
     * Treinadores acessam qualquer atleta; atletas acessam apenas o proprio cadastro
     * (claim {@code sub} do JWT igual ao id solicitado).
     */
    private void verificarAcessoAoAtleta(Long id) {
        if (identity.hasRole(Role.TREINADOR.name())) {
            return;
        }
        if (identity.hasRole(Role.ATLETA.name()) && String.valueOf(id).equals(jwt.getSubject())) {
            return;
        }
        throw new ForbiddenException("Acesso negado ao atleta " + id);
    }
}
