package br.edu.ifrs.qualiflying;

import br.edu.ifrs.qualiflying.client.AtletaClient;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Map;

import static br.edu.ifrs.qualiflying.TokenHelper.atleta;
import static br.edu.ifrs.qualiflying.TokenHelper.atletaDTO;
import static br.edu.ifrs.qualiflying.TokenHelper.criarPlano;
import static br.edu.ifrs.qualiflying.TokenHelper.criarProva;
import static br.edu.ifrs.qualiflying.TokenHelper.criarTreino;
import static br.edu.ifrs.qualiflying.TokenHelper.novoId;
import static br.edu.ifrs.qualiflying.TokenHelper.planoBody;
import static br.edu.ifrs.qualiflying.TokenHelper.token;
import static br.edu.ifrs.qualiflying.TokenHelper.treinador;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@QuarkusTest
class PlanoResourceTest {

    @InjectMock
    @RestClient
    AtletaClient atletaClient;

    @BeforeEach
    void setUp() {
        Mockito.reset(atletaClient);
        when(atletaClient.buscarPorId(anyLong())).thenAnswer(inv -> atletaDTO(inv.getArgument(0)));
    }

    // ------------------------------------------------------------------ CRUD

    @Test
    void crudCompletoComoTreinador() {
        long treinadorId = novoId();
        long atletaId = novoId();
        long provaId = criarProva("Maratona POA");
        String tk = treinador(treinadorId);

        long id = given().auth().oauth2(tk).contentType(ContentType.JSON)
                .body(planoBody(atletaId, provaId))
                .when().post("/planos")
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");

        given().auth().oauth2(tk).when().get("/planos/" + id)
                .then().statusCode(200)
                .body("id", equalTo((int) id))
                .body("atletaId", equalTo((int) atletaId))
                .body("treinadorId", equalTo((int) treinadorId))
                .body("provaId", equalTo((int) provaId))
                .body("nome", equalTo("Plano Maratona"))
                .body("dataInicio", equalTo("2027-01-01"))
                .body("dataFim", equalTo("2027-04-30"))
                .body("status", equalTo("ATIVO"));

        Map<String, Object> upd = planoBody(atletaId, provaId);
        upd.put("nome", "Plano Revisado");
        upd.put("status", "CONCLUIDO");
        given().auth().oauth2(tk).contentType(ContentType.JSON).body(upd)
                .when().put("/planos/" + id)
                .then().statusCode(200)
                .body("nome", equalTo("Plano Revisado"))
                .body("status", equalTo("CONCLUIDO"));

        given().auth().oauth2(tk).when().get("/planos/atleta/" + atletaId)
                .then().statusCode(200)
                .body("$", hasSize(1))
                .body("[0].nome", equalTo("Plano Revisado"));

        given().auth().oauth2(tk).when().delete("/planos/" + id)
                .then().statusCode(204);

        given().auth().oauth2(tk).when().get("/planos/" + id)
                .then().statusCode(404)
                .body("status", equalTo(404));
    }

    @Test
    void locationApontaParaPlanoCriado() {
        long atletaId = novoId();
        var resp = given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(planoBody(atletaId, null))
                .when().post("/planos")
                .then().statusCode(201)
                .body("id", notNullValue())
                .body("provaId", equalTo(null))
                .extract();
        long id = resp.jsonPath().getLong("id");
        org.hamcrest.MatcherAssert.assertThat(resp.header("Location"), endsWith("/planos/" + id));
    }

    @Test
    void treinadorIdEhOSubDoToken() {
        long treinadorId = novoId();
        given().auth().oauth2(treinador(treinadorId)).contentType(ContentType.JSON)
                .body(planoBody(novoId(), null))
                .when().post("/planos")
                .then().statusCode(201)
                .body("treinadorId", equalTo((int) treinadorId));
    }

    @Test
    void treinadorIdNoCorpoEhIgnorado() {
        long treinadorId = novoId();
        Map<String, Object> body = planoBody(novoId(), null);
        body.put("treinadorId", 999999999);
        given().auth().oauth2(treinador(treinadorId)).contentType(ContentType.JSON)
                .body(body)
                .when().post("/planos")
                .then().statusCode(201)
                .body("treinadorId", equalTo((int) treinadorId));
    }

