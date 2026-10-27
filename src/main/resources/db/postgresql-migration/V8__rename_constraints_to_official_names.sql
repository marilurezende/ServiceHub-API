-- Alinha os nomes das constraints criadas na V3 aos nomes do schema oficial
-- (docs/reference/servicehub_schema.sql). A regra de cada constraint não muda, só o nome.
-- Fica na pasta postgresql-migration porque as constraints sem nome explícito na V3
-- (users_email_key, reviews_request_id_key) recebem nomes gerados pelo PostgreSQL.
ALTER TABLE users            RENAME CONSTRAINT users_email_key                TO uk_users_email;
ALTER TABLE users            RENAME CONSTRAINT ck_users_role                  TO chk_users_role;

ALTER TABLE services         RENAME CONSTRAINT ck_services_price              TO chk_services_price;

ALTER TABLE service_requests RENAME CONSTRAINT fk_service_requests_service    TO fk_requests_service;
ALTER TABLE service_requests RENAME CONSTRAINT fk_service_requests_client     TO fk_requests_client;
ALTER TABLE service_requests RENAME CONSTRAINT ck_service_requests_status     TO chk_requests_status;
ALTER TABLE service_requests RENAME CONSTRAINT ck_service_requests_total_price TO chk_requests_price;

ALTER TABLE reviews          RENAME CONSTRAINT reviews_request_id_key         TO uk_reviews_request;
ALTER TABLE reviews          RENAME CONSTRAINT ck_reviews_rating              TO chk_reviews_rating;

-- Defaults e comentários idênticos ao schema oficial (CURRENT_TIMESTAMP e NOW() são equivalentes).
ALTER TABLE users            ALTER COLUMN created_at SET DEFAULT NOW();
ALTER TABLE users            ALTER COLUMN updated_at SET DEFAULT NOW();
ALTER TABLE services         ALTER COLUMN created_at SET DEFAULT NOW();
ALTER TABLE services         ALTER COLUMN updated_at SET DEFAULT NOW();
ALTER TABLE service_requests ALTER COLUMN created_at SET DEFAULT NOW();
ALTER TABLE service_requests ALTER COLUMN updated_at SET DEFAULT NOW();
ALTER TABLE reviews          ALTER COLUMN created_at SET DEFAULT NOW();

COMMENT ON TABLE  users                        IS 'Usuários da plataforma. Papel único por usuário.';
COMMENT ON COLUMN users.password_hash          IS 'Hash BCrypt (60 caracteres). Nunca sai em respostas da API.';
COMMENT ON COLUMN users.is_active              IS 'FALSE = usuário excluído logicamente: não faz login e o JWT deixa de valer.';
COMMENT ON COLUMN services.category            IS 'Mesmo conjunto do enum Java ServiceCategory (EnumType.STRING). Nova categoria = nova migração.';
COMMENT ON COLUMN service_requests.total_price IS 'Snapshot de services.price na criação. Mudar o preço do serviço não altera ordens existentes.';
COMMENT ON COLUMN service_requests.status      IS 'Máquina de estados validada na camada de serviço; o CHECK só garante valores conhecidos.';
