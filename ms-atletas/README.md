# ms-atletas

Microsserviço do **Quali Flying** — Atletas, treinadores e autenticação JWT (emissão de tokens).

- Porta HTTP: `8081` (testes: `18081`)
- Banco: H2 em memória `atletas_db`
- Health: <http://localhost:8081/q/health> · Métricas: <http://localhost:8081/q/metrics>

## Como rodar

Requer JDK 21 (o Maven Wrapper está incluído).

```bash
./mvnw quarkus:dev     # Windows: mvnw.cmd quarkus:dev
./mvnw test            # Windows: mvnw.cmd test
```

Arquitetura, endpoints, ordem de inicialização, variáveis de ambiente e exemplos com curl:
veja o [README principal](../README.md).
