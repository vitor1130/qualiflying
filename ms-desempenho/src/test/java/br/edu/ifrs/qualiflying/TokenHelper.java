package br.edu.ifrs.qualiflying;

import br.edu.ifrs.qualiflying.dto.TreinoDTO;
import io.restassured.RestAssured;
import io.restassured.config.JsonConfig;
import io.restassured.http.ContentType;
import io.restassured.path.json.config.JsonPathConfig;
import io.smallrye.jwt.build.Jwt;
import org.eclipse.microprofile.config.ConfigProvider;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

import static io.restassured.RestAssured.given;

/**
 * Utilitarios de teste do ms-desempenho: JWT assinados com a chave privada de teste
 * (par da publicKey.pem) e criacao de sessoes via API.
 */
public final class TokenHelper {

    /** Ids unicos entre classes de teste (o banco H2 e compartilhado). */
    private static final AtomicLong SEQ = new AtomicLong(ThreadLocalRandom.current().nextLong(100_000, 900_000));

    private TokenHelper() {
    }

    /** Numeros decimais do JSON lidos como Double (o padrao do REST Assured e Float). */
    public static void configurarRestAssured() {
        RestAssured.config = RestAssured.config()
                .jsonConfig(JsonConfig.jsonConfig().numberReturnType(JsonPathConfig.NumberReturnType.DOUBLE));
    }

    public static long novoId() {
        return SEQ.incrementAndGet();
    }

    public static String token(String subject, String... roles) {
        String issuer = ConfigProvider.getConfig().getValue("mp.jwt.verify.issuer", String.class);
        return Jwt.issuer(issuer)
                .subject(subject)
                .upn(subject + "@teste.com")
                .groups(Set.of(roles))
                .expiresIn(3600)
                .sign();
    }

    public static String treinador(long id) {
        return token(String.valueOf(id), "TREINADOR");
    }

    public static String atleta(long id) {
        return token(String.valueOf(id), "ATLETA");
    }

    public static TreinoDTO treinoDTO(long id) {
        return new TreinoDTO(id, 1L, LocalDate.of(2026, 1, 1), "LONGO", 10.0, 60, "05:00", "PLANEJADO");
    }

    public static Map<String, Object> sessaoBody(long atletaId, long treinoId, String data, double distancia, int tempo) {
        Map<String, Object> body = new HashMap<>();
        body.put("atletaId", atletaId);
        body.put("treinoId", treinoId);
        body.put("data", data);
        body.put("distancia", distancia);
        body.put("tempo", tempo);
        body.put("frequenciaCardiaca", 150);
        body.put("calorias", 600);
        body.put("percepcaoEsforco", 7);
        body.put("observacoes", "Sessao de teste");
        return body;
    }

    public static Map<String, Object> sessaoBody(long atletaId) {
        return sessaoBody(atletaId, novoId(), "2026-01-10", 10.0, 3000);
    }

    /** Cria uma sessao via API como o proprio ATLETA (o mock do TreinoClient deve responder com sucesso). */
    public static long criarSessao(long atletaId, String data, double distancia, int tempo) {
        return given().auth().oauth2(atleta(atletaId))
                .contentType(ContentType.JSON).body(sessaoBody(atletaId, novoId(), data, distancia, tempo))
                .when().post("/sessoes")
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");
    }
}
