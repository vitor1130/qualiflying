package br.edu.ifrs.qualiflying;

import static br.edu.ifrs.qualiflying.TestHelper.*;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

import java.util.Map;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

@QuarkusTest
class TreinadorResourceTest {

    @Test
    void postDeveCriarTreinador() {
        String email = emailUnico("treinador");
        Map<String, Object> body = treinadorPayload(email.toUpperCase());
        given().contentType(ContentType.JSON).body(body)
                .when().post("/treinadores")
                .then().statusCode(201)
                .header("Location", matchesPattern(".*/treinadores/\\d+$"))
                .body("id", notNullValue())
                .body("nome", equalTo("Treinador Teste"))
                .body("email", equalTo(email))
                .body("especialidade", equalTo("Corrida"))
                .body("$", not(hasKey("senha")));
    }

    @Test
    void emailDuplicadoDeveRetornar409() {
        String email = emailUnico("treinador");
        criarTreinador(email);
        given().contentType(ContentType.JSON).body(treinadorPayload(email.toUpperCase()))
                .when().post("/treinadores")
                .then().statusCode(409)
                .body("status", equalTo(409));
    }

    @Test
    void emailDeAtletaDeveRetornar409() {
        String token = novoTokenTreinador();
        String emailAtleta = emailUnico("atleta");
        criarAtleta(token, emailAtleta);
        given().contentType(ContentType.JSON).body(treinadorPayload(emailAtleta))
                .when().post("/treinadores")
                .then().statusCode(409);
    }

    @Test
    void payloadInvalidoDeveRetornar400() {
        Map<String, Object> body = treinadorPayload("email-invalido");
        body.put("nome", "");
        body.put("senha", "123");
        given().contentType(ContentType.JSON).body(body)
                .when().post("/treinadores")
                .then().statusCode(400)
                .body("status", equalTo(400))
                .body("mensagem", allOf(containsString("nome"), containsString("email"), containsString("senha")))
                .body("timestamp", notNullValue());
    }

    @Test
    void senhaMaiorQue72DeveRetornar400() {
        Map<String, Object> body = treinadorPayload(emailUnico("treinador"));
        body.put("senha", "a".repeat(73));
        given().contentType(ContentType.JSON).body(body)
                .when().post("/treinadores")
                .then().statusCode(400);
    }

    @Test
    void getSemTokenDeveRetornar401() {
        long id = criarTreinador(emailUnico("treinador"));
        given().when().get("/treinadores/" + id)
                .then().statusCode(401);
    }

    @Test
    void getComTokenTreinadorDeveRetornar200() {
        String email = emailUnico("treinador");
        long id = criarTreinador(email);
        given().auth().oauth2(token(email))
                .when().get("/treinadores/" + id)
                .then().statusCode(200)
                .body("id", equalTo((int) id))
                .body("email", equalTo(email))
                .body("$", not(hasKey("senha")));
    }

    @Test
    void getComTokenAtletaDeveRetornar200() {
        String emailTreinador = emailUnico("treinador");
        long id = criarTreinador(emailTreinador);
        String emailAtleta = emailUnico("atleta");
        criarAtleta(token(emailTreinador), emailAtleta);
        given().auth().oauth2(token(emailAtleta))
                .when().get("/treinadores/" + id)
                .then().statusCode(200)
                .body("id", equalTo((int) id));
    }

    @Test
    void getIdInexistenteDeveRetornar404() {
        given().auth().oauth2(novoTokenTreinador())
                .when().get("/treinadores/999999999")
                .then().statusCode(404)
                .body("status", equalTo(404));
    }

    @Test
    void tokenInvalidoDeveRetornar401() {
        long id = criarTreinador(emailUnico("treinador"));
        given().auth().oauth2("abc.def.ghi")
                .when().get("/treinadores/" + id)
                .then().statusCode(401);
    }

    @Test
    void postComEmailComEspacosDeveNormalizar() {
        String email = emailUnico("fulano");
        given().contentType(ContentType.JSON).body(treinadorPayload("  " + email.toUpperCase() + " "))
                .when().post("/treinadores")
                .then().statusCode(201)
                .body("email", equalTo(email));
    }
}
