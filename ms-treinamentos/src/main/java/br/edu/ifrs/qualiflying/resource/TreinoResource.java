package br.edu.ifrs.qualiflying.resource;

import br.edu.ifrs.qualiflying.dto.TreinoRequest;
import br.edu.ifrs.qualiflying.dto.TreinoResponse;
import br.edu.ifrs.qualiflying.service.ControleAcessoService;
import br.edu.ifrs.qualiflying.service.PlanoService;
import br.edu.ifrs.qualiflying.service.TreinoService;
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

@Path("/treinos")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class TreinoResource {

    @Inject
    TreinoService service;

    @Inject
    PlanoService planoService;

    @Inject
    ControleAcessoService acesso;

    @POST
    @RolesAllowed("TREINADOR")
    public Response criar(@Valid @NotNull(message = "corpo da requisicao e obrigatorio") TreinoRequest req,
                          @Context UriInfo uriInfo) {
        TreinoResponse criado = service.criar(req);
        URI location = uriInfo.getAbsolutePathBuilder().path(String.valueOf(criado.id())).build();
        return Response.created(location).entity(criado).build();
    }

    /** Atletas so acessam treinos de planos proprios. */
    @GET
    @Path("/{id}")
    @RolesAllowed({"ATLETA", "TREINADOR"})
    public TreinoResponse buscar(@PathParam("id") Long id) {
        TreinoResponse treino = service.buscar(id);
        acesso.verificarAcessoAoAtleta(planoService.atletaDoPlano(treino.planoId()));
        return treino;
    }

    @GET
    @Path("/plano/{planoId}")
    @RolesAllowed({"ATLETA", "TREINADOR"})
    public List<TreinoResponse> listarPorPlano(@PathParam("planoId") Long planoId) {
        acesso.verificarAcessoAoAtleta(planoService.atletaDoPlano(planoId));
        return service.listarPorPlano(planoId);
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed("TREINADOR")
    public TreinoResponse atualizar(@PathParam("id") Long id,
                                    @Valid @NotNull(message = "corpo da requisicao e obrigatorio") TreinoRequest req) {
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
