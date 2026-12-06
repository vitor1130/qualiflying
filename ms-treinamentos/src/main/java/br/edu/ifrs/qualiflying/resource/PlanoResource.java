package br.edu.ifrs.qualiflying.resource;

import br.edu.ifrs.qualiflying.dto.PlanoRequest;
import br.edu.ifrs.qualiflying.dto.PlanoResponse;
import br.edu.ifrs.qualiflying.service.ControleAcessoService;
import br.edu.ifrs.qualiflying.service.PlanoService;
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

@Path("/planos")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PlanoResource {

    @Inject
    PlanoService service;

    @Inject
    ControleAcessoService acesso;

    /** O treinador responsavel e o usuario autenticado (claim {@code sub}). */
    @POST
    @RolesAllowed("TREINADOR")
    public Response criar(@Valid @NotNull(message = "corpo da requisicao e obrigatorio") PlanoRequest req,
                          @Context UriInfo uriInfo) {
        PlanoResponse criado = service.criar(req, acesso.usuarioId());
        URI location = uriInfo.getAbsolutePathBuilder().path(String.valueOf(criado.id())).build();
        return Response.created(location).entity(criado).build();
    }

    @GET
    @Path("/{id}")
    @RolesAllowed({"ATLETA", "TREINADOR"})
    public PlanoResponse buscar(@PathParam("id") Long id) {
        PlanoResponse plano = service.buscar(id);
        acesso.verificarAcessoAoAtleta(plano.atletaId());
        return plano;
    }

    @GET
    @Path("/atleta/{atletaId}")
    @RolesAllowed({"ATLETA", "TREINADOR"})
    public List<PlanoResponse> listarPorAtleta(@PathParam("atletaId") Long atletaId) {
        acesso.verificarAcessoAoAtleta(atletaId);
        return service.listarPorAtleta(atletaId);
    }

    /** Treinadores veem todos os planos da prova; atletas veem apenas os proprios. */
    @GET
    @Path("/prova/{provaId}")
    @RolesAllowed({"ATLETA", "TREINADOR"})
    public List<PlanoResponse> listarPorProva(@PathParam("provaId") Long provaId) {
        Long filtroAtleta = acesso.isTreinador() ? null : acesso.usuarioId();
        return service.listarPorProva(provaId, filtroAtleta);
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed("TREINADOR")
    public PlanoResponse atualizar(@PathParam("id") Long id,
                                   @Valid @NotNull(message = "corpo da requisicao e obrigatorio") PlanoRequest req) {
        return service.atualizar(id, req);
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed("TREINADOR")
    public Response remover(@PathParam("id") Long id) {
        service.remover(id);
        return Response.noContent().build();
    }
}
