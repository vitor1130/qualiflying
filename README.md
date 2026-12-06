# Quali Flying

**Sistema de Gestão de Corrida e Treinamento Esportivo** — Trabalho Final de Programação para Web II (IFRS, 2026).

Backend em **Java 21 + Quarkus 4** organizado em **três microsserviços independentes**, cada um com seu próprio
banco **H2 em memória**, comunicando-se via **Quarkus REST Client** com **SmallRye Fault Tolerance**, autenticação
**JWT (SmallRye JWT)** e observabilidade com **SmallRye Health** e **Micrometer/Prometheus**.

Perfis de usuário:

- **`TREINADOR`** — cadastra atletas, cria provas, planos de treinamento e prescreve treinos.
- **`ATLETA`** — consulta o próprio planejamento, registra sessões realizadas e acompanha sua evolução.

A especificação completa está em [`docs/proposta.md`](docs/proposta.md).

---

## Sumário

1. [Serviços](#serviços)
2. [Arquitetura](#arquitetura)
3. [Isolamento de dados](#isolamento-de-dados)
4. [Endpoints](#endpoints)
5. [Resiliência](#resiliência)
6. [Observabilidade](#observabilidade)
7. [Pré-requisitos](#pré-requisitos)
8. [Como executar](#como-executar)
   - [Executar com Docker Compose (opcional)](#executar-com-docker-compose-opcional)
9. [Fluxo rápido com curl](#fluxo-rápido-com-curl)
10. [Testes](#testes)
11. [Estrutura de pacotes](#estrutura-de-pacotes)
12. [Referências](#referências)

---

## Serviços

| Serviço | Porta | Banco H2 | Responsabilidade | Entidades |
|---|---|---|---|---|
| [`ms-atletas`](ms-atletas) | `8081` | `atletas_db` | Atletas, treinadores, perfis e autenticação (emissão de JWT) | `Atleta`, `Treinador` |
| [`ms-treinamentos`](ms-treinamentos) | `8082` | `treinamentos_db` | Planos de treinamento, treinos prescritos e provas | `PlanoTreinamento`, `Treino`, `Prova` |
| [`ms-desempenho`](ms-desempenho) | `8083` | `desempenho_db` | Sessões realizadas e indicadores consolidados de desempenho | `SessaoTreino`, `ResumoDesempenho` |

Nos testes (`@QuarkusTest`) as portas são `18081`, `18082` e `18083`, respectivamente.

---

## Arquitetura

```mermaid
flowchart LR
    cliente([Cliente HTTP / curl])

    subgraph atletas["ms-atletas :8081"]
        A[AuthResource / AtletaResource / TreinadorResource]
        DBA[(H2 atletas_db)]
        A --- DBA
    end

    subgraph treinamentos["ms-treinamentos :8082"]
        T[PlanoResource / TreinoResource / ProvaResource]
        GA[AtletaGateway<br/>@Timeout @Retry @Fallback]
        DBT[(H2 treinamentos_db)]
        T --- DBT
        T --> GA
    end

    subgraph desempenho["ms-desempenho :8083"]
        D[SessaoResource / DesempenhoResource]
        GT[TreinoGateway<br/>@Timeout @Retry @Fallback]
        DBD[(H2 desempenho_db)]
        D --- DBD
        D --> GT
    end

    cliente -- "POST /auth/login" --> A
    A -. "JWT RS256 (groups: ATLETA/TREINADOR)" .-> cliente
    cliente -- "Authorization: Bearer" --> T
    cliente -- "Authorization: Bearer" --> D

    GA -- "GET /atletas/{id}<br/>propagateHeaders=Authorization" --> A
    GT -- "GET /treinos/{id}<br/>propagateHeaders=Authorization" --> T
```

- O **`ms-atletas`** é o único que possui a chave **privada** RSA e **emite** os tokens (`POST /auth/login`).
  Os três serviços validam o token com a chave **pública** (`mp.jwt.verify.publickey.location=publicKey.pem`)
  e o mesmo `issuer` (`JWT_ISSUER`, padrão `https://qualiflying.ifrs.edu.br`).
- O token traz `sub` = id do usuário, `upn` = e-mail e `groups` = role (`ATLETA` ou `TREINADOR`).
- Nas chamadas entre serviços, o cabeçalho `Authorization` da requisição de entrada é **repassado** ao serviço
  chamado (`org.eclipse.microprofile.rest.client.propagateHeaders=Authorization` + `@RegisterClientHeaders`),
  de modo que as regras de acesso do serviço de destino também se aplicam.
- Dependências: `ms-desempenho → ms-treinamentos → ms-atletas`. Não há chamadas no sentido inverso.

---

## Isolamento de dados

- Cada microsserviço possui seu **próprio datasource H2 em memória** (`jdbc:h2:mem:<nome>_db`); nenhum serviço
  acessa o banco de outro.
- **Não existem relacionamentos JPA entre serviços** (`@ManyToOne`/`@OneToMany` cruzando fronteiras). Referências
  a dados de outro serviço são feitas por **IDs lógicos**:
  - `PlanoTreinamento.atletaId` e `PlanoTreinamento.treinadorId` → ids do `ms-atletas`;
  - `SessaoTreino.atletaId` → id do `ms-atletas`; `SessaoTreino.treinoId` → id do `ms-treinamentos`.
- A consistência é verificada **em tempo de escrita** via REST Client:
  - ao criar/atualizar um plano, o `ms-treinamentos` confirma que o atleta existe (`GET /atletas/{id}`);
  - ao registrar/atualizar uma sessão, o `ms-desempenho` confirma que o treino existe e pertence ao atleta
    (`GET /treinos/{id}`).
- Como os bancos são em memória, **os dados são perdidos ao reiniciar** cada serviço (schema `drop-and-create`).

---

## Endpoints

Todas as rotas usam JSON. Exceto as marcadas como públicas, exigem `Authorization: Bearer <token>`.
Erros seguem o corpo padronizado `{"status": 404, "mensagem": "...", "timestamp": "..."}`.

### ms-atletas (`:8081`)

| Método | Rota | Roles | Observações |
|---|---|---|---|
| `POST` | `/auth/login` | público | Retorna `{token, tipo, expiresIn, role, usuarioId}` |
| `POST` | `/treinadores` | público | Cadastro de treinador (bootstrap do primeiro usuário) |
| `GET` | `/treinadores/{id}` | `ATLETA`, `TREINADOR` | |
| `POST` | `/atletas` | `TREINADOR` | Cadastro de atleta |
| `GET` | `/atletas` | `TREINADOR` | Lista todos os atletas |
| `GET` | `/atletas/{id}` | `ATLETA`, `TREINADOR` | Atleta só acessa o próprio cadastro (`sub == id`) |
| `PUT` | `/atletas/{id}` | `ATLETA`, `TREINADOR` | Atleta só altera o próprio cadastro |
| `DELETE` | `/atletas/{id}` | `TREINADOR` | |

### ms-treinamentos (`:8082`)

| Método | Rota | Roles | Observações |
|---|---|---|---|
| `POST` | `/provas` | `TREINADOR` | |
| `GET` | `/provas` | `ATLETA`, `TREINADOR` | |
| `POST` | `/planos` | `TREINADOR` | `treinadorId` = `sub` do JWT; valida o atleta no `ms-atletas` |
| `GET` | `/planos/{id}` | `ATLETA`, `TREINADOR` | Atleta só vê os próprios planos |
| `GET` | `/planos/atleta/{atletaId}` | `ATLETA`, `TREINADOR` | Atleta só vê os próprios planos |
| `GET` | `/planos/prova/{provaId}` | `ATLETA`, `TREINADOR` | Atleta recebe apenas os próprios planos da prova |
| `PUT` | `/planos/{id}` | `TREINADOR` | Valida o atleta no `ms-atletas` |
| `DELETE` | `/planos/{id}` | `TREINADOR` | Remove também os treinos do plano |
| `POST` | `/treinos` | `TREINADOR` | |
| `GET` | `/treinos/{id}` | `ATLETA`, `TREINADOR` | Atleta só acessa treinos de planos próprios |
| `GET` | `/treinos/plano/{planoId}` | `ATLETA`, `TREINADOR` | Atleta só acessa treinos de planos próprios |
| `PUT` | `/treinos/{id}` | `TREINADOR` | |
| `DELETE` | `/treinos/{id}` | `TREINADOR` | |

### ms-desempenho (`:8083`)

| Método | Rota | Roles | Observações |
|---|---|---|---|
| `POST` | `/sessoes` | `ATLETA` | `atletaId` deve ser o `sub` do JWT; valida o treino no `ms-treinamentos`; `paceMedio` é calculado |
| `GET` | `/sessoes/{id}` | `ATLETA`, `TREINADOR` | Atleta só vê as próprias sessões |
| `GET` | `/sessoes/atleta/{atletaId}` | `ATLETA`, `TREINADOR` | Atleta só vê as próprias sessões |
| `PUT` | `/sessoes/{id}` | `ATLETA` | Somente o dono da sessão |
| `DELETE` | `/sessoes/{id}` | `ATLETA` | Somente o dono da sessão |
| `GET` | `/desempenho/atleta/{id}/resumo` | `ATLETA`, `TREINADOR` | Resumo `GERAL` (zerado se não houver sessões) |
| `GET` | `/desempenho/atleta/{id}/evolucao` | `ATLETA`, `TREINADOR` | Indicadores mensais (`yyyy-MM`) com variação percentual |

Valores de enum aceitos:

- `nivel` (atleta): `INICIANTE`, `INTERMEDIARIO`, `AVANCADO`
- `status` (plano): `ATIVO` (padrão), `CONCLUIDO`, `CANCELADO`
- `tipo` (treino): `RODAGEM`, `INTERVALADO`, `LONGAO`, `REGENERATIVO`, `TEMPO`, `FARTLEK`
- `status` (treino): `PLANEJADO` (padrão), `REALIZADO`, `CANCELADO`

Unidades: `distancia` em km; `duracao` do treino em minutos; `paceAlvo` em `mm:ss`; `tempo` da sessão em segundos.

---

## Resiliência

Cada integração é encapsulada em um *gateway* (`client/*Gateway.java`) anotado com **MicroProfile Fault Tolerance**.
Os valores das anotações são iguais aos padrões de `application.properties`, que podem ser sobrescritos por
variáveis de ambiente.

| Integração | Método | Timeout | Retries | Delay | Exceções que abortam (sem retry e sem fallback) | Fallback |
|---|---|---|---|---|---|---|
| `ms-treinamentos → ms-atletas` (`GET /atletas/{id}`) | `AtletaGateway.verificarAtletaExiste` | 2000 ms | 2 | 200 ms | `AtletaNaoEncontradoException` (404 remoto → **422**) | `atletasIndisponivel` → `ServicoIndisponivelException` → **503** |
| `ms-desempenho → ms-treinamentos` (`GET /treinos/{id}`) | `TreinoGateway.verificarTreinoExiste` | 2000 ms | 2 | 200 ms | `TreinoNaoEncontradoException` (404 remoto → **422**), `AcessoTreinoNegadoException` (403 remoto → **403**) | `treinamentosIndisponivel` → `ServicoIndisponivelException` → **503** |

Variáveis de ambiente para override:

| Integração | Timeout | Máx. retries | Delay entre tentativas | URL base |
|---|---|---|---|---|
| `ms-treinamentos → ms-atletas` | `ATLETAS_API_TIMEOUT_MS` | `ATLETAS_API_MAX_RETRIES` | `ATLETAS_API_RETRY_DELAY_MS` | `ATLETAS_API_URL` (padrão `http://localhost:8081`) |
| `ms-desempenho → ms-treinamentos` | `TREINAMENTOS_API_TIMEOUT_MS` | `TREINAMENTOS_API_MAX_RETRIES` | `TREINAMENTOS_API_RETRY_DELAY_MS` | `TREINAMENTOS_API_URL` (padrão `http://localhost:8082`) |

Além disso, os REST Clients têm `connect-timeout=2000` e `read-timeout=3000` (ms).

Quando o serviço remoto está fora do ar, lento, responde 5xx ou 401, o gateway tenta novamente e, esgotadas as
tentativas, o fallback registra um log `WARN` com o id consultado e a causa, e a API responde:

```http
HTTP/1.1 503 Service Unavailable
Content-Type: application/json

{"status":503,"mensagem":"Servico de atletas indisponivel; nao foi possivel validar o atleta 1","timestamp":"2026-12-06T10:15:30.123"}
```

---

## Observabilidade

Disponível nos três serviços (troque a porta por `8081`, `8082` ou `8083`):

| Endpoint | Conteúdo |
|---|---|
| `/q/health` | Agregado de liveness + readiness |
| `/q/health/live` | Liveness: `AtletasLivenessCheck` / `TreinamentosLivenessCheck` / `DesempenhoLivenessCheck` (nome = nome do serviço, dado `servico`) |
| `/q/health/ready` | Readiness: `Database connections health check` (datasource H2 do próprio serviço) |
| `/q/metrics` | Métricas no formato Prometheus (Micrometer), incluindo `http_server_requests_seconds_*` e métricas de Fault Tolerance (`ft_*`) |

```bash
curl -s http://localhost:8081/q/health
curl -s http://localhost:8082/q/health/live
curl -s http://localhost:8083/q/health/ready
curl -s http://localhost:8082/q/metrics | grep -E "^(http_server_requests|ft_)"
```

Exemplo de `/q/health/live`:

```json
{
  "status": "UP",
  "checks": [
    { "name": "ms-atletas", "status": "UP", "data": { "servico": "ms-atletas" } }
  ]
}
```

A readiness **não** depende dos outros microsserviços: a indisponibilidade de uma dependência é tratada pela
tolerância a falhas (503 na requisição), sem tirar o serviço chamador do ar.

**Logs estruturados** — formato comum aos três serviços:

```
quarkus.log.console.format=%d{yyyy-MM-dd'T'HH:mm:ss.SSSXXX} %-5p [%c{3.}] (%t) %s%e%n
```

```
2026-12-06T10:15:30.123-03:00 INFO  [br.edu.ifr.qua.ser.PlanoService] (executor-thread-1) Plano criado id=1 atletaId=1 treinadorId=1
2026-12-06T10:15:31.456-03:00 WARN  [br.edu.ifr.qua.cli.AtletaGateway] (executor-thread-2) Falha ao consultar ms-atletas para atleta 1: ...
```

Nível padrão `INFO` (global e para `br.edu.ifrs.qualiflying`); para depuração use `QUALIFLYING_LOG_LEVEL=DEBUG`.

---

## Pré-requisitos

- **JDK 21** (`java -version`).
- **Maven não é necessário**: cada módulo inclui o Maven Wrapper (`mvnw` / `mvnw.cmd`).
- `curl` (opcional, para o fluxo de exemplo) e, no Linux/macOS/Git Bash, `jq` ajuda a extrair o token.
- **Docker + Docker Compose v2** (opcional, apenas para a [execução via containers](#executar-com-docker-compose-opcional)).

---

## Como executar

Os módulos são projetos Maven independentes. Suba-os **em três terminais**, nesta ordem
(cada serviço só depende dos que já estão no ar):

**1. ms-atletas**

```bash
cd ms-atletas
./mvnw quarkus:dev          # Windows: mvnw.cmd quarkus:dev
```

**2. ms-treinamentos**

```bash
cd ms-treinamentos
./mvnw quarkus:dev          # Windows: mvnw.cmd quarkus:dev
```

**3. ms-desempenho**

```bash
cd ms-desempenho
./mvnw quarkus:dev          # Windows: mvnw.cmd quarkus:dev
```

> Em modo dev, mais de um serviço pode disputar a porta de debug `5005`. Se ocorrer conflito, use
> `-Ddebug=5006` (treinamentos) e `-Ddebug=5007` (desempenho), ou `-Ddebug=false`.

### Variáveis de ambiente

| Variável | Serviço | Padrão | Descrição |
|---|---|---|---|
| `ATLETAS_API_URL` | ms-treinamentos | `http://localhost:8081` | URL base do ms-atletas |
| `TREINAMENTOS_API_URL` | ms-desempenho | `http://localhost:8082` | URL base do ms-treinamentos |
| `JWT_ISSUER` | todos | `https://qualiflying.ifrs.edu.br` | Issuer emitido/validado nos tokens (deve ser igual nos três) |
| `ATLETAS_API_TIMEOUT_MS` / `_MAX_RETRIES` / `_RETRY_DELAY_MS` | ms-treinamentos | `2000` / `2` / `200` | Fault Tolerance |
| `TREINAMENTOS_API_TIMEOUT_MS` / `_MAX_RETRIES` / `_RETRY_DELAY_MS` | ms-desempenho | `2000` / `2` / `200` | Fault Tolerance |
| `QUALIFLYING_LOG_LEVEL` | todos | `INFO` | Nível de log dos pacotes da aplicação |

Exemplo (Linux/macOS/Git Bash):

```bash
ATLETAS_API_URL=http://localhost:8081 ./mvnw quarkus:dev
```

Exemplo (PowerShell):

```powershell
$env:TREINAMENTOS_API_URL="http://localhost:8082"; .\mvnw.cmd quarkus:dev
```

### Executar com Docker Compose (opcional)

Como alternativa aos três terminais, o [`docker-compose.yml`](docker-compose.yml) da raiz sobe os três serviços
em containers, usando o `src/main/docker/Dockerfile.jvm` de cada módulo.

**1. Empacotar os módulos** — o `Dockerfile.jvm` copia o conteúdo de `target/quarkus-app`, que precisa existir
antes do build das imagens:

```bash
(cd ms-atletas      && ./mvnw package -DskipTests)
(cd ms-treinamentos && ./mvnw package -DskipTests)
(cd ms-desempenho   && ./mvnw package -DskipTests)
```

```powershell
foreach ($m in "ms-atletas","ms-treinamentos","ms-desempenho") { Push-Location $m; .\mvnw.cmd package -DskipTests; Pop-Location }
```

**2. Construir as imagens e subir os containers** (a partir da raiz do projeto):

```bash
docker compose up --build        # em primeiro plano, com os logs dos três serviços
docker compose up --build -d     # ou em segundo plano
docker compose logs -f           # acompanhar os logs
docker compose down              # parar e remover os containers
```

As portas publicadas são as mesmas da execução local (`8081`, `8082` e `8083`), então o
[fluxo rápido com curl](#fluxo-rápido-com-curl) funciona sem alterações. Dentro da rede do Docker, os REST Clients
usam os **nomes dos serviços** em vez de `localhost`:

| Serviço | Variável | Valor no compose |
|---|---|---|
| `ms-treinamentos` | `ATLETAS_API_URL` | `http://ms-atletas:8081` |
| `ms-desempenho` | `TREINAMENTOS_API_URL` | `http://ms-treinamentos:8082` |

Cada container também recebe `QUARKUS_HTTP_PORT` com a sua porta (o `EXPOSE 8080` do `Dockerfile.jvm` gerado pelo
Quarkus é apenas informativo). `JWT_ISSUER` e `QUALIFLYING_LOG_LEVEL` são repassados aos três containers e podem ser definidos no shell ou num
arquivo `.env` na raiz (ex.: `QUALIFLYING_LOG_LEVEL=DEBUG docker compose up`).

> Após alterar o código, rode novamente o `package` do módulo antes de `docker compose up --build`.
> Para observar a resiliência, use `docker compose stop ms-treinamentos` e repita o passo 9 do fluxo com curl
> (`docker compose start ms-treinamentos` para voltar).

---

## Fluxo rápido com curl

Não há usuários pré-cadastrados (os bancos começam vazios). O fluxo abaixo cria um treinador (rota pública),
um atleta, uma prova, um plano, um treino e registra uma sessão. Os ids assumem bancos recém-criados (todos `1`).

```bash
# 1. Cadastrar treinador (público)
curl -s -X POST http://localhost:8081/treinadores -H "Content-Type: application/json" \
  -d '{"nome":"Carla Treinadora","email":"carla@qualiflying.com","senha":"senha123","especialidade":"Maratona"}'

# 2. Login do treinador
TOKEN_TREINADOR=$(curl -s -X POST http://localhost:8081/auth/login -H "Content-Type: application/json" \
  -d '{"email":"carla@qualiflying.com","senha":"senha123"}' | jq -r .token)

# 3. Treinador cadastra um atleta
curl -s -X POST http://localhost:8081/atletas -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN_TREINADOR" \
  -d '{"nome":"Joao Corredor","email":"joao@qualiflying.com","senha":"senha123","dataNascimento":"1995-04-10","peso":70.5,"altura":1.78,"nivel":"INTERMEDIARIO","objetivo":"Correr 21 km"}'

# 4. Treinador cria uma prova (ms-treinamentos)
curl -s -X POST http://localhost:8082/provas -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN_TREINADOR" \
  -d '{"nome":"Meia Maratona de Porto Alegre","data":"2027-06-13","distancia":21.1,"local":"Porto Alegre","objetivo":"Sub 1h45"}'

# 5. Treinador cria um plano para o atleta 1 (valida o atleta no ms-atletas via REST Client)
curl -s -X POST http://localhost:8082/planos -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN_TREINADOR" \
  -d '{"atletaId":1,"provaId":1,"nome":"Ciclo Meia 2027","objetivo":"Base aerobica","dataInicio":"2027-01-04","dataFim":"2027-06-13"}'

# 6. Treinador prescreve um treino no plano 1
curl -s -X POST http://localhost:8082/treinos -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN_TREINADOR" \
  -d '{"planoId":1,"data":"2027-01-05","tipo":"RODAGEM","distancia":8.0,"duracao":48,"paceAlvo":"06:00","descricao":"Rodagem leve"}'

# 7. Login do atleta
TOKEN_ATLETA=$(curl -s -X POST http://localhost:8081/auth/login -H "Content-Type: application/json" \
  -d '{"email":"joao@qualiflying.com","senha":"senha123"}' | jq -r .token)

# 8. Atleta consulta o próprio plano e treinos
curl -s http://localhost:8082/planos/atleta/1 -H "Authorization: Bearer $TOKEN_ATLETA"
curl -s http://localhost:8082/treinos/plano/1 -H "Authorization: Bearer $TOKEN_ATLETA"

# 9. Atleta registra a sessão realizada (valida o treino no ms-treinamentos via REST Client)
#    tempo em segundos (2880 s = 48 min) -> paceMedio calculado = 6.0 min/km
curl -s -X POST http://localhost:8083/sessoes -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN_ATLETA" \
  -d '{"atletaId":1,"treinoId":1,"data":"2027-01-05","distancia":8.0,"tempo":2880,"frequenciaCardiaca":148,"calorias":560,"percepcaoEsforco":5,"observacoes":"Tranquilo"}'

# 10. Resumo e evolução do atleta
curl -s http://localhost:8083/desempenho/atleta/1/resumo   -H "Authorization: Bearer $TOKEN_ATLETA"
curl -s http://localhost:8083/desempenho/atleta/1/evolucao -H "Authorization: Bearer $TOKEN_TREINADOR"
```

> Sem `jq`, copie manualmente o campo `token` da resposta do login.

Para observar a resiliência, pare o `ms-treinamentos` e repita o passo 9: após as novas tentativas, a resposta
será `503` com o corpo de erro padronizado.

---

## Testes

Cada módulo tem testes `@QuarkusTest` (REST Assured) e testes de unidade. Execute em cada pasta:

```bash
cd ms-atletas      && ./mvnw test      # Windows: mvnw.cmd test
cd ms-treinamentos && ./mvnw test
cd ms-desempenho   && ./mvnw test
```

Os testes não exigem os outros serviços no ar: as integrações via REST Client são simuladas
(`@InjectMock`/Mockito) e os tokens JWT de teste são assinados com a chave privada disponível apenas em
`src/test/resources` (`%test.smallrye.jwt.sign.key.location`).

---

## Estrutura de pacotes

Todos os módulos seguem o mesmo layout sob `br.edu.ifrs.qualiflying`:

```
<modulo>/
├── mvnw, mvnw.cmd, pom.xml
└── src/
    ├── main/
    │   ├── java/br/edu/ifrs/qualiflying/
    │   │   ├── entity/       # Entidades JPA (Panache) e enums
    │   │   ├── repository/   # PanacheRepository por entidade
    │   │   ├── dto/          # Records de entrada/saída (nunca expõem entidades)
    │   │   ├── service/      # Regras de negócio e controle de acesso
    │   │   ├── resource/     # Endpoints JAX-RS protegidos com @RolesAllowed
    │   │   ├── client/       # REST Clients + gateways com Fault Tolerance
    │   │   ├── exception/    # Exceções de domínio e mapeamento para HTTP (ErroResponse)
    │   │   └── health/       # Liveness check do serviço
    │   └── resources/
    │       ├── application.properties
    │       └── publicKey.pem (+ privateKey.pem somente no ms-atletas)
    └── test/
```

O `ms-atletas` não consome outros serviços, portanto seu pacote `client` não possui implementações.

---

## Referências

**Guias Quarkus**

- REST (Quarkus REST / Jakarta REST): <https://quarkus.io/guides/rest>
- Hibernate ORM with Panache: <https://quarkus.io/guides/hibernate-orm-panache>
- REST Client: <https://quarkus.io/guides/rest-client>
- SmallRye Fault Tolerance: <https://quarkus.io/guides/smallrye-fault-tolerance>
- SmallRye Health: <https://quarkus.io/guides/smallrye-health>
- Micrometer Metrics: <https://quarkus.io/guides/telemetry-micrometer>
- SmallRye JWT (RBAC): <https://quarkus.io/guides/security-jwt>
- Build, sign and encrypt JWT: <https://quarkus.io/guides/security-jwt-build>
- Logging: <https://quarkus.io/guides/logging>

**Especificações MicroProfile**

- MicroProfile Fault Tolerance: <https://microprofile.io/specifications/fault-tolerance/>
- MicroProfile Health: <https://microprofile.io/specifications/health/>
- MicroProfile Rest Client: <https://microprofile.io/specifications/rest-client/>
- MicroProfile JWT Authentication: <https://microprofile.io/specifications/jwt-auth/>

**Outros**

- H2 Database Engine: <https://www.h2database.com/html/main.html>
- Mermaid (diagramas): <https://mermaid.js.org/>
