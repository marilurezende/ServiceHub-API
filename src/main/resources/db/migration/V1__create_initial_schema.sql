CREATE SEQUENCE app_user_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE profile_provider_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE service_offering_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE service_contract_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE service_review_seq START WITH 1 INCREMENT BY 50;

CREATE TABLE app_user (
    id BIGINT NOT NULL,
    birth_date DATE,
    cpf VARCHAR(255),
    email VARCHAR(255),
    name VARCHAR(255),
    phone VARCHAR(255),
    CONSTRAINT app_user_pkey PRIMARY KEY (id)
);

CREATE TABLE profile_provider (
    id BIGINT NOT NULL,
    active BOOLEAN NOT NULL,
    professional_description VARCHAR(255),
    specialty VARCHAR(255),
    user_id BIGINT,
    CONSTRAINT profile_provider_pkey PRIMARY KEY (id),
    CONSTRAINT fk_profile_provider_user
        FOREIGN KEY (user_id) REFERENCES app_user (id)
);

CREATE TABLE user_roles (
    user_id BIGINT NOT NULL,
    roles VARCHAR(255),
    CONSTRAINT uk_user_roles_user_role UNIQUE (user_id, roles),
    CONSTRAINT fk_user_roles_user
        FOREIGN KEY (user_id) REFERENCES app_user (id)
);

CREATE TABLE service_offering (
    id BIGINT NOT NULL,
    category VARCHAR(255),
    description VARCHAR(255),
    duration NUMERIC(21, 0),
    name VARCHAR(255),
    provider_id BIGINT,
    CONSTRAINT service_offering_pkey PRIMARY KEY (id),
    CONSTRAINT fk_service_offering_provider
        FOREIGN KEY (provider_id) REFERENCES profile_provider (id)
);

CREATE TABLE service_contract (
    id BIGINT NOT NULL,
    price NUMERIC(38, 2),
    service_date DATE,
    status VARCHAR(255),
    client_id BIGINT,
    service_id BIGINT,
    CONSTRAINT service_contract_pkey PRIMARY KEY (id),
    CONSTRAINT chk_service_contract_status
        CHECK (status IN ('PENDING', 'ACCEPTED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT fk_service_contract_client
        FOREIGN KEY (client_id) REFERENCES app_user (id),
    CONSTRAINT fk_service_contract_service
        FOREIGN KEY (service_id) REFERENCES service_offering (id)
);

CREATE TABLE service_review (
    id BIGINT NOT NULL,
    comments VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE,
    rating INTEGER NOT NULL,
    contract_id BIGINT NOT NULL,
    CONSTRAINT service_review_pkey PRIMARY KEY (id),
    CONSTRAINT chk_service_review_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT fk_service_review_contract
        FOREIGN KEY (contract_id) REFERENCES service_contract (id)
);
