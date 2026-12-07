# ADR-0007 — Autorizar por papel no controller e validar propriedade no service

**Status:** Aceito  
**Data:** 2026-12-07

## Contexto

As operações têm regras de papel, como permitir que apenas ADMIN gerencie usuários, e regras de propriedade, como permitir que um prestador altere apenas seus próprios serviços. Regras de acesso espalhadas dificultam identificar os controles de cada endpoint e deixam risco de acesso a objetos de outros usuários (BOLA/OWASP API1).

## Decisão

Regras que dependem do papel são declaradas com `@PreAuthorize` nos controllers, com segurança por método habilitada. O service continua verificando se o usuário autenticado é dono ou participante do objeto. Verificações de papel já existentes nos services são mantidas como defesa adicional.

## Consequências

- A regra de papel fica visível junto ao endpoint, enquanto a checagem de propriedade permanece perto da operação de domínio e funciona mesmo quando o service é chamado por outro caminho.
- Algumas decisões de acesso ficam duplicadas; testes devem impedir que controller e service passem a aplicar regras divergentes.
- Alterar papéis ou relações de propriedade pode exigir atualizar tanto as expressões de segurança quanto as regras de domínio.
