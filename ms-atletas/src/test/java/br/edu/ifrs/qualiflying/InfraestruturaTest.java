package br.edu.ifrs.qualiflying;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;
import io.smallrye.jwt.build.Jwt;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.containsString;

/**
 * Valida a infraestrutura da Fase 1: health checks, datasource H2 e métricas.
 */
@QuarkusTest
class InfraestruturaTest {

    private static final String ENDPOINT_APLICACAO = "/atletas/1";

    @Test
    void healthDeveRetornarUp() {
        given()
            .when().get("/q/health")
            .then()
            .statusCode(200)
            .body("status", equalTo("UP"));
    }

    @Test
    void readinessDeveRetornarUpComDatasourceAtivo() {
        given()
            .when().get("/q/health/ready")
            .then()
            .statusCode(200)
            .body("status", equalTo("UP"))
            .body("checks.name", hasItem("Database connections health check"));
    }

    @Test
    void metricsDeveEstarDisponivel() {
        given()
            .when().get("/q/metrics")
            .then()
            .statusCode(200)
            .body(not(emptyString()));
    }

    @Test
    void deveGerarTokenJwtComChavePrivada() {
        String token = assertDoesNotThrow(() -> Jwt.issuer("https://qualiflying.ifrs.edu.br")
                .upn("atleta@qualiflying.ifrs.edu.br")
                .groups(Set.of("ATLETA"))
                .sign());
        assertFalse(token.isBlank());
        assertEquals(3, token.split("\\.").length, "Token JWS deve ter 3 partes");
    }

    @Test
    void livenessContemCheckDoServicoUpComDataServico() {
        given()
            .when().get("/q/health/live")
            .then()
            .statusCode(200)
            .body("status", equalTo("UP"))
            .body("checks.find { it.name == 'ms-atletas' }.status", equalTo("UP"))
            .body("checks.find { it.name == 'ms-atletas' }.data.servico", equalTo("ms-atletas"));
    }

    @Test
    void readinessRetornaUpSemChecksDown() {
        given()
            .when().get("/q/health/ready")
            .then()
            .statusCode(200)
            .body("status", equalTo("UP"))
            .body("checks.findAll { it.status != 'UP' }", org.hamcrest.Matchers.empty());
    }

    @Test
    void metricsExpoeHttpServerRequests() {
        // /q/* e suprimido pelo binder http-server; usa endpoint de negocio (401 sem token)
        given().when().get(ENDPOINT_APLICACAO).then().statusCode(401);

        given()
            .when().get("/q/metrics")
            .then()
            .statusCode(200)
            .body(containsString("http_server_requests"));
    }
}
