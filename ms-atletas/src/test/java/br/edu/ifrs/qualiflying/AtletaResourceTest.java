package br.edu.ifrs.qualiflying;

import static br.edu.ifrs.qualiflying.TestHelper.*;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;

import org.junit.jupiter.api.Test;

import br.edu.ifrs.qualiflying.entity.Atleta;
import br.edu.ifrs.qualiflying.repository.AtletaRepository;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;

@QuarkusTest
class AtletaResourceTest {

    @Inject
    AtletaRepository atletaRepository;

    @Test
    void crudCompletoComTokenTreinador() {
        String token = novoTokenTreinador();
        String email = emailUnico("atleta");

        // CREATE
        int id = given().auth().oauth2(token).contentType(ContentType.JSON)
                .body(atletaPayload(email.toUpperCase()))
                .when().post("/atletas")
                .then().statusCode(201)
                .header("Location", matchesPattern(".*/atletas/\\d+$"))
                .body("email", equalTo(email))
                .body("nome", equalTo("Atleta Teste"))
                .body("nivel", equalTo("INTERMEDIARIO"))
                .body("dataNascimento", equalTo("1995-05-20"))
                .body("$", not(hasKey("senha")))
                .extract().path("id");

        // READ
        given().auth().oauth2(token)
                .when().get("/atletas/" + id)
                .then().statusCode(200)
                .body("id", equalTo(id))
                .body("email", equalTo(email))
                .body("$", not(hasKey("senha")));

        // LIST
        given().auth().oauth2(token)
                .when().get("/atletas")
                .then().statusCode(200)
                .body("id", hasItem(id))
                .body("findAll { it.containsKey('senha') }", empty());

        // UPDATE
        Map<String, Object> upd = atletaPayload(email);
        upd.put("nome", "Atleta Alterado");
        upd.put("nivel", "AVANCADO");
        upd.put("peso", 68.0);
        upd.remove("senha");
        given().auth().oauth2(token).contentType(ContentType.JSON).body(upd)
                .when().put("/atletas/" + id)
                .then().statusCode(200)
                .body("nome", equalTo("Atleta Alterado"))
                .body("nivel", equalTo("AVANCADO"))
                .body("peso", equalTo(68.0f))
                .body("$", not(hasKey("senha")));

        // senha mantida (PUT sem senha)
        login(email, SENHA_PADRAO);

        // DELETE
        given().auth().oauth2(token)
                .when().delete("/atletas/" + id)
                .then().statusCode(204);

        given().auth().oauth2(token)
                .when().get("/atletas/" + id)
                .then().statusCode(404)
                .body("status", equalTo(404));
    }

    @Test
    void deleteIdInexistenteDeveRetornar404() {
        given().auth().oauth2(novoTokenTreinador())
                .when().delete("/atletas/999999999")
                .then().statusCode(404);
    }

    @Test
    void putIdInexistenteDeveRetornar404() {
        given().auth().oauth2(novoTokenTreinador()).contentType(ContentType.JSON)
                .body(atletaPayload(emailUnico("atleta")))
                .when().put("/atletas/999999999")
                .then().statusCode(404);
    }

    @Test
    void postComPayloadInvalidoDeveRetornar400() {
        Map<String, Object> body = atletaPayload(emailUnico("atleta"));
        body.put("dataNascimento", "2999-01-01");
        body.put("peso", -1);
        body.put("altura", 0);
        body.remove("nivel");
        given().auth().oauth2(novoTokenTreinador()).contentType(ContentType.JSON).body(body)
                .when().post("/atletas")
                .then().statusCode(400)
                .body("status", equalTo(400))
                .body("mensagem", allOf(containsString("dataNascimento"), containsString("peso"),
                        containsString("altura"), containsString("nivel")))
                .body("timestamp", notNullValue());
    }

    @Test
    void postComSenhaCurtaDeveRetornar400() {
        Map<String, Object> body = atletaPayload(emailUnico("atleta"));
        body.put("senha", "12345");
        given().auth().oauth2(novoTokenTreinador()).contentType(ContentType.JSON).body(body)
                .when().post("/atletas")
                .then().statusCode(400);
    }

    @Test
    void postComEmailDuplicadoDeveRetornar409() {
        String token = novoTokenTreinador();
        String email = emailUnico("atleta");
        criarAtleta(token, email);
        given().auth().oauth2(token).contentType(ContentType.JSON).body(atletaPayload(email))
                .when().post("/atletas")
                .then().statusCode(409);
    }

    @Test
    void tokenAtletaNaoPodeCriarListarOuRemover() {
        String tokenTreinador = novoTokenTreinador();
        String emailAtleta = emailUnico("atleta");
        long idAtleta = criarAtleta(tokenTreinador, emailAtleta);
        String tokenAtleta = token(emailAtleta);

        given().auth().oauth2(tokenAtleta).contentType(ContentType.JSON)
                .body(atletaPayload(emailUnico("atleta")))
                .when().post("/atletas")
                .then().statusCode(403);

        given().auth().oauth2(tokenAtleta)
                .when().get("/atletas")
                .then().statusCode(403);

        given().auth().oauth2(tokenAtleta)
                .when().delete("/atletas/" + idAtleta)
                .then().statusCode(403);

        // ainda existe
        given().auth().oauth2(tokenTreinador)
                .when().get("/atletas/" + idAtleta)
                .then().statusCode(200);
    }

