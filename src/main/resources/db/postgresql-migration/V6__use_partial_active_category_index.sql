DROP INDEX idx_services_category;

CREATE INDEX idx_services_category ON services (category) WHERE is_active;
