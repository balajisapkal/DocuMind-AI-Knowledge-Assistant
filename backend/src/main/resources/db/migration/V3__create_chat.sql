CREATE TABLE conversations (
    id          CHAR(36)     NOT NULL,
    user_id     CHAR(36)     NOT NULL,
    document_id CHAR(36),
    title       VARCHAR(100) NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    CONSTRAINT pk_conversations PRIMARY KEY (id),
    CONSTRAINT fk_conversations_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_conversations_document FOREIGN KEY (document_id) REFERENCES documents (id) ON DELETE SET NULL
);

CREATE INDEX ix_conversations_user_updated ON conversations (user_id, updated_at);

-- seq gives messages a reliable order, because a question and its answer are saved together.
CREATE TABLE messages (
    id              CHAR(36)    NOT NULL,
    seq             BIGINT      NOT NULL AUTO_INCREMENT,
    conversation_id CHAR(36)    NOT NULL,
    role            VARCHAR(20) NOT NULL,
    content         TEXT        NOT NULL,
    grounded        BOOLEAN,
    blocked         BOOLEAN     NOT NULL,
    block_reason    VARCHAR(50),
    created_at      DATETIME(6) NOT NULL,
    CONSTRAINT pk_messages PRIMARY KEY (id),
    CONSTRAINT uk_messages_seq UNIQUE (seq),
    CONSTRAINT fk_messages_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id)
);

-- document_name is kept, so that old answers still name their source after a document is deleted.
CREATE TABLE message_sources (
    id            CHAR(36)     NOT NULL,
    message_id    CHAR(36)     NOT NULL,
    document_id   CHAR(36),
    document_name VARCHAR(255) NOT NULL,
    page          INT,
    chunk_index   INT,
    score         DOUBLE       NOT NULL,
    CONSTRAINT pk_message_sources PRIMARY KEY (id),
    CONSTRAINT fk_message_sources_message FOREIGN KEY (message_id) REFERENCES messages (id),
    CONSTRAINT fk_message_sources_document FOREIGN KEY (document_id) REFERENCES documents (id) ON DELETE SET NULL
);
