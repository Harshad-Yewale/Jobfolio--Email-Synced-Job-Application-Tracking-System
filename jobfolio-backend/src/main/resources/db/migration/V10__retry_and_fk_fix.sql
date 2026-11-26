ALTER TABLE processed_gmail_messages ADD COLUMN retry_count INT NOT NULL DEFAULT 0;

ALTER TABLE processed_gmail_messages
DROP CONSTRAINT processed_gmail_messages_linked_application_id_fkey;

ALTER TABLE processed_gmail_messages
    ADD CONSTRAINT processed_gmail_messages_linked_application_id_fkey
        FOREIGN KEY (linked_application_id) REFERENCES applications(id) ON DELETE SET NULL;