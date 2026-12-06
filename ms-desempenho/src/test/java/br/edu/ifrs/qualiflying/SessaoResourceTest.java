package br.edu.ifrs.qualiflying;

import br.edu.ifrs.qualiflying.client.TreinoClient;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Map;
import java.util.function.Consumer;

import static br.edu.ifrs.qualiflying.TokenHelper.atleta;
import static br.edu.ifrs.qualiflying.TokenHelper.criarSessao;
import static br.edu.ifrs.qualiflying.TokenHelper.novoId;
import static br.edu.ifrs.qualiflying.TokenHelper.sessaoBody;
import static br.edu.ifrs.qualiflying.TokenHelper.token;
import static br.edu.ifrs.qualiflying.TokenHelper.treinador;
import static br.edu.ifrs.qualiflying.TokenHelper.treinoDTO;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** CRUD de sessoes, autorizacao por JWT, validacao e 404. */
@QuarkusTest
class SessaoResourceTest {

    @InjectMock
    @RestClient
    TreinoClient treinoClient;

    @BeforeAll
    static void config() {
        TokenHelper.configurarRestAssured();
    }

    @BeforeEach
    void setUp() {
        Mockito.reset(treinoClient);
        when(treinoClient.buscarPorId(anyLong())).thenAnswer(inv -> treinoDTO(inv.getArgument(0)));
    }

    // ------------------------------------------------------------------ POST

    @Test
    void atletaCriaSessaoPropriaComPaceCalculado() {
        long atletaId = novoId();
        long treinoId = novoId();
        var resp = given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON)
                .body(sessaoBody(atletaId, treinoId, "2026-02-14", 5.0, 1575))
                .when().post("/sessoes")
                .then().statusCode(201)
                .body("id", notNullValue())
                .body("atletaId", equalTo((int) atletaId))
                .body("treinoId", equalTo((int) treinoId))
                .body("data", equalTo("2026-02-14"))
                .body("distancia", equalTo(5.0))
                .body("tempo", equalTo(1575))
                .body("paceMedio", equalTo(5.25))
                .body("paceFormatado", equalTo("05:15"))
                .body("frequenciaCardiaca", equalTo(150))
                .body("calorias", equalTo(600))
                .body("percepcaoEsforco", equalTo(7))
                .body("observacoes", equalTo("Sessao de teste"))
                .extract();
        long id = resp.jsonPath().getLong("id");
        assertThat(resp.header("Location"), endsWith("/sessoes/" + id));
        verify(treinoClient, times(1)).buscarPorId(treinoId);

