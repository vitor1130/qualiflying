# ms-desempenho

Microsserviço do **Quali Flying** — Sessões realizadas e indicadores de desempenho (resumo e evolução). Consome o ms-treinamentos via REST Client.

- Porta HTTP: `8083` (testes: `18083`)
- Banco: H2 em memória `desempenho_db`
- Health: <http://localhost:8083/q/health> · Métricas: <http://localhost:8083/q/metrics>

## Como rodar

Requer JDK 21 (o Maven Wrapper está incluído).

```bash
./mvnw quarkus:dev     # Windows: mvnw.cmd quarkus:dev
./mvnw test            # Windows: mvnw.cmd test
```

Arquitetura, endpoints, ordem de inicialização, variáveis de ambiente e exemplos com curl:
veja o [README principal](../README.md).
