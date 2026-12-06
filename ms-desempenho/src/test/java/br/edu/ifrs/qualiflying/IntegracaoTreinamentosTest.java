package br.edu.ifrs.qualiflying;

import br.edu.ifrs.qualiflying.client.TreinoClient;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static br.edu.ifrs.qualiflying.TokenHelper.atleta;
import static br.edu.ifrs.qualiflying.TokenHelper.criarSessao;
import static br.edu.ifrs.qualiflying.TokenHelper.novoId;
import static br.edu.ifrs.qualiflying.TokenHelper.sessaoBody;
import static br.edu.ifrs.qualiflying.TokenHelper.treinoDTO;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Integracao ms-desempenho -> ms-treinamentos com o TreinoClient mockado:
 * 404/403 sem retry, falhas tecnicas com @Retry (3 tentativas) e @Fallback (503),
 * e garantia de que nada e persistido quando a validacao do treino falha.
 */
@QuarkusTest
class IntegracaoTreinamentosTest {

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

    private static void postEsperando(long atletaId, long treinoId, int status) {
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON)
                .body(sessaoBody(atletaId, treinoId, "2026-01-10", 10.0, 3000))
                .when().post("/sessoes")
                .then().statusCode(status)
                .body("status", equalTo(status))
                .body("mensagem", notNullValue());
    }

    private static void nadaPersistido(long atletaId) {
        given().auth().oauth2(atleta(atletaId)).when().get("/sessoes/atleta/" + atletaId)
                .then().statusCode(200).body("$", hasSize(0));
        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/resumo")
                .then().statusCode(200)
                .body("treinosRealizados", equalTo(0))
                .body("distanciaTotal", equalTo(0.0))
                .body("tempoTotal", equalTo(0));
        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/evolucao")
                .then().statusCode(200).body("meses", hasSize(0));
    }

    @Test
    void treinoInexistenteRetorna422SemRetry() {
        long atletaId = novoId();
        long treinoId = novoId();
        when(treinoClient.buscarPorId(treinoId)).thenThrow(new WebApplicationException(404));

        postEsperando(atletaId, treinoId, 422);
        verify(treinoClient, times(1)).buscarPorId(treinoId);
        nadaPersistido(atletaId);
    }

    @Test
    void treinoDeOutroAtletaRetorna403SemRetry() {
        long atletaId = novoId();
        long treinoId = novoId();
        when(treinoClient.buscarPorId(treinoId)).thenThrow(new WebApplicationException(403));

        postEsperando(atletaId, treinoId, 403);
        verify(treinoClient, times(1)).buscarPorId(treinoId);
        nadaPersistido(atletaId);
    }

    @Test
    void msTreinamentosForaDoArProcessingExceptionRetorna503ComRetry() {
        long atletaId = novoId();
        long treinoId = novoId();
        when(treinoClient.buscarPorId(treinoId)).thenThrow(new ProcessingException("Connection refused"));

        postEsperando(atletaId, treinoId, 503);
        verify(treinoClient, times(3)).buscarPorId(treinoId);
        nadaPersistido(atletaId);
    }

    @Test
    void msTreinamentosErro500Retorna503ComRetry() {
        long atletaId = novoId();
        long treinoId = novoId();
        when(treinoClient.buscarPorId(treinoId)).thenThrow(new WebApplicationException(500));

        postEsperando(atletaId, treinoId, 503);
        verify(treinoClient, times(3)).buscarPorId(treinoId);
        nadaPersistido(atletaId);
    }

    @Test
    void msTreinamentosRespondendo401Retorna503ComRetry() {
        long atletaId = novoId();
        long treinoId = novoId();
        when(treinoClient.buscarPorId(treinoId)).thenThrow(new WebApplicationException(401));

        postEsperando(atletaId, treinoId, 503);
        verify(treinoClient, times(3)).buscarPorId(treinoId);
        nadaPersistido(atletaId);
    }

    @Test
    void msTreinamentosLentoEstouraTimeoutERetorna503() {
        long atletaId = novoId();
        long treinoId = novoId();
        when(treinoClient.buscarPorId(treinoId)).thenAnswer(inv -> {
            Thread.sleep(2600);
            return treinoDTO(treinoId);
        });

        postEsperando(atletaId, treinoId, 503);
        verify(treinoClient, times(3)).buscarPorId(treinoId);
        nadaPersistido(atletaId);
    }

    @Test
    void falhaTransitoriaSeguidaDeSucessoRetorna201() {
        long atletaId = novoId();
        long treinoId = novoId();
        when(treinoClient.buscarPorId(treinoId))
                .thenThrow(new ProcessingException("timeout"))
                .thenReturn(treinoDTO(treinoId));

        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON)
                .body(sessaoBody(atletaId, treinoId, "2026-01-10", 10.0, 3000))
                .when().post("/sessoes")
                .then().statusCode(201)
                .body("treinoId", equalTo((int) treinoId));
        verify(treinoClient, times(2)).buscarPorId(treinoId);

        given().auth().oauth2(atleta(atletaId)).when().get("/sessoes/atleta/" + atletaId)
                .then().statusCode(200).body("$", hasSize(1));
        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/resumo")
                .then().statusCode(200).body("treinosRealizados", equalTo(1));
    }

    @Test
    void duasFalhasSeguidasDeSucessoAindaRetorna201() {
        long atletaId = novoId();
        long treinoId = novoId();
        when(treinoClient.buscarPorId(treinoId))
                .thenThrow(new WebApplicationException(502))
                .thenThrow(new ProcessingException("reset"))
                .thenReturn(treinoDTO(treinoId));

        postEsperandoCriado(atletaId, treinoId);
        verify(treinoClient, times(3)).buscarPorId(treinoId);
    }

    private static void postEsperandoCriado(long atletaId, long treinoId) {
        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON)
                .body(sessaoBody(atletaId, treinoId, "2026-01-10", 10.0, 3000))
                .when().post("/sessoes")
                .then().statusCode(201);
    }

    @Test
    void putComMsTreinamentosForaDoArRetorna503ESessaoNaoMuda() {
        long atletaId = novoId();
        long id = criarSessao(atletaId, "2026-01-10", 10.0, 3000);
        long treinoId = novoId();
        when(treinoClient.buscarPorId(treinoId)).thenThrow(new ProcessingException("Connection refused"));

        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON)
                .body(sessaoBody(atletaId, treinoId, "2026-02-10", 5.0, 1575))
                .when().put("/sessoes/" + id)
                .then().statusCode(503);
        verify(treinoClient, times(3)).buscarPorId(treinoId);

        given().auth().oauth2(atleta(atletaId)).when().get("/sessoes/" + id)
                .then().statusCode(200)
                .body("data", equalTo("2026-01-10"))
                .body("distancia", equalTo(10.0))
                .body("tempo", equalTo(3000));
        given().auth().oauth2(atleta(atletaId)).when().get("/desempenho/atleta/" + atletaId + "/resumo")
                .then().statusCode(200)
                .body("distanciaTotal", equalTo(10.0))
                .body("treinosRealizados", equalTo(1));
    }

    @Test
    void putComTreinoInexistenteRetorna422() {
        long atletaId = novoId();
        long id = criarSessao(atletaId, "2026-01-10", 10.0, 3000);
        long treinoId = novoId();
        when(treinoClient.buscarPorId(treinoId)).thenThrow(new WebApplicationException(404));

        given().auth().oauth2(atleta(atletaId)).contentType(ContentType.JSON)
                .body(sessaoBody(atletaId, treinoId, "2026-01-10", 5.0, 1575))
                .when().put("/sessoes/" + id)
                .then().statusCode(422);
        verify(treinoClient, times(1)).buscarPorId(treinoId);
        given().auth().oauth2(atleta(atletaId)).when().get("/sessoes/" + id)
                .then().statusCode(200).body("distancia", equalTo(10.0));
    }
}