    @Test
    void subNaoNumericoRetorna403() {
        given().auth().oauth2(token("abc", "TREINADOR")).contentType(ContentType.JSON)
                .body(planoBody(novoId(), null))
                .when().post("/planos")
                .then().statusCode(403);
    }

    // ------------------------------------------------------------------ integracao ms-atletas

    @Test
    void atletaValidoRetorna201EConsultaMsAtletasUmaVez() {
        long atletaId = novoId();
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(planoBody(atletaId, null))
                .when().post("/planos")
                .then().statusCode(201)
                .body("atletaId", equalTo((int) atletaId));
        verify(atletaClient, times(1)).buscarPorId(atletaId);
    }

    @Test
    void atletaInexistenteRetorna422SemRetry() {
        long atletaId = novoId();
        when(atletaClient.buscarPorId(atletaId)).thenThrow(new WebApplicationException(404));

        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(planoBody(atletaId, null))
                .when().post("/planos")
                .then().statusCode(422)
                .body("status", equalTo(422))
                .body("mensagem", containsString(String.valueOf(atletaId)));

        verify(atletaClient, times(1)).buscarPorId(atletaId);
        semPlanosDoAtleta(atletaId);
    }

    @Test
    void msAtletasForaDoArProcessingExceptionRetorna503ComRetry() {
        long atletaId = novoId();
        when(atletaClient.buscarPorId(atletaId)).thenThrow(new ProcessingException("Connection refused"));

        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(planoBody(atletaId, null))
                .when().post("/planos")
                .then().statusCode(503)
                .body("status", equalTo(503));

        verify(atletaClient, times(3)).buscarPorId(atletaId);
        semPlanosDoAtleta(atletaId);
    }

    @Test
    void msAtletasErro500Retorna503ComRetry() {
        long atletaId = novoId();
        when(atletaClient.buscarPorId(atletaId)).thenThrow(new WebApplicationException(500));

        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(planoBody(atletaId, null))
                .when().post("/planos")
                .then().statusCode(503);

        verify(atletaClient, times(3)).buscarPorId(atletaId);
        semPlanosDoAtleta(atletaId);
    }

    @Test
    void msAtletasRecuperaNaSegundaTentativaRetorna201() {
        long atletaId = novoId();
        when(atletaClient.buscarPorId(atletaId))
                .thenThrow(new ProcessingException("timeout"))
                .thenReturn(atletaDTO(atletaId));

        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(planoBody(atletaId, null))
                .when().post("/planos")
                .then().statusCode(201);

        verify(atletaClient, times(2)).buscarPorId(atletaId);
    }

    @Test
    void putSemMudarAtletaNaoConsultaMsAtletas() {
        long atletaId = novoId();
        long id = criarPlano(atletaId, null);
        Mockito.clearInvocations(atletaClient);

        Map<String, Object> upd = planoBody(atletaId, null);
        upd.put("nome", "Outro nome");
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON).body(upd)
                .when().put("/planos/" + id)
                .then().statusCode(200)
                .body("nome", equalTo("Outro nome"));

