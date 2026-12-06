# Proposta de Projeto — Quali Flying

**Sistema de Gestão de Corrida e Treinamento Esportivo**
Backend em Java + Quarkus com Arquitetura de Microsserviços
Trabalho Final — Programação para Web II / Desenvolvimento de Sistemas (2026)

## 1. Conceito do Sistema
- **Nome provisório:** Quali Flying — Sistema de Gestão de Corrida e Treinamento Esportivo.
- **Arquitetura:** 3 microsserviços independentes em Java + Quarkus com persistência própria em H2 em memória e comunicação via Quarkus REST Client.
- **Perfis:** `ATLETA` (consulta planejamento, registra sessões e acompanha evolução) e `TREINADOR` (cadastra atletas, cria planos e prescreve treinos).

## 2. Arquitetura de Microsserviços
- `ms-atletas` | Banco H2: `atletas_db` | Porta: `8081` | Responsabilidade: Atletas, treinadores, perfis e autenticação JWT.
- `ms-treinamentos` | Banco H2: `treinamentos_db` | Porta: `8082` | Responsabilidade: Planos de treinamento, treinos prescritos e provas.
- `ms-desempenho` | Banco H2: `desempenho_db` | Porta: `8083` | Responsabilidade: Sessões realizadas e indicadores consolidados de desempenho.
- **Regra:** Bancos isolados; sem relacionamento JPA entre microsserviços diferentes (usar apenas IDs lógicos como `atletaId` e `treinoId`).

## 3. Modelo de Dados
- **MS Atletas (`atletas_db`):**
  - `Atleta`: `id`, `nome`, `email`, `senha`, `dataNascimento`, `peso`, `altura`, `nivel`, `objetivo`
  - `Treinador`: `id`, `nome`, `email`, `senha`, `especialidade`
- **MS Treinamentos (`treinamentos_db`):**
  - `PlanoTreinamento`: `id`, `atletaId`, `treinadorId`, `provaId`, `nome`, `objetivo`, `dataInicio`, `dataFim`, `status`
  - `Treino`: `id`, `planoId`, `data`, `tipo`, `distancia`, `duracao`, `paceAlvo`, `descricao`, `status`
  - `Prova`: `id`, `nome`, `data`, `distancia`, `local`, `objetivo`
- **MS Desempenho (`desempenho_db`):**
  - `SessaoTreino`: `id`, `atletaId`, `treinoId`, `data`, `distancia`, `tempo`, `paceMedio`, `frequenciaCardiaca`, `calorias`, `percepcaoEsforco`, `observacoes`
  - `ResumoDesempenho`: `id`, `atletaId`, `periodo`, `distanciaTotal`, `tempoTotal`, `paceMedio`, `treinosRealizados`, `maiorDistancia`

## 4. Endpoints Planejados
- **MS Atletas:** `POST /atletas`, `GET /atletas`, `GET /atletas/{id}`, `PUT /atletas/{id}`, `DELETE /atletas/{id}`, `POST /treinadores`, `GET /treinadores/{id}`, `POST /auth/login`.
- **MS Treinamentos:** `POST /planos`, `GET /planos/{id}`, `GET /planos/atleta/{atletaId}`, `PUT /planos/{id}`, `DELETE /planos/{id}`, `POST /treinos`, `GET /treinos/{id}`, `GET /treinos/plano/{planoId}`, `PUT /treinos/{id}`, `DELETE /treinos/{id}`, `POST /provas`, `GET /provas`, `GET /planos/prova/{provaId}`.
- **MS Desempenho:** `POST /sessoes`, `GET /sessoes/{id}`, `GET /sessoes/atleta/{atletaId}`, `PUT /sessoes/{id}`, `DELETE /sessoes/{id}`, `GET /desempenho/atleta/{id}/resumo`, `GET /desempenho/atleta/{id}/evolucao`.

## 5. Requisitos Não Funcionais
- **Segurança:** JWT (SmallRye JWT) com roles `ATLETA` e `TREINADOR` e hash seguro de senha.
- **Resiliência:** SmallRye Fault Tolerance (`@Timeout`, `@Retry` e `@Fallback`) nos REST Clients.
- **Observabilidade:** Health Checks (`/q/health`), Metrics (`/q/metrics`) e logs estruturados.
