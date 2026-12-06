# ms-treinamentos

Microsserviço do **Quali Flying** — Planos de treinamento, treinos prescritos e provas. Consome o ms-atletas via REST Client.

- Porta HTTP: `8082` (testes: `18082`)
- Banco: H2 em memória `treinamentos_db`
- Health: <http://localhost:8082/q/health> · Métricas: <http://localhost:8082/q/metrics>

## Como rodar

Requer JDK 21 (o Maven Wrapper está incluído).

```bash
./mvnw quarkus:dev     # Windows: mvnw.cmd quarkus:dev
./mvnw test            # Windows: mvnw.cmd test
```

Arquitetura, endpoints, ordem de inicialização, variáveis de ambiente e exemplos com curl:
veja o [README principal](../README.md).
