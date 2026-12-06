package br.edu.ifrs.qualiflying;

import static io.restassured.RestAssured.given;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;

/** Utilitario de testes: cria usuarios via API e obtem tokens pelo /auth/login real. */
public final class TestHelper {

    public static final String SENHA_PADRAO = "senha123";

    private TestHelper() {
    }

    public static String emailUnico(String prefixo) {
        return prefixo + "-" + UUID.randomUUID() + "@teste.com";
    }

    public static Map<String, Object> treinadorPayload(String email) {
        Map<String, Object> m = new HashMap<>();
        m.put("nome", "Treinador Teste");
        m.put("email", email);
        m.put("senha", SENHA_PADRAO);
        m.put("especialidade", "Corrida");
        return m;
    }

    public static Map<String, Object> atletaPayload(String email) {
        Map<String, Object> m = new HashMap<>();
        m.put("nome", "Atleta Teste");
        m.put("email", email);
        m.put("senha", SENHA_PADRAO);
        m.put("dataNascimento", "1995-05-20");
        m.put("peso", 70.5);
        m.put("altura", 1.75);
        m.put("nivel", "INTERMEDIARIO");
        m.put("objetivo", "Maratona");
        return m;
    }

    /** Cria um treinador pelo endpoint publico e retorna o id. */
    public static long criarTreinador(String email) {
        return given().contentType(ContentType.JSON).body(treinadorPayload(email))
                .when().post("/treinadores")
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");
    }

    /** Cria um atleta usando um token de treinador e retorna o id. */
    public static long criarAtleta(String tokenTreinador, String email) {
        return given().auth().oauth2(tokenTreinador).contentType(ContentType.JSON).body(atletaPayload(email))
                .when().post("/atletas")
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");
    }

    public static JsonPath login(String email, String senha) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("email", email, "senha", senha))
                .when().post("/auth/login")
                .then().statusCode(200)
                .extract().jsonPath();
    }

    public static String token(String email) {
        return login(email, SENHA_PADRAO).getString("token");
    }

    /** Cria um novo treinador e devolve seu token. */
    public static String novoTokenTreinador() {
        String email = emailUnico("treinador");
        criarTreinador(email);
        return token(email);
    }

    /** Decodifica o payload (segunda parte) de um JWT. */
    public static JsonPath payloadJwt(String token) {
        String[] partes = token.split("\\.");
        String json = new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8);
        return JsonPath.from(json);
    }
}
