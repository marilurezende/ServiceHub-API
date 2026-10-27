-- Remove as tabelas do modelo antigo (Ciclos 1 e 2), substituídas por users, services,
-- service_requests e reviews desde a V3. Nenhuma classe da API lê essas tabelas, e elas só
-- continham os dados fictícios da V2. Com isso o banco fica igual ao schema da seção 3 do Mapa
-- (inclusive sem FKs sem ON DELETE RESTRICT). Ver docs/decisoes-tecnicas.md, decisão 5.
DROP TABLE IF EXISTS service_review;
DROP TABLE IF EXISTS service_contract;
DROP TABLE IF EXISTS service_offering;
DROP TABLE IF EXISTS profile_provider;
DROP TABLE IF EXISTS user_roles;
DROP TABLE IF EXISTS app_user;

DROP SEQUENCE IF EXISTS service_review_seq;
DROP SEQUENCE IF EXISTS service_contract_seq;
DROP SEQUENCE IF EXISTS service_offering_seq;
DROP SEQUENCE IF EXISTS profile_provider_seq;
DROP SEQUENCE IF EXISTS app_user_seq;
