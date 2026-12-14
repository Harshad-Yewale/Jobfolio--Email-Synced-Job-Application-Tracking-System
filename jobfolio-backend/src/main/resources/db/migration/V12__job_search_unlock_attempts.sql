ALTER TABLE users ADD COLUMN job_search_failed_attempts INT NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN job_search_locked_until TIMESTAMP;