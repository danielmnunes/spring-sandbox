CREATE TABLE IF NOT EXISTS account_projection (
    account_id UUID PRIMARY KEY,
    owner VARCHAR(120) NOT NULL,
    balance NUMERIC(19, 2) NOT NULL,
    revision BIGINT NOT NULL
);
CREATE TABLE IF NOT EXISTS projection_checkpoint (
    name VARCHAR(64) PRIMARY KEY,
    commit_position BIGINT NOT NULL,
    prepare_position BIGINT NOT NULL
);
INSERT INTO projection_checkpoint (name, commit_position, prepare_position)
SELECT 'accounts', -1, -1
WHERE NOT EXISTS (SELECT 1 FROM projection_checkpoint WHERE name = 'accounts');
