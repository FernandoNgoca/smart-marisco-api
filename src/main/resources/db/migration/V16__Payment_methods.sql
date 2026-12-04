-- Formas de pagamento geridas pelo Gerente. SALE.PAYMENT_METHOD guarda o CODE, que nunca muda depois de criado;
-- desativar uma forma tira-a da venda mas mantém os relatórios antigos.
CREATE TABLE `PAYMENT_METHOD` (
    `ID` BIGINT NOT NULL AUTO_INCREMENT,
    `STATUS` INT NOT NULL DEFAULT 1,
    `CREATED_BY` VARCHAR(20) DEFAULT 'system',
    `UPDATED_BY` VARCHAR(20) DEFAULT 'system',
    `CREATED_DATE` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `UPDATED_DATE` TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `CODE` VARCHAR(20) NOT NULL,
    `NAME` VARCHAR(60) NOT NULL,
    `REQUIRES_CHANGE` BOOLEAN NOT NULL DEFAULT FALSE,
    `REFERENCE_MODE` VARCHAR(10) NOT NULL DEFAULT 'OPTIONAL',
    `SORT_ORDER` INT NOT NULL DEFAULT 0,
    PRIMARY KEY (`ID`),
    UNIQUE KEY `UK_PAYMENT_METHOD_CODE` (`CODE`),
    UNIQUE KEY `UK_PAYMENT_METHOD_NAME` (`NAME`)
);
-- As cinco formas que existiam no código, com os mesmos códigos, para as vendas já registadas continuarem certas.
INSERT INTO `PAYMENT_METHOD` (`CODE`, `NAME`, `REQUIRES_CHANGE`, `REFERENCE_MODE`, `SORT_ORDER`) VALUES
    ('CASH', 'Numerário', TRUE, 'NONE', 1),
    ('MPESA', 'M-Pesa', FALSE, 'OPTIONAL', 2),
    ('EMOLA', 'e-Mola', FALSE, 'OPTIONAL', 3),
    ('CARD', 'Cartão / POS', FALSE, 'OPTIONAL', 4),
    ('TRANSFER', 'Transferência', FALSE, 'OPTIONAL', 5);
