package br.edu.ifrs.qualiflying.health;

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.Liveness;

/**
 * Liveness do ms-desempenho (exposto em {@code /q/health/live}).
 * <p>
 * Indica apenas que o processo esta ativo e respondendo; nao consulta outros microsservicos
 * para evitar reinicios em cascata. A prontidao ({@code /q/health/ready}) continua sendo
 * avaliada pelo health check do datasource H2 embutido ({@code desempenho_db}).
 */
@Liveness
@ApplicationScoped
public class DesempenhoLivenessCheck implements HealthCheck {

    static final String NOME = "ms-desempenho";

    @ConfigProperty(name = "quarkus.application.name", defaultValue = NOME)
    String servico;

    @Override
    public HealthCheckResponse call() {
        return HealthCheckResponse.named(NOME)
                .up()
                .withData("servico", servico)
                .build();
    }
}
