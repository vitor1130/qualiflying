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

import static br.edu.ifrs.qualiflying.TokenHelper.atleta;
import static br.edu.ifrs.qualiflying.TokenHelper.criarSessao;
import static br.edu.ifrs.qualiflying.TokenHelper.novoId;
import static br.edu.ifrs.qualiflying.TokenHelper.sessaoBody;
import static br.edu.ifrs.qualiflying.TokenHelper.treinador;
import static br.edu.ifrs.qualiflying.TokenHelper.treinoDTO;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/** Resumo geral e evolucao mensal: calculos via API, recalculo apos PUT/DELETE e autorizacao. */
@QuarkusTest
class DesempenhoResourceTest {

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

    private static void resumoEsperado(long atletaId, double distancia, int tempo, double pace, String paceFmt,
                                       int treinos, double maior) {
        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/resumo")
                .then().statusCode(200)
                .body("atletaId", equalTo((int) atletaId))
                .body("periodo", equalTo("GERAL"))
                .body("distanciaTotal", equalTo(distancia))
                .body("tempoTotal", equalTo(tempo))
                .body("paceMedio", equalTo(pace))
                .body("paceFormatado", equalTo(paceFmt))
                .body("treinosRealizados", equalTo(treinos))
                .body("maiorDistancia", equalTo(maior));
    }

    // ------------------------------------------------------------------ resumo

    @Test
    void atletaSemSessoesTemResumoZerado() {
        long atletaId = novoId();
        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/resumo")
                .then().statusCode(200)
                .body("id", nullValue())
                .body("atletaId", equalTo((int) atletaId))
                .body("periodo", equalTo("GERAL"))
                .body("distanciaTotal", equalTo(0.0))
                .body("tempoTotal", equalTo(0))
                .body("paceMedio", equalTo(0.0))
                .body("paceFormatado", equalTo("00:00"))
                .body("treinosRealizados", equalTo(0))
                .body("maiorDistancia", equalTo(0.0));

        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/evolucao")
                .then().statusCode(200)
                .body("atletaId", equalTo((int) atletaId))
                .body("meses", hasSize(0));
    }

    @Test
    void resumoGeralUsaPacePonderado() {
        long atletaId = novoId();
        criarSessao(atletaId, "2026-01-10", 10.0, 3000); // 5.00
        criarSessao(atletaId, "2026-01-12", 2.0, 840);   // 7.00
        // (3840/60)/12 = 5.33 (media simples dos paces seria 6.00)
        resumoEsperado(atletaId, 12.0, 3840, 5.33, "05:20", 2, 10.0);

        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/resumo")
                .then().body("id", notNullValue());
    }

