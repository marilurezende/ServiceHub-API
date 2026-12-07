# ADR-0001 — Evoluir o banco com Flyway sem editar migrações aplicadas

**Status:** Aceito  
**Data:** 2026-12-07

## Contexto

O repositório já tinha as migrações V1 e V2. Depois que uma migração é aplicada em algum ambiente, alterar seu conteúdo faz o histórico registrado pelo Flyway divergir do arquivo e pode impedir novas inicializações.

## Decisão

As migrações existentes permanecem como foram aplicadas. A estrutura da API versionada foi introduzida em novas migrações, começando pela V3, em vez de reescrever V1 ou V2.

## Consequências

- O Flyway consegue comparar o histórico do banco com os arquivos sem mascarar mudanças retroativas.
- Ambientes antigos podem manter dados que a API nova não usa; convertê-los exige uma migração própria e regras explícitas para campos sem equivalente, como senha e preço de catálogo.
- O histórico de migrações cresce e pode exigir scripts adicionais para corrigir decisões antigas.
