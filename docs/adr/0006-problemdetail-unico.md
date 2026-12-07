# ADR-0006 — Padronizar erros HTTP com ProblemDetail

**Status:** Aceito  
**Data:** 2026-12-07

## Contexto

Tratamentos diferentes produziam corpos de erro inconsistentes. Algumas exceções causadas por requisições inválidas acabavam como 500, e respostas da segurança podiam omitir campos ou mensagens em português que o contrato precisava oferecer.

## Decisão

Um `ApiExceptionHandler` prioritário converte erros da API para ProblemDetail e preserva o status adequado para falhas conhecidas do Spring. Erros de validação, parâmetros, permissões e regras de negócio recebem tratamento explícito; o locale das mensagens é fixado em `pt_BR`. Exceções inesperadas seguem como 500 e são registradas no log com o request ID.

## Consequências

- Clientes recebem uma forma uniforme de interpretar falhas, com status e detalhes apropriados, e erros de entrada deixam de ser confundidos com falhas internas.
- O handler precisa acompanhar novas classes de erro e preservar cabeçalhos/status fornecidos pelo Spring.
- Detalhes de exceções inesperadas não são devolvidos ao cliente; investigar essas falhas depende dos logs correlacionados pelo request ID.