    @Test
    void resumoEEvolucaoComSessoesEmMesesDistintos() {
        long atletaId = novoId();
        // criadas fora de ordem cronologica
        criarSessao(atletaId, "2026-03-03", 6.0, 1800);   // mar: 5.00
        criarSessao(atletaId, "2026-01-20", 5.0, 1575);   // jan: 5.25
        criarSessao(atletaId, "2026-02-05", 12.0, 3240);  // fev: 4.50
        criarSessao(atletaId, "2026-01-10", 10.0, 3000);  // jan: 5.00

        // geral: 33 km, 9615 s, (9615/60)/33 = 4.856 -> 4.86 ("04:52")
        resumoEsperado(atletaId, 33.0, 9615, 4.86, "04:52", 4, 12.0);

        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/evolucao")
                .then().statusCode(200)
                .body("atletaId", equalTo((int) atletaId))
                .body("meses", hasSize(3))
                // janeiro: 15 km, 4575 s, (4575/60)/15 = 5.083 -> 5.08
                .body("meses[0].periodo", equalTo("2026-01"))
                .body("meses[0].distanciaTotal", equalTo(15.0))
                .body("meses[0].tempoTotal", equalTo(4575))
                .body("meses[0].paceMedio", equalTo(5.08))
                .body("meses[0].paceFormatado", equalTo("05:05"))
                .body("meses[0].treinosRealizados", equalTo(2))
                .body("meses[0].maiorDistancia", equalTo(10.0))
                .body("meses[0].variacaoPacePercentual", nullValue())
                .body("meses[0].variacaoDistanciaPercentual", nullValue())
                // fevereiro: pace (4.50-5.08)/5.08 = -11.42%; distancia (12-15)/15 = -20%
                .body("meses[1].periodo", equalTo("2026-02"))
                .body("meses[1].distanciaTotal", equalTo(12.0))
                .body("meses[1].tempoTotal", equalTo(3240))
                .body("meses[1].paceMedio", equalTo(4.5))
                .body("meses[1].paceFormatado", equalTo("04:30"))
                .body("meses[1].treinosRealizados", equalTo(1))
                .body("meses[1].maiorDistancia", equalTo(12.0))
                .body("meses[1].variacaoPacePercentual", equalTo(-11.42))
                .body("meses[1].variacaoDistanciaPercentual", equalTo(-20.0))
                // marco: pace (5.00-4.50)/4.50 = 11.11%; distancia (6-12)/12 = -50%
                .body("meses[2].periodo", equalTo("2026-03"))
                .body("meses[2].distanciaTotal", equalTo(6.0))
                .body("meses[2].tempoTotal", equalTo(1800))
                .body("meses[2].paceMedio", equalTo(5.0))
                .body("meses[2].treinosRealizados", equalTo(1))
                .body("meses[2].variacaoPacePercentual", equalTo(11.11))
                .body("meses[2].variacaoDistanciaPercentual", equalTo(-50.0));
    }

    @Test
    void evolucaoOrdenadaAtravesDeAnos() {
        long atletaId = novoId();
        criarSessao(atletaId, "2027-01-05", 10.0, 3000);
        criarSessao(atletaId, "2026-12-20", 10.0, 3000);
        criarSessao(atletaId, "2026-11-02", 10.0, 3000);

        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/evolucao")
                .then().statusCode(200)
                .body("meses", hasSize(3))
                .body("meses[0].periodo", equalTo("2026-11"))
                .body("meses[1].periodo", equalTo("2026-12"))
                .body("meses[2].periodo", equalTo("2027-01"))
                .body("meses[1].variacaoPacePercentual", equalTo(0.0))
                .body("meses[2].variacaoDistanciaPercentual", equalTo(0.0));
    }

    @Test
    void putRecalculaResumoInclusiveMudandoDeMes() {
        long atletaId = novoId();
        long s1 = criarSessao(atletaId, "2026-01-10", 10.0, 3000);
        long s2 = criarSessao(atletaId, "2026-01-12", 2.0, 840);
        resumoEsperado(atletaId, 12.0, 3840, 5.33, "05:20", 2, 10.0);
        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/evolucao")
                .then().body("meses", hasSize(1))
                .body("meses[0].periodo", equalTo("2026-01"))
                .body("meses[0].treinosRealizados", equalTo(2));

        // s2 passa para fevereiro com 8 km / 2400 s (pace 5.00)
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON)
                .body(sessaoBody(atletaId, novoId(), "2026-02-10", 8.0, 2400))
                .when().put("/sessoes/" + s2)
                .then().statusCode(200)
                .body("paceMedio", equalTo(5.0));

        // geral: 18 km, 5400 s, pace 5.00, maior 10
        resumoEsperado(atletaId, 18.0, 5400, 5.0, "05:00", 2, 10.0);
        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/evolucao")
                .then().statusCode(200)
                .body("meses", hasSize(2))
                .body("meses[0].periodo", equalTo("2026-01"))
                .body("meses[0].distanciaTotal", equalTo(10.0))
                .body("meses[0].tempoTotal", equalTo(3000))
                .body("meses[0].treinosRealizados", equalTo(1))
                .body("meses[1].periodo", equalTo("2026-02"))
                .body("meses[1].distanciaTotal", equalTo(8.0))
                .body("meses[1].tempoTotal", equalTo(2400))
                .body("meses[1].treinosRealizados", equalTo(1))
                .body("meses[1].variacaoPacePercentual", equalTo(0.0))
                .body("meses[1].variacaoDistanciaPercentual", equalTo(-20.0));

