# ADR-0002 — Separar DTOs das entidades JPA

**Status:** Aceito  
**Data:** 2026-12-07

## Contexto

As entidades JPA representam o modelo de persistência. Usá-las diretamente como entrada ou saída HTTP expõe detalhes internos, acopla o contrato à estrutura do banco e pode permitir que o cliente envie campos que deveria controlar o servidor.

## Decisão

A API `/api/v1` usa DTOs próprios para receber e devolver dados. O service define proprietário, papel, estado inicial e demais campos internos com base na conta autenticada e nas regras do domínio.

## Consequências

- Alterações no banco podem ser feitas sem alterar automaticamente o formato público da API; hashes de senha e outros campos internos não são serializados.
- Cada recurso precisa de mapeamento entre DTO e entidade, o que acrescenta código e exige manter os mapeamentos atualizados quando o contrato muda.
- Campos graváveis precisam ser escolhidos explicitamente; novos campos não passam a ser aceitos por acidente.
