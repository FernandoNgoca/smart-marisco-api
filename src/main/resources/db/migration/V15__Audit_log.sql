-- Registo de atividade das ações críticas (cancelar/concluir pedidos, preços, desativações, permissões, ajustes).
-- Só se acrescentam linhas: não há endpoint para editar nem apagar.
CREATE TABLE AUDIT_LOG (
    ID BIGINT NOT NULL AUTO_INCREMENT,
    CREATED_DATE TIMESTAMP NOT NULL,
    USERNAME VARCHAR(20) NULL,
    ACTION VARCHAR(40) NOT NULL,
    ENTITY_TYPE VARCHAR(30) NOT NULL,
    ENTITY_ID BIGINT NULL,
    SUMMARY VARCHAR(255) NOT NULL,
    PRIMARY KEY (ID)
);
CREATE INDEX IDX_AUDIT_LOG_DATE ON AUDIT_LOG (CREATED_DATE);
CREATE INDEX IDX_AUDIT_LOG_ENTITY ON AUDIT_LOG (ENTITY_TYPE, ENTITY_ID);
