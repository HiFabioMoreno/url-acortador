ALTER TABLE url DROP CONSTRAINT IF EXISTS fk_url_usuario;

ALTER TABLE url
    ADD CONSTRAINT fk_url_usuario
    FOREIGN KEY (usuario_id) REFERENCES usuario (id)
    ON DELETE CASCADE;
