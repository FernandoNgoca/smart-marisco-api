-- Dados da empresa para recibos, relatórios e ecrãs (uma só linha, ID 1). LOGO é PNG em data URL;
-- vazio usa o logótipo original da aplicação.
CREATE TABLE COMPANY_PROFILE (
    ID BIGINT NOT NULL,
    NAME VARCHAR(120) NOT NULL,
    NUIT VARCHAR(9) NULL,
    ADDRESS VARCHAR(200) NULL,
    PHONE VARCHAR(30) NULL,
    EMAIL VARCHAR(120) NULL,
    RECEIPT_FOOTER VARCHAR(200) NULL,
    LOGO MEDIUMTEXT NULL,
    UPDATED_BY VARCHAR(20) NULL,
    UPDATED_DATE TIMESTAMP NULL,
    PRIMARY KEY (ID)
);
INSERT INTO COMPANY_PROFILE (ID, NAME, RECEIPT_FOOTER) VALUES (1, 'Mariscos do Índico', 'Obrigado pela preferência.');
