INSERT INTO app_user (id, name, birth_date, cpf, email, phone)
VALUES
    (nextval('app_user_seq'), 'Ana Cliente', DATE '1992-05-14', '00000000000', 'ana.cliente@example.com', '11900000001'),
    (nextval('app_user_seq'), 'Bruno Eletricista', DATE '1987-09-22', '11111111111', 'bruno.eletricista@example.com', '11900000002'),
    (nextval('app_user_seq'), 'Carla Encanadora', DATE '1990-02-08', '22222222222', 'carla.encanadora@example.com', '11900000003');

INSERT INTO user_roles (user_id, roles)
SELECT id, CASE email
    WHEN 'ana.cliente@example.com' THEN 'CLIENT'
    ELSE 'PROVIDER'
END
FROM app_user
WHERE email IN (
    'ana.cliente@example.com',
    'bruno.eletricista@example.com',
    'carla.encanadora@example.com'
);

INSERT INTO profile_provider (id, user_id, specialty, professional_description, active)
SELECT nextval('profile_provider_seq'), id, 'Eletricista', 'Atendimento residencial e pequenos reparos elétricos.', TRUE
FROM app_user
WHERE email = 'bruno.eletricista@example.com';

INSERT INTO profile_provider (id, user_id, specialty, professional_description, active)
SELECT nextval('profile_provider_seq'), id, 'Encanadora', 'Manutenção hidráulica e instalação de torneiras.', TRUE
FROM app_user
WHERE email = 'carla.encanadora@example.com';

INSERT INTO service_offering (id, name, category, description, duration, provider_id)
SELECT nextval('service_offering_seq'), 'Instalação de luminária', 'Elétrica',
       'Instalação de luminária em ponto elétrico existente.', 3600000000000,
       provider.id
FROM profile_provider provider
JOIN app_user provider_user ON provider_user.id = provider.user_id
WHERE provider_user.email = 'bruno.eletricista@example.com';

INSERT INTO service_offering (id, name, category, description, duration, provider_id)
SELECT nextval('service_offering_seq'), 'Troca de tomada', 'Elétrica',
       'Substituição de tomada residencial.', 1800000000000,
       provider.id
FROM profile_provider provider
JOIN app_user provider_user ON provider_user.id = provider.user_id
WHERE provider_user.email = 'bruno.eletricista@example.com';

INSERT INTO service_offering (id, name, category, description, duration, provider_id)
SELECT nextval('service_offering_seq'), 'Instalação de torneira', 'Hidráulica',
       'Remoção e instalação de torneira em ponto existente.', 2700000000000,
       provider.id
FROM profile_provider provider
JOIN app_user provider_user ON provider_user.id = provider.user_id
WHERE provider_user.email = 'carla.encanadora@example.com';

INSERT INTO service_contract (id, service_id, client_id, status, service_date, price)
SELECT nextval('service_contract_seq'), offering.id, client.id, 'COMPLETED',
       DATE '2026-09-15', 180.00
FROM service_offering offering
JOIN profile_provider provider ON provider.id = offering.provider_id
JOIN app_user provider_user ON provider_user.id = provider.user_id
CROSS JOIN app_user client
WHERE offering.name = 'Instalação de luminária'
  AND provider_user.email = 'bruno.eletricista@example.com'
  AND client.email = 'ana.cliente@example.com';

INSERT INTO service_contract (id, service_id, client_id, status, service_date, price)
SELECT nextval('service_contract_seq'), offering.id, client.id, 'PENDING',
       DATE '2026-11-10', 120.00
FROM service_offering offering
JOIN profile_provider provider ON provider.id = offering.provider_id
JOIN app_user provider_user ON provider_user.id = provider.user_id
CROSS JOIN app_user client
WHERE offering.name = 'Instalação de torneira'
  AND provider_user.email = 'carla.encanadora@example.com'
  AND client.email = 'ana.cliente@example.com';

INSERT INTO service_review (id, contract_id, rating, comments, created_at)
SELECT nextval('service_review_seq'), contract.id, 5,
       'Serviço bem executado e atendimento pontual.',
       TIMESTAMP '2026-09-15 16:30:00'
FROM service_contract contract
JOIN service_offering offering ON offering.id = contract.service_id
JOIN profile_provider provider ON provider.id = offering.provider_id
JOIN app_user provider_user ON provider_user.id = provider.user_id
WHERE contract.status = 'COMPLETED'
  AND provider_user.email = 'bruno.eletricista@example.com'
  AND contract.service_date = DATE '2026-09-15';
