CREATE TABLE documents (
    id            CHAR(36)     NOT NULL,
    user_id       CHAR(36)     NOT NULL,
    filename      VARCHAR(255) NOT NULL,
    content_type  VARCHAR(100) NOT NULL,
    size_bytes    BIGINT       NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    chunk_count   INT,
    error_message VARCHAR(500),
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    CONSTRAINT pk_documents PRIMARY KEY (id),
    CONSTRAINT fk_documents_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX ix_documents_user_created ON documents (user_id, created_at);
CREATE INDEX ix_documents_status ON documents (status);
