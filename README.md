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
9. [Execução via Docker Compose](#execução-via-docker-compose)
10. [Como testar a aplicação](#como-testar-a-aplicação)
    - [Testes automatizados](#testes-automatizados)
    - [Roteiro de teste ponta a ponta (API REST via `curl`)](#roteiro-de-teste-ponta-a-ponta-api-rest-via-curl)
11. [Teste de tolerância a falhas](#teste-de-tolerância-a-falhas)
12. [Estrutura de pacotes](#estrutura-de-pacotes)
13. [Referências](#referências)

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

O passo a passo para reproduzir esse comportamento está em [Teste de tolerância a falhas](#teste-de-tolerância-a-falhas).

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
- `curl` (para o roteiro de teste) e, no Linux/macOS/Git Bash, `jq` ajuda a extrair o token.
- **Docker + Docker Compose v2** (opcional, apenas para a [execução via containers](#execução-via-docker-compose)).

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

---

## Execução via Docker Compose

O [`docker-compose.yml`](docker-compose.yml) da raiz sobe os três microsserviços em containers (modo JVM), usando
o `src/main/docker/Dockerfile.jvm` de cada módulo. As portas publicadas são as mesmas da execução local:
`ms-atletas` → `8081`, `ms-treinamentos` → `8082` e `ms-desempenho` → `8083`.

### 1. Compilar os três módulos

O `Dockerfile.jvm` copia o conteúdo de `target/quarkus-app`, que precisa existir **antes** do build das imagens.
Caso os módulos ainda não tenham sido empacotados (ou o código tenha sido alterado), execute a partir da raiz:

```bash
(cd ms-atletas      && ./mvnw package -DskipTests)
(cd ms-treinamentos && ./mvnw package -DskipTests)
(cd ms-desempenho   && ./mvnw package -DskipTests)
```

```powershell
# Windows (PowerShell)
foreach ($m in "ms-atletas","ms-treinamentos","ms-desempenho") { Push-Location $m; .\mvnw.cmd package -DskipTests; Pop-Location }
```

### 2. Subir o ambiente completo

```bash
docker compose up -d --build
```

O `--build` reconstrói as imagens a partir dos artefatos gerados no passo anterior; o `-d` executa os containers
em segundo plano. Os serviços sobem na ordem `ms-atletas → ms-treinamentos → ms-desempenho` (`depends_on`).

### 3. Verificar o status e acompanhar os logs

```bash
docker compose ps                       # os três containers devem aparecer com STATUS "Up"
docker compose logs -f                  # logs dos três serviços (Ctrl+C para sair)
docker compose logs -f ms-desempenho    # logs de um serviço específico
curl -s http://localhost:8081/q/health  # health check (repita com 8082 e 8083)
```

### 4. Encerrar o ambiente

```bash
docker compose down
```

O comando para e remove os containers e a rede criada pelo Compose. Como os bancos H2 são **em memória**, todos os
dados cadastrados são descartados.

### Configuração da rede

Dentro da rede do Docker, os REST Clients usam os **nomes dos serviços** em vez de `localhost`:

| Serviço | Variável | Valor no compose |
|---|---|---|
| `ms-treinamentos` | `ATLETAS_API_URL` | `http://ms-atletas:8081` |
| `ms-desempenho` | `TREINAMENTOS_API_URL` | `http://ms-treinamentos:8082` |

Cada container também recebe `QUARKUS_HTTP_PORT` com a sua porta (o `EXPOSE 8080` do `Dockerfile.jvm` gerado pelo
Quarkus é apenas informativo). `JWT_ISSUER` e `QUALIFLYING_LOG_LEVEL` são repassados aos três containers e podem ser
definidos no shell ou num arquivo `.env` na raiz (ex.: `QUALIFLYING_LOG_LEVEL=DEBUG docker compose up -d --build`).

---

## Como testar a aplicação

### Testes automatizados

Cada módulo tem testes `@QuarkusTest` (JUnit 5 + REST Assured) e testes de unidade. Execute em cada serviço:

```bash
(cd ms-atletas      && ./mvnw test)
(cd ms-treinamentos && ./mvnw test)
(cd ms-desempenho   && ./mvnw test)
```

```powershell
# Windows (PowerShell)
foreach ($m in "ms-atletas","ms-treinamentos","ms-desempenho") { Push-Location $m; .\mvnw.cmd test; Pop-Location }
```

Os testes **não** exigem os outros serviços nem o Docker no ar: sobem em portas próprias (`18081`, `18082`,
`18083`), as integrações via REST Client são simuladas (`@InjectMock`/Mockito) e os tokens JWT de teste são
assinados com a chave privada disponível apenas em `src/test/resources` (`%test.smallrye.jwt.sign.key.location`).

### Roteiro de teste ponta a ponta (API REST via `curl`)

Pré-condição: ambiente no ar ([Docker Compose](#execução-via-docker-compose) ou [execução local](#como-executar)),
com bancos recém-criados — por isso todos os ids gerados são `1`.

O roteiro evidencia a **separação de perfis JWT**:

| Token | Obtido no passo | Perfil (`groups`) | Usado para |
|---|---|---|---|
| `<TOKEN_TREINADOR>` | 2 | `TREINADOR` | cadastrar atleta, prova, plano e treino (passos 3–4) |
| `<TOKEN_ATLETA>` | 5 | `ATLETA` | registrar sessão e consultar o resumo (passo 6) |

Substitua `<TOKEN_TREINADOR>` e `<TOKEN_ATLETA>` pelo valor do campo `token` retornado pelo respectivo login.

> **Windows:** execute os comandos no **Git Bash** (ou WSL). No PowerShell, `curl` é um alias de
> `Invoke-WebRequest` e as aspas simples do JSON não são tratadas da mesma forma; use `curl.exe` com o JSON
> escapado, se necessário.

**1. Cadastro de treinador** — rota pública (bootstrap do primeiro usuário):

```bash
curl -i -X POST http://localhost:8081/treinadores \
  -H "Content-Type: application/json" \
  -d '{"nome":"Carla Treinadora","email":"carla@qualiflying.com","senha":"senha123","especialidade":"Corrida de Rua"}'
```

Esperado: `201 Created`.

**2. Login do treinador** → `<TOKEN_TREINADOR>`:

```bash
curl -s -X POST http://localhost:8081/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"carla@qualiflying.com","senha":"senha123"}'
```

Esperado: `200 OK` com `{"token":"eyJ...","tipo":"Bearer","expiresIn":...,"role":"TREINADOR","usuarioId":1}`.

**3. Cadastro de atleta** — exige `<TOKEN_TREINADOR>`:

```bash
curl -i -X POST http://localhost:8081/atletas \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <TOKEN_TREINADOR>" \
  -d '{"nome":"Joao Corredor","email":"joao@qualiflying.com","senha":"senha123","peso":70.5,"altura":1.78,"objetivo":"Correr 21 km","nivel":"INTERMEDIARIO"}'
```

Esperado: `201 Created` (atleta `id = 1`). Sem token: `401`; com token de `ATLETA`: `403`.

**4. Criação de prova, plano e treino** (`ms-treinamentos`) — todos com `<TOKEN_TREINADOR>`:

```bash
# 4.1 Prova
curl -i -X POST http://localhost:8082/provas \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <TOKEN_TREINADOR>" \
  -d '{"nome":"Meia Maratona de Porto Alegre","data":"2027-06-13","distancia":21.1,"local":"Porto Alegre"}'

# 4.2 Plano de treinamento (o ms-treinamentos valida o atleta 1 no ms-atletas via REST Client;
#     o treinadorId não vai no corpo: é obtido do claim "sub" do JWT do treinador)
curl -i -X POST http://localhost:8082/planos \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <TOKEN_TREINADOR>" \
  -d '{"nome":"Ciclo Meia 2027","objetivo":"Preparacao inicial","dataInicio":"2027-01-04","dataFim":"2027-06-13","atletaId":1,"provaId":1}'

# 4.3 Treino prescrito no plano 1
curl -i -X POST http://localhost:8082/treinos \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <TOKEN_TREINADOR>" \
  -d '{"planoId":1,"data":"2027-01-05","tipo":"RODAGEM","distancia":8.0,"duracao":48,"paceAlvo":"06:00","descricao":"Rodagem leve"}'
```

Esperado: `201 Created` em cada requisição (prova, plano e treino com `id = 1`).

**5. Login do atleta** → `<TOKEN_ATLETA>`:

```bash
curl -s -X POST http://localhost:8081/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"joao@qualiflying.com","senha":"senha123"}'
```

Esperado: `200 OK` com `"role":"ATLETA"` e `"usuarioId":1`.

**6. Registro de sessão realizada e resumo consolidado** (`ms-desempenho`) — com `<TOKEN_ATLETA>`:

```bash
# 6.1 Sessão realizada (o ms-desempenho valida o treino 1 no ms-treinamentos via REST Client)
#     tempo em segundos: 2880 s = 48 min  ->  paceMedio calculado = 6.0 min/km
curl -i -X POST http://localhost:8083/sessoes \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <TOKEN_ATLETA>" \
  -d '{"atletaId":1,"treinoId":1,"data":"2027-01-05","distancia":8.0,"tempo":2880,"frequenciaCardiaca":148,"calorias":560,"percepcaoEsforco":5,"observacoes":"Tranquilo"}'

# 6.2 Resumo consolidado de desempenho do atleta 1
curl -s http://localhost:8083/desempenho/atleta/1/resumo \
  -H "Authorization: Bearer <TOKEN_ATLETA>"
```

Esperado: `201 Created` na sessão (com `paceMedio` calculado) e `200 OK` no resumo, consolidando a sessão
registrada. O registro de sessão é exclusivo do perfil `ATLETA` (com `<TOKEN_TREINADOR>`: `403`) e o `atletaId`
deve ser o próprio usuário do token.

Consultas adicionais úteis:

```bash
curl -s http://localhost:8082/planos/atleta/1               -H "Authorization: Bearer <TOKEN_ATLETA>"
curl -s http://localhost:8082/treinos/plano/1               -H "Authorization: Bearer <TOKEN_ATLETA>"
curl -s http://localhost:8083/desempenho/atleta/1/evolucao  -H "Authorization: Bearer <TOKEN_TREINADOR>"
```

> **Opcional (Linux/macOS/Git Bash com `jq`):** capture os tokens em variáveis e use `$TOKEN_TREINADOR` /
> `$TOKEN_ATLETA` no lugar dos marcadores:
>
> ```bash
> TOKEN_TREINADOR=$(curl -s -X POST http://localhost:8081/auth/login -H "Content-Type: application/json" \
>   -d '{"email":"carla@qualiflying.com","senha":"senha123"}' | jq -r .token)
> TOKEN_ATLETA=$(curl -s -X POST http://localhost:8081/auth/login -H "Content-Type: application/json" \
>   -d '{"email":"joao@qualiflying.com","senha":"senha123"}' | jq -r .token)
> ```

---

## Teste de tolerância a falhas

Demonstra o `TreinoGateway` do `ms-desempenho` (`@Timeout` 2000 ms, `@Retry` com 2 novas tentativas e
`@Fallback`) reagindo à queda do `ms-treinamentos`. Pré-condição: ter executado o
[roteiro ponta a ponta](#roteiro-de-teste-ponta-a-ponta-api-rest-via-curl) via Docker Compose (passos 1 a 5),
dispondo de um `<TOKEN_ATLETA>` válido.

**1. Simular a queda do `ms-treinamentos`:**

```bash
docker compose stop ms-treinamentos
docker compose ps        # ms-treinamentos não aparece mais como "Up"
```

**2. Repetir o registro de sessão** com `<TOKEN_ATLETA>`:

```bash
curl -i -X POST http://localhost:8083/sessoes \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <TOKEN_ATLETA>" \
  -d '{"atletaId":1,"treinoId":1,"data":"2027-01-05","distancia":8.0,"tempo":2880,"frequenciaCardiaca":148,"calorias":560,"percepcaoEsforco":5,"observacoes":"Tranquilo"}'
```

O que acontece:

1. O `ms-desempenho` continua no ar e valida o JWT localmente (chave pública), mas a chamada
   `GET /treinos/1` ao `ms-treinamentos` falha;
2. `@Timeout` limita cada tentativa a 2000 ms e `@Retry` faz **mais 2 tentativas** com 200 ms de intervalo;
3. esgotadas as tentativas, o `@Fallback` (`treinamentosIndisponivel`) registra um log `WARN` e lança
   `ServicoIndisponivelException`, convertida em **`503 Service Unavailable`**. Nenhuma sessão é gravada.

Resposta esperada:

```http
HTTP/1.1 503 Service Unavailable
Content-Type: application/json

{"status":503,"mensagem":"Servico de treinamentos indisponivel; nao foi possivel validar o treino 1","timestamp":"..."}
```

Log correspondente no `ms-desempenho` (`docker compose logs ms-desempenho`):

```
WARN  [br.edu.ifr.qua.cli.TreinoGateway] (...) Falha ao consultar ms-treinamentos para treino 1: ...
```

**3. Restabelecer o serviço:**

```bash
docker compose start ms-treinamentos
```

> Como o banco H2 é em memória, o `ms-treinamentos` volta **vazio** após reiniciar. Uma nova sessão para o
> treino 1 passa então a retornar `422` (treino inexistente, sem retry nem fallback), comprovando que o serviço
> respondeu. Para voltar ao fluxo completo, recrie prova, plano e treino (passo 4 do roteiro).

O mesmo comportamento pode ser observado na integração `ms-treinamentos → ms-atletas`: com
`docker compose stop ms-atletas`, o `POST /planos` retorna `503` pelo fallback do `AtletaGateway`.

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
