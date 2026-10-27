# Contexto do projeto: ServiceHub API

Arquivo de contexto para assistentes de IA (seção 1 do Mapa). A especificação completa é `docs/Mapa.pdf` (v1.2); em caso de dúvida, **o Mapa vence o código**.

## Stack
- Java 21, Spring Boot 4.1, Spring Web MVC, Spring Data JPA, Spring Security (resource server JWT HS256), Bean Validation.
- PostgreSQL 17 + Flyway (`ddl-auto=validate`). Testes: JUnit 5, Mockito, MockMvc, H2 (perfil `test`), Testcontainers.
- Docker multi-stage + Docker Compose (API em `localhost:8090`). CI: GitHub Actions com `./mvnw verify`.

## Estrutura
- `controller/v1`: rotas `/api/v1/**`, `@Valid`, `@PreAuthorize` para regras de papel, `ResponseEntity` com `Location`.
- `service/v1`: regras de negócio (RN01–RN13), regras de dono (sempre com `CurrentAccountService`, nunca com id do corpo), sanitização (`TextSanitizer`).
- `api/v1`: DTOs (`ApiDtos`), `ApiException`, `ApiExceptionHandler` (ProblemDetail), `RequestIdFilter`.
- `model/v1`: entidades JPA (`@Enumerated(STRING)`, `BigDecimal` para dinheiro). `repository/v1`: Spring Data.
- `db/migration` (todas as bases) e `db/postgresql-migration` (só PostgreSQL).

## Convenções obrigatórias
- Toda rota em `/api/v1`; JSON camelCase; datas ISO-8601 sem fuso (horário de Brasília).
- Criação: 201 + `Location`. Exclusão: 204 (sempre lógica, `is_active = false`). Listagens paginadas (padrão 20, máximo 100).
- Erros: `ApiException` → ProblemDetail `urn:servicehub:problem:<tipo>` (400 validation-error, 401 unauthorized, 403 forbidden, 404 not-found, 409 email-already-exists/business-rule/invalid-transition). Nunca 500 para erro do cliente.
- Nunca expor entidade JPA nem `passwordHash`; DTO de entrada nunca tem `id`, `role`, `providerId`, `clientId`, `status` (na criação).
- Banco evolui só por migração nova `V{n+1}__descricao.sql`; nunca editar migração aplicada.
- Toda regra de negócio tem teste que falha quando ela é quebrada, com o código da regra no `@DisplayName`.
- Commits pequenos: `feat:`, `fix:`, `refactor:`, `test:`, `docs:`.

## Como pedir mudanças à IA
Uma mudança por vez, com o trecho do Mapa correspondente. Antes de aceitar: conferir rota, status code, camada certa, DTO em vez de entidade e ausência de senha na resposta. Depois: provar com um teste que falha quando a regra é quebrada.

## Decisões
Ver `docs/decisoes-tecnicas.md`.
