package br.edu.ifrs.qualiflying;

import br.edu.ifrs.qualiflying.dto.AtletaDTO;
import io.restassured.http.ContentType;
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
 * Utilitarios de teste: geracao de JWT assinados com a chave privada de teste
 * (par da publicKey.pem usada pelo ms-treinamentos) e criacao de dados auxiliares.
 */
public final class TokenHelper {

    /** Ids unicos entre classes de teste (o banco H2 e compartilhado). */
    private static final AtomicLong SEQ = new AtomicLong(ThreadLocalRandom.current().nextLong(100_000, 900_000));

    private TokenHelper() {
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

    public static AtletaDTO atletaDTO(long id) {
        return new AtletaDTO(id, "Atleta " + id, "atleta" + id + "@teste.com");
    }

    public static Map<String, Object> planoBody(Long atletaId, Long provaId) {
        Map<String, Object> body = new HashMap<>();
        body.put("atletaId", atletaId);
        if (provaId != null) {
            body.put("provaId", provaId);
        }
        body.put("nome", "Plano Maratona");
        body.put("objetivo", "Sub 3h30");
        body.put("dataInicio", "2027-01-01");
        body.put("dataFim", "2027-04-30");
        return body;
    }

    public static Map<String, Object> treinoBody(Long planoId) {
        Map<String, Object> body = new HashMap<>();
        body.put("planoId", planoId);
        body.put("data", "2027-01-05");
        body.put("tipo", "INTERVALADO");
        body.put("distancia", 10.5);
        body.put("duracao", 55);
        body.put("paceAlvo", "05:15");
        body.put("descricao", "8x400m");
        return body;
    }

    /** Cria uma prova via API (como TREINADOR) e devolve o id. */
    public static long criarProva(String nome) {
        Map<String, Object> body = new HashMap<>();
        body.put("nome", nome);
        body.put("data", LocalDate.of(2027, 5, 1).toString());
        body.put("distancia", 42.195);
        body.put("local", "Porto Alegre");
        body.put("objetivo", "Completar");
        return given().auth().oauth2(treinador(novoId()))
                .contentType(ContentType.JSON).body(body)
                .when().post("/provas")
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");
    }

    /**
     * Cria um plano via API como TREINADOR. O mock do AtletaClient deve estar configurado
     * para devolver o atleta antes desta chamada.
     */
    public static long criarPlano(long atletaId, Long provaId) {
        return given().auth().oauth2(treinador(novoId()))
                .contentType(ContentType.JSON).body(planoBody(atletaId, provaId))
                .when().post("/planos")
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");
    }

    public static long criarTreino(long planoId) {
        return given().auth().oauth2(treinador(novoId()))
                .contentType(ContentType.JSON).body(treinoBody(planoId))
                .when().post("/treinos")
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");
    }
}
