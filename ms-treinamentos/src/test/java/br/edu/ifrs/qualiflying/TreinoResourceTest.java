package br.edu.ifrs.qualiflying;

import br.edu.ifrs.qualiflying.client.AtletaClient;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Map;

import static br.edu.ifrs.qualiflying.TokenHelper.atleta;
import static br.edu.ifrs.qualiflying.TokenHelper.atletaDTO;
import static br.edu.ifrs.qualiflying.TokenHelper.criarPlano;
import static br.edu.ifrs.qualiflying.TokenHelper.criarTreino;
import static br.edu.ifrs.qualiflying.TokenHelper.novoId;
import static br.edu.ifrs.qualiflying.TokenHelper.treinador;
import static br.edu.ifrs.qualiflying.TokenHelper.treinoBody;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

@QuarkusTest
class TreinoResourceTest {

    @InjectMock
    @RestClient
    AtletaClient atletaClient;

    @BeforeEach
    void setUp() {
        Mockito.reset(atletaClient);
        when(atletaClient.buscarPorId(anyLong())).thenAnswer(inv -> atletaDTO(inv.getArgument(0)));
    }

    @Test
    void crudCompletoComoTreinador() {
        long planoId = criarPlano(novoId(), null);
        String tk = treinador(novoId());

        var criado = given().auth().oauth2(tk).contentType(ContentType.JSON)
                .body(treinoBody(planoId))
                .when().post("/treinos")
                .then().statusCode(201)
                .body("planoId", equalTo((int) planoId))
                .body("tipo", equalTo("INTERVALADO"))
                .body("paceAlvo", equalTo("05:15"))
                .body("duracao", equalTo(55))
                .body("distancia", equalTo(10.5f))
                .body("data", equalTo("2027-01-05"))
                .body("status", equalTo("PLANEJADO"))
                .extract();
        long id = criado.jsonPath().getLong("id");
        assertThat(criado.header("Location"), endsWith("/treinos/" + id));

        given().auth().oauth2(tk).when().get("/treinos/" + id)
                .then().statusCode(200)
                .body("id", equalTo((int) id))
                .body("descricao", equalTo("8x400m"));

        Map<String, Object> upd = treinoBody(planoId);
        upd.put("tipo", "LONGAO");
        upd.put("paceAlvo", "6:00");
        upd.put("status", "REALIZADO");
        given().auth().oauth2(tk).contentType(ContentType.JSON).body(upd)
                .when().put("/treinos/" + id)
                .then().statusCode(200)
                .body("tipo", equalTo("LONGAO"))
                .body("paceAlvo", equalTo("6:00"))
                .body("status", equalTo("REALIZADO"));

        given().auth().oauth2(tk).when().get("/treinos/plano/" + planoId)
                .then().statusCode(200)
                .body("$", hasSize(1))
                .body("[0].tipo", equalTo("LONGAO"));

        given().auth().oauth2(tk).when().delete("/treinos/" + id)
                .then().statusCode(204);

        given().auth().oauth2(tk).when().get("/treinos/" + id)
                .then().statusCode(404)
                .body("status", equalTo(404));
    }

    @Test
    void planoInexistenteNoCorpoRetorna422() {
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(treinoBody(987654321L))
                .when().post("/treinos")
                .then().statusCode(422)
                .body("status", equalTo(422))
                .body("mensagem", containsString("987654321"));
    }

    @Test
    void putComPlanoInexistenteRetorna422() {
        long planoId = criarPlano(novoId(), null);
        long id = criarTreino(planoId);
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(treinoBody(987654321L))
                .when().put("/treinos/" + id)
                .then().statusCode(422);
    }

    @Test
    void paceInvalidoRetorna400() {
        long planoId = criarPlano(novoId(), null);
        for (String pace : new String[]{"5:75", "abc", "60:00", "5:5", "05:15:00"}) {
            Map<String, Object> body = treinoBody(planoId);
            body.put("paceAlvo", pace);
            given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON).body(body)
                    .when().post("/treinos")
                    .then().statusCode(400)
                    .body("status", equalTo(400))
                    .body("mensagem", containsString("paceAlvo"));
        }
        given().auth().oauth2(treinador(novoId())).when().get("/treinos/plano/" + planoId)
                .then().statusCode(200).body("$", hasSize(0));
    }

    @Test
    void camposObrigatoriosAusentesRetorna400() {
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON).body("{}")
                .when().post("/treinos")
                .then().statusCode(400);
    }

    @Test
    void treinoInexistenteRetorna404() {
        String tk = treinador(novoId());
        given().auth().oauth2(tk).when().get("/treinos/987654321").then().statusCode(404);
        given().auth().oauth2(tk).when().delete("/treinos/987654321").then().statusCode(404);
        long planoId = criarPlano(novoId(), null);
        given().auth().oauth2(tk).contentType(ContentType.JSON).body(treinoBody(planoId))
                .when().put("/treinos/987654321").then().statusCode(404);
    }

    @Test
    void listarTreinosDePlanoInexistenteRetorna404() {
        given().auth().oauth2(treinador(novoId())).when().get("/treinos/plano/987654321")
                .then().statusCode(404);
    }

    @Test
    void atletaSoVeTreinosDosPropriosPlanos() {
        long atletaId = novoId();
        long outroAtleta = novoId();
        long meuPlano = criarPlano(atletaId, null);
        long planoOutro = criarPlano(outroAtleta, null);
        long meuTreino = criarTreino(meuPlano);
        long treinoOutro = criarTreino(planoOutro);
        String tk = atleta(atletaId);

        given().auth().oauth2(tk).when().get("/treinos/" + meuTreino)
                .then().statusCode(200).body("planoId", equalTo((int) meuPlano));
        given().auth().oauth2(tk).when().get("/treinos/plano/" + meuPlano)
                .then().statusCode(200).body("$", hasSize(1));

        given().auth().oauth2(tk).when().get("/treinos/" + treinoOutro)
                .then().statusCode(403);
        given().auth().oauth2(tk).when().get("/treinos/plano/" + planoOutro)
                .then().statusCode(403);
    }

    @Test
    void atletaNaoPodeCriarAlterarOuRemover() {
        long atletaId = novoId();
        long planoId = criarPlano(atletaId, null);
        long id = criarTreino(planoId);
        String tk = atleta(atletaId);

        given().auth().oauth2(tk).contentType(ContentType.JSON).body(treinoBody(planoId))
                .when().post("/treinos").then().statusCode(403);
        given().auth().oauth2(tk).contentType(ContentType.JSON).body(treinoBody(planoId))
                .when().put("/treinos/" + id).then().statusCode(403);
        given().auth().oauth2(tk).when().delete("/treinos/" + id).then().statusCode(403);

        given().auth().oauth2(treinador(novoId())).when().get("/treinos/" + id)
                .then().statusCode(200);
    }

    @Test
    void semTokenRetorna401() {
        given().contentType(ContentType.JSON).body(treinoBody(1L))
                .when().post("/treinos").then().statusCode(401);
        given().when().get("/treinos/1").then().statusCode(401);
        given().when().get("/treinos/plano/1").then().statusCode(401);
        given().contentType(ContentType.JSON).body(treinoBody(1L))
                .when().put("/treinos/1").then().statusCode(401);
        given().when().delete("/treinos/1").then().statusCode(401);
    }
}
