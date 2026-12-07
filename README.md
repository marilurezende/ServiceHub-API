# ServiceHub API

API REST do ServiceHub (contrato em `/api/v1`) com Spring Boot 4, Java 21, PostgreSQL, Spring Data JPA, Flyway, Spring Security (JWT) e OpenAPI. Segue o **Mapa de Construção v1.2** (`docs/Mapa.pdf`).

## Executar com Docker Compose (recomendado)

Requisito: Docker com Compose.

```bash
docker compose up -d --build
```

O `.env` é opcional para desenvolvimento: sem ele, o Compose usa valores padrão locais seguros para subir a aplicação. Para personalizar esses valores, copie `.env.example` para `.env` (Windows PowerShell: `Copy-Item .env.example .env`) e edite as variáveis antes de subir. Esses padrões e o `.env.example` são apenas para desenvolvimento. Para qualquer uso real, troque as senhas e gere um segredo JWT próprio (Base64 de 32 bytes):

```powershell
$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
[Convert]::ToBase64String($bytes)
```
```bash
openssl rand -base64 32       # Linux/macOS
```

- API: `http://localhost:8090` · health: `/actuator/health`
- Swagger UI: `http://localhost:8090/docs` (botão **Authorize** com o token do login) · OpenAPI: `/api-docs`
- Os dados ficam no volume `postgres_data` e sobrevivem a `docker compose down`/`up`. Para apagar tudo: `docker compose down -v`.
- O primeiro ADMIN é criado no startup a partir de `APP_ADMIN_EMAIL`/`APP_ADMIN_PASSWORD` (senha em BCrypt).

### Variáveis de ambiente

| Variável | Uso |
|---|---|
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | Banco do container PostgreSQL (e conexão da API) |
| `APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD` | Primeiro administrador (senha com 12+ caracteres) |
| `JWT_SECRET` | Segredo HS256 em Base64, mínimo 32 bytes. Sem ele a aplicação não sobe |
| `CORS_ALLOWED_ORIGINS` | Origens do navegador liberadas, separadas por vírgula (padrão `http://localhost:5173`) |
| `SERVER_PORT` | Porta da API no host (padrão `8090`) |
| `JWT_EXPIRATION_SECONDS` | Opcional; padrão 86400 (24 h) |

### Executar sem Docker

Configure `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD` e `JWT_SECRET` e rode `./mvnw spring-boot:run` (Windows: `.\mvnw.cmd spring-boot:run`).

## Contrato

- Todas as rotas em `/api/v1`; rotas antigas `/api/**` sem versão ficam bloqueadas.
- Autenticação: `POST /auth/register`, `POST /auth/login` (devolve `accessToken`), `GET /auth/me`. Demais rotas exigem `Authorization: Bearer <token>`, exceto as públicas da seção 10 do Mapa.
- Recursos: `/users`, `/services`, `/service-requests` (máquina de estados da seção 4), `/service-requests/{id}/reviews`, `/reviews/{id}`, `/info`.
- Criação responde `201` + `Location`; exclusão (lógica) `204`; listagens paginadas (`?page=0&size=20&sort=createdAt,desc`, máximo 100).
- Erros sempre em `application/problem+json` (ProblemDetail, RFC 9457) com `type`, `title`, `status`, `detail`, `instance` e `timestamp`; erros de validação trazem `errors` (mensagens em português). Erros do cliente nunca viram 500.
- Toda resposta tem `X-Request-Id` (o enviado pelo cliente, se for um UUID válido, ou um novo).
- Regras por papel com `@PreAuthorize`; regras de dono (OWASP API1) no service, sempre com o usuário do token.

## Observabilidade

- A métrica de negócio `servicehub_service_requests_transitions_total` conta transições de ordens e usa a tag `to` com o status de destino. Ela pode ser consultada em `/actuator/prometheus`, endpoint restrito a ADMIN.
- Toda resposta inclui `X-Request-Id`. O mesmo ID é colocado no MDC durante a requisição e aparece nas linhas de log geradas nesse intervalo.
- Com o perfil `prod`, os logs do console são estruturados em JSON.

## Política de depreciação da API

- Mudanças incompatíveis entram em uma nova versão, como `/api/v2`; a versão anterior continua disponível por pelo menos seis meses.
- O período e a data de remoção são anunciados no README e no changelog. As operações antigas ficam marcadas como deprecated no OpenAPI.
- Durante a transição, as respostas da versão antiga informam `Deprecation`, `Sunset` e `Link` com a data e a documentação da substituição.
- Encerrado o prazo, a rota antiga responde `410 Gone`.
- Hoje a API oferece somente `/api/v1`; por isso, ainda não emite os headers `Deprecation`, `Sunset` e `Link`.

