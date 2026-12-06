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

import static br.edu.ifrs.qualiflying.TokenHelper.atletaDTO;
import static br.edu.ifrs.qualiflying.TokenHelper.criarPlano;
import static br.edu.ifrs.qualiflying.TokenHelper.novoId;
import static br.edu.ifrs.qualiflying.TokenHelper.planoBody;
import static br.edu.ifrs.qualiflying.TokenHelper.treinador;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Integracao ms-treinamentos -> ms-atletas com o AtletaClient mockado, cobrindo os cenarios de
 * resiliencia (@Timeout/@Retry/@Fallback de AtletaGateway.verificarAtletaExiste) que nao estao em
 * {@link PlanoResourceTest}: timeout, 401/403 do downstream, recuperacao apos duas falhas,
 * PUT trocando atleta com ms-atletas indisponivel e ausencia de persistencia quando a criacao falha.
 */
@QuarkusTest
class IntegracaoAtletasTest {

    @InjectMock
    @RestClient
    AtletaClient atletaClient;

    @BeforeEach
    void setUp() {
        Mockito.reset(atletaClient);
        when(atletaClient.buscarPorId(anyLong())).thenAnswer(inv -> atletaDTO(inv.getArgument(0)));
    }

    private static void postEsperando503(long atletaId) {
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(planoBody(atletaId, null))
                .when().post("/planos")
                .then().statusCode(503)
                .body("status", equalTo(503))
                .body("mensagem", notNullValue());
    }

    private static void nenhumPlanoPersistido(long atletaId) {
        given().auth().oauth2(treinador(novoId())).when().get("/planos/atleta/" + atletaId)
                .then().statusCode(200).body("$", hasSize(0));
    }

    @Test
    void msAtletasLentoEstouraTimeoutERetorna503() {
        long atletaId = novoId();
        when(atletaClient.buscarPorId(atletaId)).thenAnswer(inv -> {
            Thread.sleep(2600);
            return atletaDTO(atletaId);
        });

        postEsperando503(atletaId);
        verify(atletaClient, times(3)).buscarPorId(atletaId);
        nenhumPlanoPersistido(atletaId);
    }

    @Test
    void msAtletasRespondendo401Retorna503ComRetry() {
        long atletaId = novoId();
        when(atletaClient.buscarPorId(atletaId)).thenThrow(new WebApplicationException(401));

        postEsperando503(atletaId);
        verify(atletaClient, times(3)).buscarPorId(atletaId);
        nenhumPlanoPersistido(atletaId);
    }

    @Test
    void msAtletasRespondendo403Retorna503ComRetry() {
        long atletaId = novoId();
        when(atletaClient.buscarPorId(atletaId)).thenThrow(new WebApplicationException(403));

        postEsperando503(atletaId);
        verify(atletaClient, times(3)).buscarPorId(atletaId);
        nenhumPlanoPersistido(atletaId);
    }

    @Test
    void duasFalhasSeguidasDeSucessoRetorna201EPersiste() {
        long atletaId = novoId();
        when(atletaClient.buscarPorId(atletaId))
                .thenThrow(new WebApplicationException(502))
                .thenThrow(new ProcessingException("Connection reset"))
                .thenReturn(atletaDTO(atletaId));

        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(planoBody(atletaId, null))
                .when().post("/planos")
                .then().statusCode(201)
                .body("atletaId", equalTo((int) atletaId));
        verify(atletaClient, times(3)).buscarPorId(atletaId);

        given().auth().oauth2(treinador(novoId())).when().get("/planos/atleta/" + atletaId)
                .then().statusCode(200).body("$", hasSize(1));
    }

    @Test
    void tresFalhasNaoPersistemPlanoMesmoComProvaValida() {
        long atletaId = novoId();
        long provaId = TokenHelper.criarProva("Meia POA");
        when(atletaClient.buscarPorId(atletaId)).thenThrow(new ProcessingException("Connection refused"));

        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON)
                .body(planoBody(atletaId, provaId))
                .when().post("/planos")
                .then().statusCode(503);
        verify(atletaClient, times(3)).buscarPorId(atletaId);

        nenhumPlanoPersistido(atletaId);
        given().auth().oauth2(treinador(novoId())).when().get("/planos/prova/" + provaId)
                .then().statusCode(200).body("$", hasSize(0));
    }

    @Test
    void putTrocandoAtletaComMsAtletasIndisponivelRetorna503EPlanoNaoMuda() {
        long atletaId = novoId();
        long novoAtleta = novoId();
        long id = criarPlano(atletaId, null);
        when(atletaClient.buscarPorId(novoAtleta)).thenThrow(new ProcessingException("Connection refused"));

        Map<String, Object> upd = planoBody(novoAtleta, null);
        upd.put("nome", "Nome Alterado");
        upd.put("status", "CONCLUIDO");
        given().auth().oauth2(treinador(novoId())).contentType(ContentType.JSON).body(upd)
                .when().put("/planos/" + id)
                .then().statusCode(503)
                .body("status", equalTo(503));
        verify(atletaClient, times(3)).buscarPorId(novoAtleta);

        given().auth().oauth2(treinador(novoId())).when().get("/planos/" + id)
                .then().statusCode(200)
                .body("atletaId", equalTo((int) atletaId))
                .body("nome", equalTo("Plano Maratona"))
                .body("status", equalTo("ATIVO"));
        nenhumPlanoPersistido(novoAtleta);
    }
}
