-- Denormalized loan summary combining loan + customer + score data
CREATE TABLE IF NOT EXISTS loan_summary_view (
    loan_id BIGINT PRIMARY KEY,
    customer_number VARCHAR(50) NOT NULL,
    customer_name VARCHAR(255),
    amount DECIMAL(12,2),
    approved_amount DECIMAL(12,2),
    score INTEGER,
    interest_rate DOUBLE PRECISION,
    total_repaid DECIMAL(12,2) DEFAULT 0,
    due_date TIMESTAMP,
    status VARCHAR(50),
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    completed_at TIMESTAMP,
    parent_loan_id BIGINT,
    loan_type VARCHAR(20) DEFAULT 'STANDARD'
);
CREATE INDEX IF NOT EXISTS idx_loan_summary_customer ON loan_summary_view(customer_number);
CREATE INDEX IF NOT EXISTS idx_loan_summary_status ON loan_summary_view(status);

-- Aggregated daily statistics
CREATE TABLE IF NOT EXISTS daily_stats (
    stat_date DATE NOT NULL,
    market VARCHAR(50) DEFAULT 'KE',
    total_loans INTEGER DEFAULT 0,
    approved_loans INTEGER DEFAULT 0,
    rejected_loans INTEGER DEFAULT 0,
    total_amount DECIMAL(15,2) DEFAULT 0,
    avg_score DOUBLE PRECISION DEFAULT 0,
    approval_rate DOUBLE PRECISION DEFAULT 0,
    PRIMARY KEY (stat_date, market)
);

-- Full customer 360 view
CREATE TABLE IF NOT EXISTS customer_360 (
    customer_number VARCHAR(50) PRIMARY KEY,
    customer_name VARCHAR(255),
    total_loans INTEGER DEFAULT 0,
    active_loans INTEGER DEFAULT 0,
    total_borrowed DECIMAL(15,2) DEFAULT 0,
    total_repaid DECIMAL(15,2) DEFAULT 0,
    avg_score DOUBLE PRECISION,
    last_loan_date TIMESTAMP,
    last_score INTEGER,
    credit_evolution JSONB DEFAULT '[]'
);

-- Append-only event history for loan timelines
CREATE TABLE IF NOT EXISTS loan_events (
    id BIGSERIAL PRIMARY KEY,
    loan_id BIGINT NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    detail TEXT,
    amount DECIMAL(12,2),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_loan_events_loan_id ON loan_events(loan_id);

-- Seed demo data (only if tables are empty)
INSERT INTO loan_summary_view (loan_id, customer_number, customer_name, amount, score, interest_rate, status, created_at)
SELECT * FROM (VALUES
    (1::BIGINT, 'KE001', 'Wanjiku Kamau', 5000.00::DECIMAL(12,2), 720, 12.0::DOUBLE PRECISION, 'APPROVED', NOW() - INTERVAL '30 days'),
    (2, 'KE001', 'Wanjiku Kamau', 3000.00, 720, 12.0, 'COMPLETED', NOW() - INTERVAL '60 days'),
    (3, 'KE002', 'Odhiambo Otieno', 10000.00, 650, 18.0, 'APPROVED', NOW() - INTERVAL '15 days'),
    (4, 'KE003', 'Akinyi Nyong''o', 2000.00, 550, 18.0, 'REJECTED', NOW() - INTERVAL '10 days'),
    (5, 'KE005', 'Nafula Wekesa', 15000.00, 780, 8.0, 'APPROVED', NOW() - INTERVAL '5 days'),
    (6, 'KE006', 'Mutua Kilonzo', 8000.00, 690, 12.0, 'PROCESSING', NOW() - INTERVAL '1 day'),
    (7, 'KE007', 'Chebet Rono', 4000.00, 420, 25.0, 'REJECTED', NOW() - INTERVAL '20 days'),
    (8, 'KE008', 'Njeri Mwangi', 25000.00, 810, 8.0, 'COMPLETED', NOW() - INTERVAL '45 days'),
    (9, 'KE002', 'Odhiambo Otieno', 7000.00, 670, 12.0, 'COMPLETED', NOW() - INTERVAL '90 days'),
    (10, 'KE010', 'Amina Hassan', 12000.00, 740, 12.0, 'APPROVED', NOW() - INTERVAL '3 days')
) AS seed(loan_id, customer_number, customer_name, amount, score, interest_rate, status, created_at)
WHERE NOT EXISTS (SELECT 1 FROM loan_summary_view LIMIT 1);

INSERT INTO daily_stats (stat_date, market, total_loans, approved_loans, rejected_loans, total_amount, avg_score, approval_rate)
SELECT * FROM (VALUES
    (CURRENT_DATE, 'KE', 10, 6, 2, 91000.00::DECIMAL(15,2), 680.0::DOUBLE PRECISION, 0.60::DOUBLE PRECISION),
    (CURRENT_DATE - 1, 'KE', 8, 5, 2, 72000.00, 670.0, 0.625),
    (CURRENT_DATE - 2, 'KE', 12, 8, 3, 105000.00, 700.0, 0.667),
    (CURRENT_DATE - 3, 'KE', 6, 4, 1, 45000.00, 710.0, 0.667),
    (CURRENT_DATE - 4, 'KE', 9, 6, 2, 80000.00, 690.0, 0.667),
    (CURRENT_DATE - 5, 'KE', 11, 7, 3, 95000.00, 685.0, 0.636),
    (CURRENT_DATE - 6, 'KE', 7, 5, 1, 60000.00, 720.0, 0.714)
) AS seed(stat_date, market, total_loans, approved_loans, rejected_loans, total_amount, avg_score, approval_rate)
WHERE NOT EXISTS (SELECT 1 FROM daily_stats LIMIT 1);

INSERT INTO customer_360 (customer_number, customer_name, total_loans, active_loans, total_borrowed, total_repaid, avg_score, last_loan_date, last_score)
SELECT * FROM (VALUES
    ('KE001', 'Wanjiku Kamau', 2, 1, 8000.00::DECIMAL(15,2), 3000.00::DECIMAL(15,2), 720.0::DOUBLE PRECISION, NOW() - INTERVAL '30 days', 720),
    ('KE002', 'Odhiambo Otieno', 2, 1, 17000.00, 7000.00, 660.0, NOW() - INTERVAL '15 days', 650),
    ('KE003', 'Akinyi Nyong''o', 1, 0, 0.00, 0.00, 550.0, NOW() - INTERVAL '10 days', 550),
    ('KE005', 'Nafula Wekesa', 1, 1, 15000.00, 0.00, 780.0, NOW() - INTERVAL '5 days', 780),
    ('KE006', 'Mutua Kilonzo', 1, 1, 8000.00, 0.00, 690.0, NOW() - INTERVAL '1 day', 690),
    ('KE008', 'Njeri Mwangi', 1, 0, 25000.00, 25000.00, 810.0, NOW() - INTERVAL '45 days', 810),
    ('KE010', 'Amina Hassan', 1, 1, 12000.00, 0.00, 740.0, NOW() - INTERVAL '3 days', 740)
) AS seed(customer_number, customer_name, total_loans, active_loans, total_borrowed, total_repaid, avg_score, last_loan_date, last_score)
WHERE NOT EXISTS (SELECT 1 FROM customer_360 LIMIT 1);
