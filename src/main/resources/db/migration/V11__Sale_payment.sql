-- Forma de pagamento de vendas e pedidos concluídos. Fica NULL nas vendas anteriores
-- (aparecem como "Não registado") e nos pedidos ainda por concluir.
ALTER TABLE SALE ADD COLUMN PAYMENT_METHOD VARCHAR(20) NULL,
    ADD COLUMN PAYMENT_REFERENCE VARCHAR(60) NULL,
    ADD COLUMN AMOUNT_RECEIVED DECIMAL(19,2) NULL,
    ADD COLUMN CHANGE_GIVEN DECIMAL(19,2) NULL;
