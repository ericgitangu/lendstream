-- H2-compatible schema for tests (no JSONB, use CLOB instead)

CREATE TABLE IF NOT EXISTS loan_summary_view (
    loan_id BIGINT PRIMARY KEY,
    customer_number VARCHAR(50) NOT NULL,
    customer_name VARCHAR(255),
    amount DECIMAL(12,2),
    score INTEGER,
    interest_rate DOUBLE PRECISION,
    status VARCHAR(50),
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    completed_at TIMESTAMP
);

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
    credit_evolution CLOB DEFAULT '[]'
);
