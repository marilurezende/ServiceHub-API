# Decisões técnicas

## 1. Evoluir o banco com Flyway

- **Problema:** o projeto já tinha migrações V1 e V2 aplicáveis e o mapa proíbe alterar migrações executadas.
- **Decisão:** preservar V1/V2 e criar V3 para as tabelas do contrato versionado.
- **Consequência:** dados antigos não são apagados; a API nova mantém um modelo próprio até que exista regra aprovada para converter dados que não possuem senha ou preço de catálogo.

## 2. Separar entidades JPA dos contratos HTTP

- **Problema:** retornar entidades expunha detalhes de persistência e permitia mass assignment.
- **Decisão:** usar DTOs próprios para entrada e saída da API `/api/v1`.
- **Consequência:** os campos de propriedade e status são definidos no serviço com base no usuário autenticado, e `passwordHash` não é serializado.

## 3. Usar exclusão lógica e restringir exclusão física

- **Problema:** remover usuários ou serviços poderia quebrar o histórico de ordens e avaliações.
- **Decisão:** a API marca recursos como inativos e as FKs da migração V3 usam `ON DELETE RESTRICT`.
- **Consequência:** o histórico permanece e operações de desativação verificam ordens ativas.

## 4. Remover a implementação legada não versionada

- **Problema:** as rotas antigas `/api/**` retornavam entidades e não aplicavam as permissões por papel/dono do novo contrato.
- **Decisão:** publicar apenas `/api/v1/**`, remover controllers/serviços/repositórios/modelos legados e negar acesso aos caminhos `/api/**` que não sejam versionados. As migrations antigas são preservadas para manter o histórico Flyway.
- **Consequência:** consumidores antigos precisam migrar para o contrato versionado; os dados e tabelas existentes não são removidos.

## 5. Remover as tabelas legadas por migração (V7)

- **Problema:** as tabelas do modelo antigo (`app_user`, `service_offering`, `service_contract`...) continuavam no banco, sem uso pela API e com FKs sem `ON DELETE RESTRICT`. O critério de aceite pede o schema igual ao da seção 3.
- **Decisão:** criar a V7, que remove essas tabelas e sequences, e a V8 (só PostgreSQL), que renomeia as constraints para os nomes oficiais e iguala defaults e comentários. V1 e V2 não foram editadas.
- **Consequência:** o schema final é idêntico a `docs/reference/servicehub_schema.sql` (verificado com `pg_dump` e pelo teste com Testcontainers). Os dados fictícios da V2 deixam de existir; o histórico das migrações continua no Flyway.

## 6. Um único formato de erro, sem 500 para erro do cliente

- **Problema:** o handler genérico (`Exception.class`) transformava erros do cliente em 500 (método não suportado, `Content-Type` errado, `sort` inválido). Além disso, com `spring.mvc.problemdetails.enabled=true`, o handler padrão do Spring Boot às vezes respondia no lugar do nosso, sem `type`, `timestamp` e `errors`. As respostas 401/403 do filtro de segurança também saíam sem UTF-8.
- **Decisão:** dar prioridade máxima ao `ApiExceptionHandler` (`@Order(HIGHEST_PRECEDENCE)`), devolver com o próprio status as exceções do Spring que implementam `ErrorResponse`, tratar `PropertyReferenceException` (400) e `AccessDeniedException` (403), listar os valores aceitos quando um enum do corpo é inválido e fixar o locale em `pt_BR` para as mensagens de validação.
- **Consequência:** todo erro sai como ProblemDetail com o mesmo formato e em português; só falhas realmente inesperadas viram 500 (com o `X-Request-Id` no `detail` e o erro real só no log).

## 7. Papéis com @PreAuthorize e dono no service

- **Problema:** as regras de papel estavam espalhadas em `if` dentro dos services, e o Mapa pede `@EnableMethodSecurity` + `@PreAuthorize`.
- **Decisão:** regras que dependem só do papel (ADMIN gerencia usuários, PROVIDER publica serviço, CLIENT/PROVIDER abrem ordem) ficam em `@PreAuthorize` nos controllers; regras de dono (BOLA, OWASP API1) continuam no service, comparando com o usuário do token. As checagens antigas nos services foram mantidas como segunda linha de defesa.
- **Consequência:** a regra de acesso fica visível na assinatura do endpoint e o service continua protegido mesmo se for chamado por outro caminho.
