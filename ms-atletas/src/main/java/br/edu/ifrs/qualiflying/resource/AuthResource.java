package br.edu.ifrs.qualiflying.resource;

import br.edu.ifrs.qualiflying.dto.LoginRequest;
import br.edu.ifrs.qualiflying.dto.TokenResponse;
import br.edu.ifrs.qualiflying.service.AuthService;
import jakarta.annotation.security.PermitAll;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Inject
    AuthService authService;

    @POST
    @Path("/login")
    @PermitAll
    public TokenResponse login(@Valid @NotNull(message = "corpo da requisicao e obrigatorio") LoginRequest req) {
        return authService.login(req);
    }
}