        given().auth().oauth2(atleta(atletaId)).when().get("/sessoes/" + id)
                .then().statusCode(200)
                .body("id", equalTo((int) id))
                .body("paceMedio", equalTo(5.25));
    }

    @Test
    void paceEnviadoPeloClienteEhIgnorado() {
        long atletaId = novoId();
        Map<String, Object> body = sessaoBody(atletaId, novoId(), "2026-01-10", 10.0, 3000);
        body.put("paceMedio", 1.0);
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON).body(body)
                .when().post("/sessoes")
                .then().statusCode(201)
                .body("paceMedio", equalTo(5.0))
                .body("paceFormatado", equalTo("05:00"));
    }

    @Test
    void camposOpcionaisPodemSerOmitidos() {
        long atletaId = novoId();
        Map<String, Object> body = sessaoBody(atletaId);
        body.remove("frequenciaCardiaca");
        body.remove("calorias");
        body.remove("percepcaoEsforco");
        body.remove("observacoes");
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON).body(body)
                .when().post("/sessoes")
                .then().statusCode(201)
                .body("frequenciaCardiaca", nullValue())
                .body("percepcaoEsforco", nullValue());
    }

    @Test
    void postSemTokenRetorna401() {
        long atletaId = novoId();
        given().contentType(ContentType.JSON).body(sessaoBody(atletaId))
                .when().post("/sessoes")
                .then().statusCode(401);
        verify(treinoClient, never()).buscarPorId(anyLong());
    }

    @Test
    void postComTokenInvalidoRetorna401() {
        given().auth().oauth2("token.invalido.xyz").contentType(ContentType.JSON).body(sessaoBody(novoId()))
                .when().post("/sessoes")
                .then().statusCode(401);
    }

    @Test
    void treinadorNaoPodeRegistrarSessao() {
        long atletaId = novoId();
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON).body(sessaoBody(atletaId))
                .when().post("/sessoes")
                .then().statusCode(403);
        verify(treinoClient, never()).buscarPorId(anyLong());
    }

    @Test
    void atletaNaoPodeRegistrarSessaoParaOutroAtleta() {
        long atletaId = novoId();
        long outro = novoId();
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON).body(sessaoBody(outro))
                .when().post("/sessoes")
                .then().statusCode(403);
        verify(treinoClient, never()).buscarPorId(anyLong());

        given().auth().oauth2(treinador(novoId())).when().get("/sessoes/atleta/" + outro)
                .then().statusCode(200).body("$", hasSize(0));
    }

    @Test
    void subNaoNumericoRetorna403() {
        given().auth().oauth2(token("abc", "ATLETA")).contentType(ContentType.JSON).body(sessaoBody(novoId()))
                .when().post("/sessoes")
                .then().statusCode(403);
    }

    // ------------------------------------------------------------------ validacao

    private void esperar400(Consumer<Map<String, Object>> alteracao, String campo) {
        long atletaId = novoId();
        Map<String, Object> body = sessaoBody(atletaId);
        alteracao.accept(body);
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON).body(body)
                .when().post("/sessoes")
                .then().statusCode(400)
                .body("status", equalTo(400))
                .body("mensagem", containsString(campo));
    }

    @Test
    void bodyInvalidoRetorna400SemChamarMsTreinamentos() {
        esperar400(b -> b.put("distancia", -1.0), "distancia");
        esperar400(b -> b.put("distancia", 0.0), "distancia");
        esperar400(b -> b.put("tempo", 0), "tempo");
        esperar400(b -> b.put("tempo", -30), "tempo");
        esperar400(b -> b.put("percepcaoEsforco", 11), "percepcaoEsforco");
        esperar400(b -> b.put("percepcaoEsforco", 0), "percepcaoEsforco");
        esperar400(b -> b.put("frequenciaCardiaca", 0), "frequenciaCardiaca");
        esperar400(b -> b.put("calorias", -1), "calorias");
        esperar400(b -> b.put("observacoes", "x".repeat(501)), "observacoes");
        esperar400(b -> b.remove("atletaId"), "atletaId");
        esperar400(b -> b.remove("treinoId"), "treinoId");
        esperar400(b -> b.remove("data"), "data");
        esperar400(b -> b.remove("distancia"), "distancia");
        esperar400(b -> b.remove("tempo"), "tempo");
        verify(treinoClient, never()).buscarPorId(anyLong());
    }

    @Test
    void variosCamposInvalidosSaoTodosReportados() {
        long atletaId = novoId();
        Map<String, Object> body = sessaoBody(atletaId);
        body.put("distancia", -3.0);
        body.put("percepcaoEsforco", 11);
        body.remove("data");
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON).body(body)
                .when().post("/sessoes")
                .then().statusCode(400)
                .body("mensagem", containsString("distancia"))
                .body("mensagem", containsString("percepcaoEsforco"))
                .body("mensagem", containsString("data"));
        verify(treinoClient, never()).buscarPorId(anyLong());
    }

    @Test
    void observacoesCom500CaracteresEhAceito() {
        long atletaId = novoId();
        Map<String, Object> body = sessaoBody(atletaId);
        body.put("observacoes", "x".repeat(500));
        body.put("percepcaoEsforco", 10);
        body.put("calorias", 0);
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON).body(body)
                .when().post("/sessoes")
                .then().statusCode(201);
    }

    @Test
    void corpoVazioOuDataMalFormatadaRetorna400() {
        long atletaId = novoId();
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON)
                .when().post("/sessoes")
                .then().statusCode(400);

        Map<String, Object> body = sessaoBody(atletaId);
        body.put("data", "10/01/2026");
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON).body(body)
                .when().post("/sessoes")
                .then().statusCode(400);
        verify(treinoClient, never()).buscarPorId(anyLong());
    }

    // ------------------------------------------------------------------ GET

    @Test
    void sessaoInexistenteRetorna404() {
        given().auth().oauth2(atleta(novoId())).when().get("/sessoes/999999999")
                .then().statusCode(404)
                .body("status", equalTo(404));
        given().auth().oauth2(treinador(novoId())).when().get("/sessoes/999999999")
                .then().statusCode(404);
    }

    @Test
    void getSemTokenRetorna401() {
        long atletaId = novoId();
        long id = criarSessao(atletaId, "2026-01-10", 10.0, 3000);
        given().when().get("/sessoes/" + id).then().statusCode(401);
        given().when().get("/sessoes/atleta/" + atletaId).then().statusCode(401);
    }

    @Test
    void atletaNaoLeSessaoDeOutroAtleta() {
        long dono = novoId();
        long id = criarSessao(dono, "2026-01-10", 10.0, 3000);
        given().auth().oauth2(atleta(novoId())).when().get("/sessoes/" + id)
                .then().statusCode(403);
        given().auth().oauth2(atleta(novoId())).when().get("/sessoes/atleta/" + dono)
                .then().statusCode(403);
    }

    @Test
    void treinadorLeSessoesDeQualquerAtleta() {
        long atletaId = novoId();
        long id = criarSessao(atletaId, "2026-01-10", 10.0, 3000);
        given().auth().oauth2(treinador(novoId())).when().get("/sessoes/" + id)
                .then().statusCode(200)
                .body("atletaId", equalTo((int) atletaId));
        given().auth().oauth2(treinador(novoId())).when().get("/sessoes/atleta/" + atletaId)
                .then().statusCode(200)
                .body("$", hasSize(1));
    }

    @Test
    void listaPorAtletaOrdenadaPorDataEApenasDoAtleta() {
        long atletaId = novoId();
        criarSessao(atletaId, "2026-03-01", 6.0, 1800);
        criarSessao(atletaId, "2026-01-15", 10.0, 3000);
        criarSessao(atletaId, "2026-02-01", 5.0, 1575);
        criarSessao(novoId(), "2026-01-01", 21.0, 6300);

        given().auth().oauth2(atleta(atletaId)).when().get("/sessoes/atleta/" + atletaId)
                .then().statusCode(200)
                .body("$", hasSize(3))
                .body("[0].data", equalTo("2026-01-15"))
                .body("[1].data", equalTo("2026-02-01"))
                .body("[2].data", equalTo("2026-03-01"))
                .body("atletaId", org.hamcrest.Matchers.everyItem(equalTo((int) atletaId)));
    }

    @Test
    void atletaSemSessoesRetornaListaVazia() {
        long atletaId = novoId();
        given().auth().oauth2(atleta(atletaId)).when().get("/sessoes/atleta/" + atletaId)
                .then().statusCode(200).body("$", hasSize(0));
    }

    // ------------------------------------------------------------------ PUT

    @Test
    void atletaAtualizaPropriaSessaoERecalculaPace() {
        long atletaId = novoId();
        long id = criarSessao(atletaId, "2026-01-10", 10.0, 3000);
        long novoTreino = novoId();
        Mockito.clearInvocations(treinoClient);

        Map<String, Object> body = sessaoBody(atletaId, novoTreino, "2026-01-12", 5.0, 1575);
        body.put("observacoes", "Editada");
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON).body(body)
                .when().put("/sessoes/" + id)
                .then().statusCode(200)
                .body("id", equalTo((int) id))
                .body("treinoId", equalTo((int) novoTreino))
                .body("data", equalTo("2026-01-12"))
                .body("paceMedio", equalTo(5.25))
                .body("paceFormatado", equalTo("05:15"))
                .body("observacoes", equalTo("Editada"));
        verify(treinoClient, times(1)).buscarPorId(novoTreino);

        given().auth().oauth2(atleta(atletaId)).when().get("/sessoes/" + id)
                .then().statusCode(200)
                .body("distancia", equalTo(5.0))
                .body("tempo", equalTo(1575))
                .body("observacoes", equalTo("Editada"));
    }

    @Test
    void putSessaoInexistenteRetorna404() {
        long atletaId = novoId();
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON).body(sessaoBody(atletaId))
                .when().put("/sessoes/999999999")
                .then().statusCode(404);
        verify(treinoClient, never()).buscarPorId(anyLong());
    }

    @Test
    void atletaNaoEditaSessaoAlheia() {
        long dono = novoId();
        long id = criarSessao(dono, "2026-01-10", 10.0, 3000);
        long intruso = novoId();
        Mockito.clearInvocations(treinoClient);

        // corpo com o proprio id do intruso
        given().auth().oauth2(atleta(intruso)).contentType(ContentType.JSON).body(sessaoBody(intruso))
                .when().put("/sessoes/" + id)
                .then().statusCode(403);
        // corpo com o id do dono
        given().auth().oauth2(atleta(intruso)).contentType(ContentType.JSON).body(sessaoBody(dono))
                .when().put("/sessoes/" + id)
                .then().statusCode(403);
        verify(treinoClient, never()).buscarPorId(anyLong());

        given().auth().oauth2(atleta(dono)).when().get("/sessoes/" + id)
                .then().statusCode(200)
                .body("atletaId", equalTo((int) dono))
                .body("distancia", equalTo(10.0));
    }

    @Test
    void donoNaoPodeTransferirSessaoParaOutroAtleta() {
        long dono = novoId();
        long id = criarSessao(dono, "2026-01-10", 10.0, 3000);
        Mockito.clearInvocations(treinoClient);

        given().auth().oauth2(atleta(dono)).contentType(ContentType.JSON).body(sessaoBody(novoId()))
                .when().put("/sessoes/" + id)
                .then().statusCode(403);
        verify(treinoClient, never()).buscarPorId(anyLong());
    }

    @Test
    void treinadorNaoEditaSessao() {
        long atletaId = novoId();
        long id = criarSessao(atletaId, "2026-01-10", 10.0, 3000);
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON).body(sessaoBody(atletaId))
                .when().put("/sessoes/" + id)
                .then().statusCode(403);
    }

    @Test
    void putComBodyInvalidoRetorna400() {
        long atletaId = novoId();
        long id = criarSessao(atletaId, "2026-01-10", 10.0, 3000);
        Mockito.clearInvocations(treinoClient);
        Map<String, Object> body = sessaoBody(atletaId);
        body.put("percepcaoEsforco", 11);
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON).body(body)
                .when().put("/sessoes/" + id)
                .then().statusCode(400)
                .body("mensagem", containsString("percepcaoEsforco"));
        verify(treinoClient, never()).buscarPorId(anyLong());
    }

    @Test
    void putSemTokenRetorna401() {
        long atletaId = novoId();
        long id = criarSessao(atletaId, "2026-01-10", 10.0, 3000);
        given().contentType(ContentType.JSON).body(sessaoBody(atletaId))
                .when().put("/sessoes/" + id)
                .then().statusCode(401);
    }

    // ------------------------------------------------------------------ DELETE

    @Test
    void atletaExcluiPropriaSessao() {
        long atletaId = novoId();
        long id = criarSessao(atletaId, "2026-01-10", 10.0, 3000);
        given().auth().oauth2(atleta(atletaId)).when().delete("/sessoes/" + id)
                .then().statusCode(204);
        given().auth().oauth2(atleta(atletaId)).when().get("/sessoes/" + id)
                .then().statusCode(404);
        given().auth().oauth2(atleta(atletaId)).when().delete("/sessoes/" + id)
                .then().statusCode(404);
    }

    @Test
    void atletaNaoExcluiSessaoAlheia() {
        long dono = novoId();
        long id = criarSessao(dono, "2026-01-10", 10.0, 3000);
        given().auth().oauth2(atleta(novoId())).when().delete("/sessoes/" + id)
                .then().statusCode(403);
        given().auth().oauth2(treinador(novoId())).when().delete("/sessoes/" + id)
                .then().statusCode(403);
        given().when().delete("/sessoes/" + id)
                .then().statusCode(401);
        given().auth().oauth2(atleta(dono)).when().get("/sessoes/" + id)
                .then().statusCode(200);
    }

    @Test
    void deleteSessaoInexistenteRetorna404() {
        given().auth().oauth2(atleta(novoId())).when().delete("/sessoes/999999999")
                .then().statusCode(404);
    }
}
