# ADR-0004 — Remover rotas e implementação legadas

**Status:** Aceito  
**Data:** 2026-12-07

## Contexto

As rotas antigas em `/api/**` não seguiam o contrato versionado e podiam devolver entidades diretamente. Elas também não aplicavam de forma consistente as regras de papel e de propriedade exigidas pela API nova.

## Decisão

A aplicação publica o contrato em `/api/v1/**`, remove controllers, services, repositórios e modelos exclusivos da implementação antiga, e nega rotas `/api/**` sem versão. Na primeira etapa, os arquivos de migração antigos foram mantidos para preservar o histórico do Flyway.

## Consequências

- Há um único caminho de API a proteger e documentar; clientes antigos precisam migrar para `/api/v1`.
- Chamadas antigas deixam de funcionar imediatamente, o que pode exigir coordenação com consumidores externos.
- Manter inicialmente tabelas antigas sem uma aplicação que as use cria um período de schema não utilizado, que precisa ser encerrado por decisão de migração própria.
