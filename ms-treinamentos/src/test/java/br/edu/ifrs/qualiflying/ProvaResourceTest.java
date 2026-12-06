package br.edu.ifrs.qualiflying;

import br.edu.ifrs.qualiflying.client.AtletaClient;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.Map;

import static br.edu.ifrs.qualiflying.TokenHelper.atleta;
import static br.edu.ifrs.qualiflying.TokenHelper.atletaDTO;
import static br.edu.ifrs.qualiflying.TokenHelper.criarPlano;
import static br.edu.ifrs.qualiflying.TokenHelper.criarProva;
import static br.edu.ifrs.qualiflying.TokenHelper.novoId;
import static br.edu.ifrs.qualiflying.TokenHelper.treinador;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

@QuarkusTest
class ProvaResourceTest {

    @InjectMock
    @RestClient
    AtletaClient atletaClient;

    @BeforeEach
    void setUp() {
        Mockito.reset(atletaClient);
        when(atletaClient.buscarPorId(anyLong())).thenAnswer(inv -> atletaDTO(inv.getArgument(0)));
    }

    private static Map<String, Object> provaBody(String nome) {
        Map<String, Object> body = new HashMap<>();
        body.put("nome", nome);
        body.put("data", "2027-06-15");
        body.put("distancia", 21.1);
        body.put("local", "Caxias do Sul");
        body.put("objetivo", "RP");
        return body;
    }

    @Test
    void criarComoTreinadorRetorna201() {
        var resp = given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(provaBody("Meia de Caxias"))
                .when().post("/provas")
                .then().statusCode(201)
                .body("nome", equalTo("Meia de Caxias"))
                .body("data", equalTo("2027-06-15"))
                .body("distancia", equalTo(21.1f))
                .body("local", equalTo("Caxias do Sul"))
                .extract();
        long id = resp.jsonPath().getLong("id");
        assertThat(resp.header("Location"), endsWith("/provas/" + id));
    }

    @Test
    void criarComoAtletaRetorna403() {
        given().auth().oauth2(atleta(novoId())).contentType(ContentType.JSON)
                .body(provaBody("Prova Proibida"))
                .when().post("/provas")
                .then().statusCode(403);
    }

    @Test
    void criarSemTokenRetorna401() {
        given().contentType(ContentType.JSON).body(provaBody("Sem token"))
                .when().post("/provas")
                .then().statusCode(401);
    }

    @Test
    void criarComDadosInvalidosRetorna400() {
        Map<String, Object> body = provaBody(" ");
        body.put("distancia", -5);
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON).body(body)
                .when().post("/provas")
                .then().statusCode(400)
                .body("status", equalTo(400));
    }

    @Test
    void listarFuncionaParaAmbosOsPapeis() {
        String nome = "Prova Lista " + novoId();
        criarProva(nome);

        given().auth().oauth2(treinador(novoId())).when().get("/provas")
                .then().statusCode(200).body("nome", hasItem(nome));
        given().auth().oauth2(atleta(novoId())).when().get("/provas")
                .then().statusCode(200).body("nome", hasItem(nome));
    }

    @Test
    void listarSemTokenRetorna401() {
        given().when().get("/provas").then().statusCode(401);
    }

    @Test
    void planosPorProvaFiltradosParaAtleta() {
        long provaId = criarProva("Maratona Filtro");
        long atletaId = novoId();
        long outroAtleta = novoId();
        long meuPlano = criarPlano(atletaId, provaId);
        criarPlano(outroAtleta, provaId);
        criarPlano(outroAtleta, provaId);

        given().auth().oauth2(treinador(novoId())).when().get("/planos/prova/" + provaId)
                .then().statusCode(200)
                .body("$", hasSize(3))
                .body("provaId", everyItem(equalTo((int) provaId)));

        given().auth().oauth2(atleta(atletaId)).when().get("/planos/prova/" + provaId)
                .then().statusCode(200)
                .body("$", hasSize(1))
                .body("[0].id", equalTo((int) meuPlano))
                .body("[0].atletaId", equalTo((int) atletaId));

        given().auth().oauth2(atleta(novoId())).when().get("/planos/prova/" + provaId)
                .then().statusCode(200)
                .body("$", hasSize(0));
    }

    @Test
    void planosPorProvaInexistenteRetorna404() {
        given().auth().oauth2(treinador(novoId())).when().get("/planos/prova/987654321")
                .then().statusCode(404)
                .body("status", equalTo(404));
        given().auth().oauth2(atleta(novoId())).when().get("/planos/prova/987654321")
                .then().statusCode(404);
    }

    @Test
    void planosPorProvaSemTokenRetorna401() {
        given().when().get("/planos/prova/1").then().statusCode(401);
    }
}
