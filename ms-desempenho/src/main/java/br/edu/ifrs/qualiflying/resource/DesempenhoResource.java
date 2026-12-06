package br.edu.ifrs.qualiflying.resource;

import br.edu.ifrs.qualiflying.dto.EvolucaoResponse;
import br.edu.ifrs.qualiflying.dto.ResumoResponse;
import br.edu.ifrs.qualiflying.service.ControleAcessoService;
import br.edu.ifrs.qualiflying.service.ResumoService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

/** Indicadores consolidados: atletas consultam apenas os proprios; treinadores, de qualquer atleta. */
@Path("/desempenho/atleta/{id}")
@Produces(MediaType.APPLICATION_JSON)
public class DesempenhoResource {

    @Inject
    ResumoService resumoService;

    @Inject
    ControleAcessoService acesso;

    @GET
    @Path("/resumo")
    @RolesAllowed({"ATLETA", "TREINADOR"})
    public ResumoResponse resumo(@PathParam("id") Long atletaId) {
        acesso.verificarAcessoAoAtleta(atletaId);
        return resumoService.buscarResumoGeral(atletaId);
    }

    @GET
    @Path("/evolucao")
    @RolesAllowed({"ATLETA", "TREINADOR"})
    public EvolucaoResponse evolucao(@PathParam("id") Long atletaId) {
        acesso.verificarAcessoAoAtleta(atletaId);
        return resumoService.buscarEvolucao(atletaId);
    }
}
