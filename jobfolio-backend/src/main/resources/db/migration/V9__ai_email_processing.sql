ALTER TABLE processed_gmail_messages ADD COLUMN processing_status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED';
ALTER TABLE processed_gmail_messages ADD COLUMN detected_event_type VARCHAR(30);
ALTER TABLE processed_gmail_messages ADD COLUMN detected_company VARCHAR(200);
ALTER TABLE processed_gmail_messages ADD COLUMN detected_job_title VARCHAR(200);
ALTER TABLE processed_gmail_messages ADD COLUMN detected_status VARCHAR(30);
ALTER TABLE processed_gmail_messages ADD COLUMN confidence DOUBLE PRECISION;
ALTER TABLE processed_gmail_messages ADD COLUMN linked_application_id BIGINT REFERENCES applications(id);
ALTER TABLE processed_gmail_messages ADD COLUMN email_subject VARCHAR(500);
ALTER TABLE processed_gmail_messages ADD COLUMN resolved_at TIMESTAMP;