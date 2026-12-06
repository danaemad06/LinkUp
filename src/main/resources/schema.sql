CREATE TABLE IF NOT EXISTS messages (

    message_id TEXT PRIMARY KEY,

    sender_id TEXT NOT NULL,

    receiver_id TEXT NOT NULL,

    content TEXT NOT NULL,

    timestamp INTEGER NOT NULL,

    status TEXT NOT NULL CHECK (
        status IN ('PENDING', 'SENT', 'DELIVERED', 'READ')
    )

);

CREATE INDEX IF NOT EXISTS idx_messages_receiver
ON messages(receiver_id);

CREATE INDEX IF NOT EXISTS idx_messages_status
ON messages(status);