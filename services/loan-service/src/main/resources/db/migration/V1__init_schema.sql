-- Customers table
CREATE TABLE customers (
    customer_number VARCHAR(20) PRIMARY KEY,
    full_name       VARCHAR(255) NOT NULL,
    email           VARCHAR(255),
    phone_number    VARCHAR(20),
    national_id     VARCHAR(20),
    is_active       BOOLEAN DEFAULT TRUE,
    is_subscribed   BOOLEAN DEFAULT FALSE,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- Loans table
CREATE TABLE loans (
    id               BIGSERIAL PRIMARY KEY,
    customer_number  VARCHAR(20) NOT NULL REFERENCES customers(customer_number),
    requested_amount NUMERIC(12,2) NOT NULL,
    approved_amount  NUMERIC(12,2),
    score            INTEGER,
    scoring_token    VARCHAR(255),
    exclusion        BOOLEAN,
    exclusion_reason VARCHAR(500),
    retry_count      INTEGER DEFAULT 0,
    next_retry_time  TIMESTAMPTZ,
    interest_rate    DOUBLE PRECISION,
    total_repaid     NUMERIC(12,2) DEFAULT 0,
    due_date         TIMESTAMPTZ,
    status           VARCHAR(20) NOT NULL,
    created_at       TIMESTAMPTZ DEFAULT NOW(),
    updated_at       TIMESTAMPTZ DEFAULT NOW(),
    completed_at     TIMESTAMPTZ
);

CREATE INDEX idx_loans_customer_number ON loans(customer_number);
CREATE INDEX idx_loans_status ON loans(status);

-- Loan repayments table
CREATE TABLE loan_repayments (
    id       BIGSERIAL PRIMARY KEY,
    loan_id  BIGINT NOT NULL REFERENCES loans(id),
    amount   NUMERIC(12,2) NOT NULL,
    late     BOOLEAN DEFAULT FALSE,
    paid_at  TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_repayments_loan_id ON loan_repayments(loan_id);

-- Event outbox table
CREATE TABLE event_outbox (
    id           BIGSERIAL PRIMARY KEY,
    aggregate_id VARCHAR(255) NOT NULL,
    event_type   VARCHAR(100) NOT NULL,
    payload      TEXT,
    published    BOOLEAN DEFAULT FALSE,
    created_at   TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_outbox_unpublished ON event_outbox(published, created_at) WHERE published = FALSE;

-- Event log table (used by event-processor for idempotent consumption)
CREATE TABLE IF NOT EXISTS event_log (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) UNIQUE NOT NULL,
    aggregate_id VARCHAR(255),
    event_type VARCHAR(100) NOT NULL,
    payload TEXT,
    processed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_event_log_event_id ON event_log(event_id);
CREATE INDEX idx_event_log_type ON event_log(event_type);

-- Seed customers (10 Kenyan customers)
INSERT INTO customers (customer_number, full_name, email, phone_number, national_id, is_active, is_subscribed, created_at) VALUES
('KE001', 'Wanjiku Kamau',    'wanjiku@email.com',  '+254700000001', '12345678', TRUE, TRUE,  NOW()),
('KE002', 'Odhiambo Otieno',  'odhiambo@email.com', '+254700000002', '23456789', TRUE, TRUE,  NOW()),
('KE003', 'Akinyi Nyong''o',  'akinyi@email.com',   '+254700000003', '34567890', TRUE, TRUE,  NOW()),
('KE004', 'Kipchoge Korir',   'kipchoge@email.com', '+254700000004', '45678901', TRUE, FALSE, NOW()),
('KE005', 'Nafula Wekesa',    'nafula@email.com',   '+254700000005', '56789012', TRUE, TRUE,  NOW()),
('KE006', 'Mutua Kilonzo',    'mutua@email.com',    '+254700000006', '67890123', TRUE, TRUE,  NOW()),
('KE007', 'Chebet Rono',      'chebet@email.com',   '+254700000007', '78901234', TRUE, TRUE,  NOW()),
('KE008', 'Njeri Mwangi',     'njeri@email.com',    '+254700000008', '89012345', TRUE, TRUE,  NOW()),
('KE009', 'Barasa Simiyu',    'barasa@email.com',   '+254700000009', '90123456', TRUE, FALSE, NOW()),
('KE010', 'Amina Hassan',     'amina@email.com',    '+254700000010', '01234567', TRUE, TRUE,  NOW());

-- Seed 20 loans across various statuses
INSERT INTO loans (customer_number, requested_amount, approved_amount, score, scoring_token, exclusion, exclusion_reason, interest_rate, status, created_at, updated_at, completed_at) VALUES
-- KE001: 3 loans
('KE001', 5000.00,  5000.00,  720, 'tok-001', FALSE, NULL,                    12.0,  'COMPLETED',  NOW() - INTERVAL '90 days', NOW() - INTERVAL '30 days', NOW() - INTERVAL '30 days'),
('KE001', 10000.00, 10000.00, 780, 'tok-002', FALSE, NULL,                    8.0,   'APPROVED',   NOW() - INTERVAL '10 days', NOW() - INTERVAL '10 days', NULL),
('KE001', 15000.00, NULL,     NULL,'tok-003', NULL,  NULL,                    NULL,  'APPLIED',    NOW() - INTERVAL '1 day',   NOW() - INTERVAL '1 day',   NULL),

-- KE002: 2 loans
('KE002', 3000.00,  3000.00,  650, 'tok-004', FALSE, NULL,                    12.0,  'COMPLETED',  NOW() - INTERVAL '60 days', NOW() - INTERVAL '20 days', NOW() - INTERVAL '20 days'),
('KE002', 8000.00,  NULL,     350, 'tok-005', FALSE, NULL,                    NULL,  'REJECTED',   NOW() - INTERVAL '5 days',  NOW() - INTERVAL '5 days',  NULL),

-- KE003: 2 loans
('KE003', 2000.00,  2000.00,  550, 'tok-006', FALSE, NULL,                    18.0,  'COMPLETED',  NOW() - INTERVAL '120 days', NOW() - INTERVAL '60 days', NOW() - INTERVAL '60 days'),
('KE003', 7000.00,  7000.00,  680, 'tok-007', FALSE, NULL,                    12.0,  'PROCESSING', NOW() - INTERVAL '3 days',   NOW() - INTERVAL '3 days',  NULL),

-- KE005: 3 loans
('KE005', 1000.00,  1000.00,  480, 'tok-008', FALSE, NULL,                    25.0,  'COMPLETED',  NOW() - INTERVAL '200 days', NOW() - INTERVAL '150 days', NOW() - INTERVAL '150 days'),
('KE005', 4000.00,  4000.00,  600, 'tok-009', FALSE, NULL,                    18.0,  'COMPLETED',  NOW() - INTERVAL '100 days', NOW() - INTERVAL '50 days',  NOW() - INTERVAL '50 days'),
('KE005', 12000.00, NULL,     NULL,'tok-010', NULL,  NULL,                    NULL,  'SCORING',    NOW() - INTERVAL '2 days',   NOW() - INTERVAL '2 days',   NULL),

-- KE006: 2 loans
('KE006', 6000.00,  6000.00,  710, 'tok-011', FALSE, NULL,                    12.0,  'APPROVED',   NOW() - INTERVAL '7 days',   NOW() - INTERVAL '7 days',   NULL),
('KE006', 20000.00, NULL,     200, 'tok-012', TRUE,  'Customer on exclusion list', NULL, 'REJECTED', NOW() - INTERVAL '15 days', NOW() - INTERVAL '15 days', NULL),

-- KE007: 2 loans
('KE007', 3500.00,  3500.00,  590, 'tok-013', FALSE, NULL,                    18.0,  'COMPLETED',  NOW() - INTERVAL '80 days',  NOW() - INTERVAL '30 days',  NOW() - INTERVAL '30 days'),
('KE007', 9000.00,  NULL,     NULL,'tok-014', NULL,  NULL,                    NULL,  'FAILED',     NOW() - INTERVAL '4 days',   NOW() - INTERVAL '4 days',   NULL),

-- KE008: 2 loans
('KE008', 2500.00,  2500.00,  430, 'tok-015', FALSE, NULL,                    25.0,  'COMPLETED',  NOW() - INTERVAL '150 days', NOW() - INTERVAL '100 days', NOW() - INTERVAL '100 days'),
('KE008', 50000.00, 50000.00, 820, 'tok-016', FALSE, NULL,                    8.0,   'APPROVED',   NOW() - INTERVAL '2 days',   NOW() - INTERVAL '2 days',   NULL),

-- KE010: 2 loans
('KE010', 1500.00,  1500.00,  510, 'tok-017', FALSE, NULL,                    18.0,  'COMPLETED',  NOW() - INTERVAL '180 days', NOW() - INTERVAL '130 days', NOW() - INTERVAL '130 days'),
('KE010', 25000.00, NULL,     NULL,'tok-018', NULL,  NULL,                    NULL,  'CANCELLED',  NOW() - INTERVAL '20 days',  NOW() - INTERVAL '18 days',  NULL),

-- KE002: 1 more
('KE002', 5000.00,  5000.00,  670, 'tok-019', FALSE, NULL,                    12.0,  'PROCESSING', NOW() - INTERVAL '1 day',    NOW() - INTERVAL '1 day',    NULL),

-- KE010: 1 more
('KE010', 8000.00,  NULL,     NULL,'tok-020', NULL,  NULL,                    NULL,  'APPLIED',    NOW(),                        NOW(),                        NULL);
