-- Configurações gerais editáveis pelo Administrador (por agora, os contactos de suporte).
CREATE TABLE APP_SETTING (
    SETTING_KEY VARCHAR(60) NOT NULL,
    SETTING_VALUE VARCHAR(255) NULL,
    UPDATED_BY VARCHAR(20) NULL,
    UPDATED_DATE TIMESTAMP NULL,
    PRIMARY KEY (SETTING_KEY)
);
