# ADR-0003 — Desativar usuários e serviços em vez de apagá-los

**Status:** Aceito  
**Data:** 2026-12-07

## Contexto

Ordens e avaliações guardam referências a clientes, prestadores e serviços. Apagar fisicamente um desses registros pode apagar ou invalidar o histórico de outras pessoas. Também é necessário impedir exclusões físicas que deixem referências quebradas.

## Decisão

As operações de exclusão da API desativam o usuário ou serviço (`is_active = false`). As chaves estrangeiras relevantes usam `ON DELETE RESTRICT`, para que o banco recuse um DELETE físico quando ainda houver referências.

## Consequências

- O histórico de ordens e avaliações continua ligado aos mesmos registros; o banco também atua como última proteção contra remoção física acidental.
- Consultas que apresentam recursos disponíveis precisam filtrar os inativos, enquanto consultas históricas podem precisar mostrá-los.
- Os registros desativados continuam ocupando espaço e permanecem armazenados; é preciso decidir futuramente como tratar retenção e solicitações de remoção de dados.
