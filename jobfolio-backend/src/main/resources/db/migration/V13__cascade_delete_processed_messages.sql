ALTER TABLE processed_gmail_messages
DROP CONSTRAINT processed_gmail_messages_email_connection_id_fkey;

ALTER TABLE processed_gmail_messages
    ADD CONSTRAINT processed_gmail_messages_email_connection_id_fkey
        FOREIGN KEY (email_connection_id) REFERENCES email_connections(id) ON DELETE CASCADE;