    @Test
    void semTokenDeveRetornar401() {
        String tokenTreinador = novoTokenTreinador();
        long id = criarAtleta(tokenTreinador, emailUnico("atleta"));

        given().contentType(ContentType.JSON).body(atletaPayload(emailUnico("atleta")))
                .when().post("/atletas").then().statusCode(401);
        given().when().get("/atletas").then().statusCode(401);
        given().when().get("/atletas/" + id).then().statusCode(401);
        given().contentType(ContentType.JSON).body(atletaPayload(emailUnico("atleta")))
                .when().put("/atletas/" + id).then().statusCode(401);
        given().when().delete("/atletas/" + id).then().statusCode(401);
    }

    @Test
    void atletaLeEAlteraOProprioCadastro() {
        String tokenTreinador = novoTokenTreinador();
        String email = emailUnico("atleta");
        long id = criarAtleta(tokenTreinador, email);
        String tokenAtleta = token(email);

        given().auth().oauth2(tokenAtleta)
                .when().get("/atletas/" + id)
                .then().statusCode(200)
                .body("id", equalTo((int) id))
                .body("$", not(hasKey("senha")));

        Map<String, Object> upd = atletaPayload(email);
        upd.put("objetivo", "Ultramaratona");
        upd.put("senha", "novaSenha456");
        given().auth().oauth2(tokenAtleta).contentType(ContentType.JSON).body(upd)
                .when().put("/atletas/" + id)
                .then().statusCode(200)
                .body("objetivo", equalTo("Ultramaratona"))
                .body("$", not(hasKey("senha")));

        // nova senha passa a valer; a antiga nao
        login(email, "novaSenha456");
        given().contentType(ContentType.JSON).body(Map.of("email", email, "senha", SENHA_PADRAO))
                .when().post("/auth/login")
                .then().statusCode(401);
    }

    @Test
    void atletaNaoAcessaOutroAtleta() {
        String tokenTreinador = novoTokenTreinador();
        String emailA = emailUnico("atleta");
        criarAtleta(tokenTreinador, emailA);
        String emailB = emailUnico("atleta");
        long idB = criarAtleta(tokenTreinador, emailB);
        String tokenA = token(emailA);

        given().auth().oauth2(tokenA)
                .when().get("/atletas/" + idB)
                .then().statusCode(403);

        given().auth().oauth2(tokenA).contentType(ContentType.JSON).body(atletaPayload(emailB))
                .when().put("/atletas/" + idB)
                .then().statusCode(403);
    }

    @Test
    void treinadorNaoPodeAcessarComoAtletaPeloSub() {
        // id de treinador coincidindo com id de atleta nao deve conceder nada alem do papel TREINADOR
        String tokenTreinador = novoTokenTreinador();
        long id = criarAtleta(tokenTreinador, emailUnico("atleta"));
        given().auth().oauth2(tokenTreinador)
                .when().get("/atletas/" + id)
                .then().statusCode(200);
    }

    @Test
    void senhaArmazenadaComoHashBcrypt() {
        String tokenTreinador = novoTokenTreinador();
        String email = emailUnico("atleta");
        long id = criarAtleta(tokenTreinador, email);

        Atleta a = atletaRepository.findById(id);
        assertNotNull(a);
        assertNotEquals(SENHA_PADRAO, a.senha);
        assertTrue(a.senha.startsWith("$2"), "hash deve ser BCrypt: " + a.senha);
        assertTrue(BcryptUtil.matches(SENHA_PADRAO, a.senha));
        assertFalse(BcryptUtil.matches("outraSenha", a.senha));
        assertEquals(email, a.email);
    }

    @Test
    void putComSenhaVaziaMantemHash() {
        String tokenTreinador = novoTokenTreinador();
        String email = emailUnico("atleta");
        long id = criarAtleta(tokenTreinador, email);
        String hashAntes = atletaRepository.findById(id).senha;

        Map<String, Object> upd = atletaPayload(email);
        upd.put("senha", null);
        given().auth().oauth2(tokenTreinador).contentType(ContentType.JSON).body(upd)
                .when().put("/atletas/" + id)
                .then().statusCode(200);

        assertEquals(hashAntes, atletaRepository.findById(id).senha);
        login(email, SENHA_PADRAO);
    }

    @Test
    void putComSenhaStringVaziaMantemHash() {
        String tokenTreinador = novoTokenTreinador();
        String email = emailUnico("atleta");
        long id = criarAtleta(tokenTreinador, email);

        Map<String, Object> upd = atletaPayload(email);
        upd.put("senha", "");
        given().auth().oauth2(tokenTreinador).contentType(ContentType.JSON).body(upd)
                .when().put("/atletas/" + id)
                .then().statusCode(200);

        login(email, SENHA_PADRAO);
    }

    @Test
    void postComEmailComEspacosDeveNormalizar() {
        String email = emailUnico("fulano");
        int id = given().auth().oauth2(novoTokenTreinador()).contentType(ContentType.JSON)
                .body(atletaPayload("  " + email.toUpperCase() + " "))
                .when().post("/atletas")
                .then().statusCode(201)
                .body("email", equalTo(email))
                .extract().path("id");
        assertEquals(email, atletaRepository.findById((long) id).email);
    }
}
