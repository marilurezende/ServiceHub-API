UPDATE users SET email = LOWER(email) WHERE email <> LOWER(email);

ALTER TABLE users
    ADD CONSTRAINT chk_users_email_low CHECK (email = LOWER(email));

ALTER TABLE services
    DROP CONSTRAINT ck_services_category;

UPDATE services
SET category = CASE category
    WHEN 'HIDRAULICA' THEN 'ENCANAMENTO'
    WHEN 'INFORMATICA' THEN 'SUPORTE_TECNICO'
    WHEN 'MUDANCAS' THEN 'MUDANCA'
    WHEN 'LIMPEZA' THEN 'LIMPEZA'
    WHEN 'ELETRICA' THEN 'ELETRICA'
    WHEN 'PINTURA' THEN 'PINTURA'
    WHEN 'JARDINAGEM' THEN 'JARDINAGEM'
    WHEN 'MONTAGEM_MOVEIS' THEN 'MONTAGEM_MOVEIS'
    WHEN 'AR_CONDICIONADO' THEN 'AR_CONDICIONADO'
    WHEN 'OUTROS' THEN 'OUTROS'
    ELSE 'OUTROS'
END;

ALTER TABLE services
    ADD CONSTRAINT chk_services_category CHECK (category IN (
        'LIMPEZA', 'DIARISTA', 'ENCANAMENTO', 'ELETRICA', 'JARDINAGEM', 'PINTURA',
        'MARCENARIA', 'PEDREIRO', 'DEDETIZACAO', 'AR_CONDICIONADO', 'CHAVEIRO',
        'MONTAGEM_MOVEIS', 'MUDANCA', 'SUPORTE_TECNICO', 'MANUTENCAO_COMPUTADORES',
        'DESENVOLVIMENTO_SOFTWARE', 'REDES_E_INFRAESTRUTURA', 'SEGURANCA_DIGITAL',
        'RECUPERACAO_DE_DADOS', 'CONSULTORIA_TI', 'OUTROS'
    ));

CREATE INDEX idx_services_provider ON services (provider_id);
CREATE INDEX idx_requests_service ON service_requests (service_id);
CREATE INDEX idx_requests_client ON service_requests (client_id);
CREATE INDEX idx_requests_status ON service_requests (status);
CREATE INDEX idx_reviews_reviewer ON reviews (reviewer_id);
