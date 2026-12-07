# ADR-0005 — Remover tabelas legadas com a migração V7

**Status:** Aceito  
**Data:** 2026-12-07

## Contexto

Depois da remoção da implementação antiga, tabelas como `app_user`, `service_offering` e `service_contract` continuavam no banco sem uso pela API. As tabelas também não correspondiam ao schema final esperado. Apagar os arquivos V1 e V2 não seria seguro, pois o Flyway mantém o histórico das migrações aplicadas.

## Decisão

A migração V7 remove as tabelas e sequences que pertenciam ao modelo antigo. A V8, específica de PostgreSQL, ajusta nomes de constraints, defaults e comentários para corresponder ao schema oficial. V1 e V2 continuam intactas.

## Consequências

- O schema final deixa de carregar estruturas sem consumidores e pode ser comparado com `docs/reference/servicehub_schema.sql`.
- Os dados fictícios introduzidos por V2 são eliminados quando V7 é aplicada; essa remoção é irreversível sem backup.
- PostgreSQL e H2 precisam usar conjuntos de migrações compatíveis, pois a V8 depende de características específicas do PostgreSQL.
