# Diagnóstico da refatoração do Ciclo 3

Comparação inicial com o Mapa de Construção (versão 1.2), revisada após a implementação do contrato `/api/v1`.

| Critério do guia | Situação atual |
|---|---|
| API versionada, cadastro, login, `/auth/me` | Implementado em `/api/v1`; controllers e camadas de negócio legados removidos, e rotas `/api/**` permanecem bloqueadas. |
| DTOs, validação e resposta sem senha | DTOs de entrada e saída para os recursos v1; senha BCrypt não é serializada. |
| Usuários, papéis e administrador inicial por ambiente | `CLIENT`, `PROVIDER`, `ADMIN`; primeiro administrador configurado por `APP_ADMIN_EMAIL` e `APP_ADMIN_PASSWORD`. |
| Serviços e filtros públicos | CRUD lógico, autorização por dono/admin e filtros por categoria, prestador, faixa de preço e texto. |
| Ordens e ciclo de vida | Criação com preço congelado, autorização de participantes e transições validadas no serviço. |
| Avaliações | Uma avaliação por ordem concluída, apenas pelo cliente da ordem. |
| Paginação, `Location`, erros e rastreio | Listagens paginadas; tamanho máximo 100; criação com `Location`; erros padronizados e `X-Request-Id`. |
| Flyway, PostgreSQL, Docker Compose e volume | V1/V2/V3 preservadas; V4 alinha categorias e normalização de e-mail, V5 cria índices e V6 troca o índice de categoria pelo índice parcial oficial no PostgreSQL; compose com Postgres, healthchecks e volume. |
| CORS, OpenAPI, actuator | Configuração CORS explícita; Swagger em `/docs`; OpenAPI em `/api-docs`; health público e métricas restritas a ADMIN. |
| Testes de negócio | Testes web cobrem os principais cenários das RN01–RN13, incluindo papéis, propriedade, ciclo de vida, preço congelado, avaliações, desativação e tokens. Ver a revisão de 26/10 abaixo. |
| Integração PostgreSQL real | Testcontainers verifica Flyway, validação do schema e criação do administrador; a execução local com PostgreSQL passou. |
| Pipeline | Workflow GitHub Actions executa `./mvnw verify`; pipeline verde confirmado em dezembro de 2026. |

## Pendências que dependem do material oficial

O schema oficial está preservado em `docs/reference/servicehub_schema.sql`, fora dos caminhos executados pelo Flyway. A enum `ServiceCategory` agora corresponde às 21 categorias oficiais; a V4 atualiza o `CHECK` e migra categorias provisórias, convertendo equivalências diretas e classificando as categorias sem equivalente como `OUTROS`.

Antes de aplicar a V4 em banco com usuários existentes, verifique duplicidades de e-mail ignorando maiúsculas/minúsculas com a consulta indicada no schema de referência. A normalização falhará se houver duplicidades; elas devem ser resolvidas antes da migração.

O schema anterior não tem `password_hash` nem preço associado à oferta de serviço (o preço antigo existe apenas no contrato). Portanto, V3 preserva as tabelas legadas, sem inventar credenciais ou preços para converter registros. A API nova usa as tabelas `users`, `services`, `service_requests` e `reviews`; uma migração de dados histórica requer decisão do professor sobre como tratar essas informações.

O `mvn verify` local conclui com sucesso usando H2. A execução real da migração e validação no PostgreSQL e o resultado do workflow GitHub Actions ainda dependem de um ambiente Docker funcional e da execução do pipeline no repositório.

## Revisão de 26/10/2026: conferência item a item com o Mapa

Itens que ainda não atendiam e foram corrigidos:

| Item do Mapa | Situação anterior | Correção |
|---|---|---|
| Seção 5/12: nenhum 500 para erro do cliente | 405, 415 e `sort` inválido viravam 500 | `ApiExceptionHandler` trata `ErrorResponse`, `PropertyReferenceException` e `AccessDeniedException` |
| Seção 5: formato de erro único | O handler padrão do Boot às vezes respondia sem `type`/`timestamp`/`errors`; 401/403 sem UTF-8 | `@Order(HIGHEST_PRECEDENCE)` e UTF-8 nas respostas do filtro |
| Seção 5: enum inválido lista os valores aceitos | Mensagem genérica para enum no corpo | `detail` e `errors` com os valores aceitos |
| Seção 8: mensagens em português | Dependiam do locale do container (inglês no Docker) | `spring.web.locale=pt_BR` fixo |
| Seção 6.4/RN06: serviço inativo → 409 | Respondia 404 | 409 `business-rule` (404 só para serviço inexistente) |
| Seção 10: `@PreAuthorize` para regras por papel | Não era usado | Aplicado em usuários, publicação de serviço e abertura de ordem |
| Seção 10: Swagger com Authorize | Botão aparecia mas o token não era enviado | `security` global com bearer; rotas públicas sem cadeado |
| Etapa 7: OpenAPI com todos os status codes e ProblemDetail | Só 200 documentado | Tabela da seção 6 aplicada por `OpenApiCustomizer`, com exemplos |
| Seção 3/12: schema igual ao oficial | Tabelas legadas e nomes de constraint diferentes | V7 e V8; `pg_dump` idêntico ao schema de referência |
| Seção 5: datas no horário de Brasília, sem fuso | Container em UTC e frações de segundo | `TZ=America/Sao_Paulo` no Compose e datas truncadas em segundos |
| Seção 12: `docker compose up` sem passo manual | `.env.example` com segredo JWT inválido | Valores de desenvolvimento válidos |
| Seção 9/12: um teste por regra; 401 nas rotas protegidas | Regras agrupadas em um teste; 401 só em `/users` | `BusinessRulesIntegrationTest` (RN01–RN13) e `ProtectedRoutesTest` |
| Etapa 6: unitários com Mockito e fatia `@WebMvcTest` | Inexistentes | `service/v1/*Test` e `ServicesV1ControllerWebMvcTest` |
| Seção 1: arquivo de contexto para IA | Inexistente | `CLAUDE.md` |

Pendências que dependem do repositório: conferir o histórico de commits/tags por etapa.

## Revisão de dezembro de 2026

### Aula 14 — Contrato e validação da bancada

- `GET /api/v1/info` retorna `status: "OK"`, conforme o primeiro passo da bancada; `ApiContractTest` verifica esse valor.
- A suíte de integração do contrato foi executada com sucesso após o ajuste.

### Aula 15 — Observabilidade e ciclo de vida da API

- O service registra `servicehub.service_requests.transitions`, uma métrica de negócio com a tag de cardinalidade limitada `to`.
- `/actuator/metrics` e `/actuator/prometheus` exigem papel ADMIN; testes cobrem contagem de transições, exposição Prometheus e autorização.
- O filtro propaga `X-Request-Id` para o MDC, registra o acesso e limpa o contexto no `finally`; o padrão de console inclui o ID. No perfil `prod`, os logs são estruturados em JSON.
- O README documenta a política para futuras mudanças incompatíveis: nova versão, prazo mínimo de seis meses, anúncio, headers de depreciação e resposta `410 Gone` após o prazo. Como só existe v1, esses headers ainda não são emitidos.

### Aula 16 — Governança e limites conhecidos

- As sete decisões técnicas foram registradas em ADRs com contexto, decisão e consequências, incluindo custos e limitações.
- O README lista limitações conhecidas: ausência de rate limiting, alertas automáticos, headers de depreciação ativos e tracing distribuído, com impactos e possíveis soluções.
