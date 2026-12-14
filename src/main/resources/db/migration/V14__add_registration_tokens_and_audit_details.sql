ALTER TABLE usuario
    ADD COLUMN IF NOT EXISTS email_verificado_em TIMESTAMP,
    ALTER COLUMN status TYPE VARCHAR(40);

ALTER TABLE auditorias
    ALTER COLUMN usuario_email DROP NOT NULL,
    ADD COLUMN IF NOT EXISTS actor_id BIGINT,
    ADD COLUMN IF NOT EXISTS target_user_id BIGINT,
    ADD COLUMN IF NOT EXISTS recurso_afetado VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS filtros_utilizados VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS ip VARCHAR(64),
    ADD COLUMN IF NOT EXISTS user_agent VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS versao_termo VARCHAR(50),
    ADD COLUMN IF NOT EXISTS usuario_anonimizado BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE auditorias a
SET actor_id = u.id
FROM usuario u
WHERE a.usuario_email_hash = u.email_hash
  AND a.actor_id IS NULL;

ALTER TABLE auditorias
    ADD CONSTRAINT fk_auditorias_actor
        FOREIGN KEY (actor_id) REFERENCES usuario(id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_auditorias_target
        FOREIGN KEY (target_user_id) REFERENCES usuario(id) ON DELETE SET NULL;

CREATE INDEX idx_auditorias_actor ON auditorias(actor_id);
CREATE INDEX idx_auditorias_target ON auditorias(target_user_id);

CREATE TABLE tokens_verificacao (
    id BIGSERIAL PRIMARY KEY,
    jti UUID NOT NULL UNIQUE,
    token_hash VARCHAR(64) UNIQUE,
    finalidade VARCHAR(30) NOT NULL,
    usuario_id BIGINT REFERENCES usuario(id) ON DELETE CASCADE,
    expires_at TIMESTAMP NOT NULL,
    consumed_at TIMESTAMP
);

CREATE INDEX idx_tokens_verificacao_expiracao ON tokens_verificacao(expires_at);
CREATE INDEX idx_tokens_verificacao_usuario ON tokens_verificacao(usuario_id);