        // s1 vira a maior: 21 km / 6300 s -> geral 29 km, 8700 s, (8700/60)/29 = 5.00, maior 21
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON)
                .body(sessaoBody(atletaId, novoId(), "2026-01-10", 21.0, 6300))
                .when().put("/sessoes/" + s1)
                .then().statusCode(200);
        resumoEsperado(atletaId, 29.0, 8700, 5.0, "05:00", 2, 21.0);
    }

    @Test
    void deleteRecalculaResumoEEvolucao() {
        long atletaId = novoId();
        long jan = criarSessao(atletaId, "2026-01-10", 10.0, 3000);
        long fev = criarSessao(atletaId, "2026-02-10", 8.0, 2400);
        resumoEsperado(atletaId, 18.0, 5400, 5.0, "05:00", 2, 10.0);

        given().auth().oauth2(atleta(atletaId)).when().delete("/sessoes/" + jan)
                .then().statusCode(204);
        resumoEsperado(atletaId, 8.0, 2400, 5.0, "05:00", 1, 8.0);
        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/evolucao")
                .then().statusCode(200)
                .body("meses", hasSize(1))
                .body("meses[0].periodo", equalTo("2026-02"))
                .body("meses[0].variacaoPacePercentual", nullValue())
                .body("meses[0].variacaoDistanciaPercentual", nullValue());

        given().auth().oauth2(atleta(atletaId)).when().delete("/sessoes/" + fev)
                .then().statusCode(204);
        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/resumo")
                .then().statusCode(200)
                .body("id", nullValue())
                .body("distanciaTotal", equalTo(0.0))
                .body("tempoTotal", equalTo(0))
                .body("paceMedio", equalTo(0.0))
                .body("paceFormatado", equalTo("00:00"))
                .body("treinosRealizados", equalTo(0))
                .body("maiorDistancia", equalTo(0.0));
        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/evolucao")
                .then().statusCode(200)
                .body("meses", hasSize(0));
    }

    @Test
    void resumosDeAtletasDiferentesSaoIsolados() {
        long a1 = novoId();
        long a2 = novoId();
        criarSessao(a1, "2026-01-10", 10.0, 3000);
        criarSessao(a2, "2026-01-10", 5.0, 1575);
        resumoEsperado(a1, 10.0, 3000, 5.0, "05:00", 1, 10.0);
        resumoEsperado(a2, 5.0, 1575, 5.25, "05:15", 1, 5.0);
    }

    // ------------------------------------------------------------------ autorizacao

    @Test
    void semTokenRetorna401() {
        long atletaId = novoId();
        given().when().get("/desempenho/atleta/" + atletaId + "/resumo").then().statusCode(401);
        given().when().get("/desempenho/atleta/" + atletaId + "/evolucao").then().statusCode(401);
    }

    @Test
    void atletaNaoLeDesempenhoDeOutro() {
        long atletaId = novoId();
        criarSessao(atletaId, "2026-01-10", 10.0, 3000);
        String outro = atleta(novoId());
        given().auth().oauth2(outro).when().get("/desempenho/atleta/" + atletaId + "/resumo")
                .then().statusCode(403);
        given().auth().oauth2(outro).when().get("/desempenho/atleta/" + atletaId + "/evolucao")
                .then().statusCode(403);
    }

    @Test
    void treinadorLeDesempenhoDeQualquerAtleta() {
        long atletaId = novoId();
        criarSessao(atletaId, "2026-01-10", 10.0, 3000);
        String tk = treinador(novoId());
        given().auth().oauth2(tk).when().get("/desempenho/atleta/" + atletaId + "/resumo")
                .then().statusCode(200)
                .body("distanciaTotal", equalTo(10.0))
                .body("treinosRealizados", equalTo(1));
        given().auth().oauth2(tk).when().get("/desempenho/atleta/" + atletaId + "/evolucao")
                .then().statusCode(200)
                .body("meses", hasSize(1));
    }
}
