CREATE TABLE IF NOT EXISTS scoring_history (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  token VARCHAR(255) UNIQUE NOT NULL,
  customer_number VARCHAR(50) NOT NULL,
  score INTEGER NOT NULL,
  limit_amount DECIMAL(12,2),
  exclusion BOOLEAN DEFAULT FALSE,
  exclusion_reason VARCHAR(255),
  factors JSONB,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_scoring_token ON scoring_history(token);
CREATE INDEX IF NOT EXISTS idx_scoring_customer ON scoring_history(customer_number);
