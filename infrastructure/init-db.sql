-- Initialize multiple databases for NanoLend services
-- loan_db is created by default (POSTGRES_DB), create the others

CREATE DATABASE scoring_db;
CREATE DATABASE analytics_db;

-- Grant privileges
GRANT ALL PRIVILEGES ON DATABASE loan_db TO nanolend;
GRANT ALL PRIVILEGES ON DATABASE scoring_db TO nanolend;
GRANT ALL PRIVILEGES ON DATABASE analytics_db TO nanolend;