## Limitações conhecidas

| O quê | Por quê | Impacto | Como resolveria |
|---|---|---|---|
| Sem limite de taxa | Ainda não há limitador no login nem infraestrutura de rate limiting configurada. | O endpoint de login fica mais exposto a tentativas de força bruta e abuso automatizado. | Aplicar limite por IP/conta em gateway ou filtro distribuído, com bloqueio progressivo e métricas de abuso. |
| Sem alertas automáticos | A aplicação exporta métricas, mas não há regras de alerta nem serviço de notificação associado. | Incidentes e degradação podem passar despercebidos até alguém consultar os painéis ou receber relatos. | Configurar Prometheus/Alertmanager com limites para erros, latência e saúde, e encaminhar notificações para a equipe. |
| Sem headers de depreciação | Existe apenas a versão `/api/v1`, sem uma versão substituta anunciada. | Clientes não recebem aviso automatizado de prazo para migração. | Ao publicar uma versão incompatível, aplicar a política acima e emitir `Deprecation`, `Sunset` e `Link` nas respostas antigas. |
| Sem tracing distribuído | O sistema ainda não propaga spans entre serviços nem exporta traces para um coletor. | O `X-Request-Id` ajuda a correlacionar logs locais, mas não mostra o caminho nem a duração de chamadas entre serviços. | Instrumentar com OpenTelemetry/Micrometer Tracing, propagar contexto W3C e exportar spans para um backend de tracing. |

## Banco de dados e migrações

Flyway + `spring.jpa.hibernate.ddl-auto=validate`. Migrações nunca são editadas depois de aplicadas.

| Versão | O que faz |
|---|---|
| V1–V2 | Modelo antigo dos ciclos anteriores (histórico preservado) |
| V3 | Tabelas do contrato: `users`, `services`, `service_requests`, `reviews` |
| V4–V5 | Categorias oficiais, e-mail em minúsculas, índices |
| V6 (PostgreSQL) | Índice parcial de categorias ativas |
| V7 | Remove as tabelas antigas que a API não usa |
| V8 (PostgreSQL) | Nomes de constraints, defaults e comentários iguais ao schema oficial |

As migrações em `db/postgresql-migration` só rodam no PostgreSQL (usam nomes gerados pelo PostgreSQL ou recursos que o H2 não tem). O resultado final é idêntico a `docs/reference/servicehub_schema.sql`, o que é verificado pelo teste com Testcontainers.

## Testes

```bash
./mvnw test      # Windows: .\mvnw.cmd test
./mvnw verify    # o que o GitHub Actions roda
```

| Tipo | Classe | O que cobre |
|---|---|---|
| Unitários (Mockito) | `service/v1/*Test` | Máquina de estados (RN08), abertura de ordem (RN06, RN07), avaliações (RN09), serviços (RN04, RN05, RN10, RN12) |
| Fatia web (`@WebMvcTest`) | `ServicesV1ControllerWebMvcTest` | Validação, 201 + `Location`, ProblemDetail |
| Integração (H2) | `BusinessRulesIntegrationTest` | **Um teste por regra RN01–RN13** (o código da regra está no `@DisplayName`) |
| Integração (H2) | `ProtectedRoutesTest` | 401 em todas as rotas protegidas sem token |
| Integração (H2) | `ApiContractTest` | Paginação, CORS, `X-Request-Id`, OpenAPI, erros nunca 500 |
| PostgreSQL real (Testcontainers) | `PostgresMigrationIntegrationTest` | Todas as migrações, `validate` e schema igual ao oficial |

O teste com Testcontainers precisa de Docker; sem Docker ele é ignorado (no GitHub Actions ele roda).

**Para a banca:** escolha uma regra (ex.: RN07), quebre-a no service (ex.: copie o preço atual em vez do congelado) e rode só o teste dela: `./mvnw test -Dtest=BusinessRulesIntegrationTest#rn07PriceIsFrozen`.

## Documentação do projeto

- `docs/diagnostico.md`: comparação do projeto com o Mapa (etapa 1).
- `docs/adr/README.md`: índice dos sete registros de decisão arquitetural (ADRs), com contexto, decisão e consequências.
- `docs/decisoes-tecnicas.md`: atalho para o diretório de ADRs.
- `CLAUDE.md`: contexto do projeto para assistentes de IA (stack, convenções, decisões).