        verify(atletaClient, never()).buscarPorId(anyLong());
    }

    @Test
    void putMudandoAtletaConsultaMsAtletas() {
        long atletaId = novoId();
        long novoAtleta = novoId();
        long id = criarPlano(atletaId, null);
        Mockito.clearInvocations(atletaClient);

        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(planoBody(novoAtleta, null))
                .when().put("/planos/" + id)
                .then().statusCode(200)
                .body("atletaId", equalTo((int) novoAtleta));

        verify(atletaClient, times(1)).buscarPorId(novoAtleta);
    }

    @Test
    void putMudandoParaAtletaInexistenteRetorna422ENaoAltera() {
        long atletaId = novoId();
        long inexistente = novoId();
        long id = criarPlano(atletaId, null);
        when(atletaClient.buscarPorId(inexistente)).thenThrow(new WebApplicationException(404));

        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(planoBody(inexistente, null))
                .when().put("/planos/" + id)
                .then().statusCode(422);

        given().auth().oauth2(treinador(novoId())).when().get("/planos/" + id)
                .then().statusCode(200)
                .body("atletaId", equalTo((int) atletaId));
    }

    // ------------------------------------------------------------------ validacoes

    @Test
    void provaInexistenteRetorna422() {
        long atletaId = novoId();
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(planoBody(atletaId, 987654321L))
                .when().post("/planos")
                .then().statusCode(422)
                .body("status", equalTo(422));
        verify(atletaClient, never()).buscarPorId(anyLong());
    }

    @Test
    void dataFimAnteriorADataInicioRetorna400() {
        Map<String, Object> body = planoBody(novoId(), null);
        body.put("dataInicio", "2027-05-01");
        body.put("dataFim", "2027-04-01");
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON).body(body)
                .when().post("/planos")
                .then().statusCode(400)
                .body("status", equalTo(400));
        verify(atletaClient, never()).buscarPorId(anyLong());
    }

    @Test
    void camposObrigatoriosAusentesRetorna400() {
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON).body("{}")
                .when().post("/planos")
                .then().statusCode(400);
    }

    @Test
    void corpoAusenteRetorna400() {
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .when().post("/planos")
                .then().statusCode(400);
    }

    @Test
    void putPlanoInexistenteRetorna404() {
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(planoBody(novoId(), null))
                .when().put("/planos/987654321")
                .then().statusCode(404);
    }

    @Test
    void deletePlanoInexistenteRetorna404() {
        given().auth().oauth2(treinador(novoId()))
                .when().delete("/planos/987654321")
                .then().statusCode(404);
    }

    // ------------------------------------------------------------------ autorizacao

    @Test
    void semTokenRetorna401() {
        given().contentType(ContentType.JSON).body(planoBody(novoId(), null))
                .when().post("/planos").then().statusCode(401);
        given().when().get("/planos/1").then().statusCode(401);
        given().when().get("/planos/atleta/1").then().statusCode(401);
        given().contentType(ContentType.JSON).body(planoBody(novoId(), null))
                .when().put("/planos/1").then().statusCode(401);
        given().when().delete("/planos/1").then().statusCode(401);
    }

    @Test
    void atletaNaoPodeCriarAlterarOuRemover() {
        long atletaId = novoId();
        long id = criarPlano(atletaId, null);
        String tk = atleta(atletaId);

        given().auth().oauth2(tk).contentType(ContentType.JSON).body(planoBody(atletaId, null))
                .when().post("/planos").then().statusCode(403);
        given().auth().oauth2(tk).contentType(ContentType.JSON).body(planoBody(atletaId, null))
                .when().put("/planos/" + id).then().statusCode(403);
        given().auth().oauth2(tk)
                .when().delete("/planos/" + id).then().statusCode(403);

        given().auth().oauth2(treinador(novoId())).when().get("/planos/" + id)
                .then().statusCode(200);
    }

    @Test
    void atletaLeProprioPlanoMasNaoODeOutro() {
        long atletaId = novoId();
        long outroAtleta = novoId();
        long meu = criarPlano(atletaId, null);
        long deOutro = criarPlano(outroAtleta, null);
        String tk = atleta(atletaId);

        given().auth().oauth2(tk).when().get("/planos/" + meu)
                .then().statusCode(200).body("atletaId", equalTo((int) atletaId));
        given().auth().oauth2(tk).when().get("/planos/" + deOutro)
                .then().statusCode(403);

        given().auth().oauth2(tk).when().get("/planos/atleta/" + atletaId)
                .then().statusCode(200).body("$", hasSize(1));
        given().auth().oauth2(tk).when().get("/planos/atleta/" + outroAtleta)
                .then().statusCode(403);
    }

    // ------------------------------------------------------------------ cascata

    @Test
    void deletePlanoRemoveTreinos() {
        long atletaId = novoId();
        long planoId = criarPlano(atletaId, null);
        long t1 = criarTreino(planoId);
        long t2 = criarTreino(planoId);
        String tk = treinador(novoId());

        given().auth().oauth2(tk).when().get("/treinos/plano/" + planoId)
                .then().statusCode(200).body("$", hasSize(2));

        given().auth().oauth2(tk).when().delete("/planos/" + planoId)
                .then().statusCode(204);

        given().auth().oauth2(tk).when().get("/treinos/" + t1).then().statusCode(404);
        given().auth().oauth2(tk).when().get("/treinos/" + t2).then().statusCode(404);
    }

    // ------------------------------------------------------------------ helpers

    private static void semPlanosDoAtleta(long atletaId) {
        given().auth().oauth2(treinador(novoId())).when().get("/planos/atleta/" + atletaId)
                .then().statusCode(200).body("$", hasSize(0));
    }
}
