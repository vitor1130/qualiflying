package br.edu.ifrs.qualiflying;

import static br.edu.ifrs.qualiflying.TestHelper.*;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;

@QuarkusTest
class AuthResourceTest {

    @Test
    void loginTreinadorDeveRetornarTokenValido() {
        String email = emailUnico("treinador");
        long id = criarTreinador(email);

        JsonPath resp = given().contentType(ContentType.JSON)
                .body(Map.of("email", email, "senha", SENHA_PADRAO))
                .when().post("/auth/login")
                .then().statusCode(200)
                .body("tipo", equalTo("Bearer"))
                .body("role", equalTo("TREINADOR"))
                .body("expiresIn", greaterThan(0))
                .body("usuarioId", equalTo((int) id))
                .extract().jsonPath();

        String token = resp.getString("token");
        assertNotNull(token);
        assertEquals(3, token.split("\\.").length, "JWT deve ter 3 partes");

        JsonPath payload = payloadJwt(token);
        assertEquals(java.util.List.of("TREINADOR"), payload.getList("groups"));
        assertEquals(email, payload.getString("upn"));
        assertEquals(String.valueOf(id), payload.getString("sub"));
        assertEquals("https://qualiflying.ifrs.edu.br", payload.getString("iss"));
    }

    @Test
    void loginAtletaDeveRetornarRoleAtleta() {
        String tokenTreinador = novoTokenTreinador();
        String emailAtleta = emailUnico("atleta");
        long idAtleta = criarAtleta(tokenTreinador, emailAtleta);

        JsonPath resp = login(emailAtleta, SENHA_PADRAO);
        assertEquals("ATLETA", resp.getString("role"));
        assertEquals(idAtleta, resp.getLong("usuarioId"));

        JsonPath payload = payloadJwt(resp.getString("token"));
        assertEquals(java.util.List.of("ATLETA"), payload.getList("groups"));
        assertEquals(emailAtleta, payload.getString("upn"));
        assertEquals(String.valueOf(idAtleta), payload.getString("sub"));
    }

    @Test
    void senhaErradaDeveRetornar401() {
        String email = emailUnico("treinador");
        criarTreinador(email);
        given().contentType(ContentType.JSON)
                .body(Map.of("email", email, "senha", "outraSenha"))
                .when().post("/auth/login")
                .then().statusCode(401)
                .body("status", equalTo(401))
                .body("mensagem", notNullValue());
    }

    @Test
    void emailInexistenteDeveRetornar401() {
        given().contentType(ContentType.JSON)
                .body(Map.of("email", emailUnico("ninguem"), "senha", SENHA_PADRAO))
                .when().post("/auth/login")
                .then().statusCode(401);
    }

    @Test
    void payloadInvalidoDeveRetornar400() {
        given().contentType(ContentType.JSON)
                .body(Map.of("email", "nao-e-email", "senha", ""))
                .when().post("/auth/login")
                .then().statusCode(400)
                .body("status", equalTo(400))
                .body("mensagem", notNullValue())
                .body("timestamp", notNullValue());
    }

    @Test
    void corpoVazioDeveRetornar400() {
        given().contentType(ContentType.JSON)
                .when().post("/auth/login")
                .then().statusCode(400);
    }

    @Test
    void loginComEmailComEspacosEMaiusculasDeveRetornar200() {
        String email = emailUnico("fulano");
        long id = criarTreinador(email);
        given().contentType(ContentType.JSON)
                .body(Map.of("email", "  " + email.toUpperCase() + " ", "senha", SENHA_PADRAO))
                .when().post("/auth/login")
                .then().statusCode(200)
                .body("role", equalTo("TREINADOR"))
                .body("usuarioId", equalTo((int) id));
    }
}
