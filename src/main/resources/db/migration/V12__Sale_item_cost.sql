-- Preço de compra do produto no momento da venda, para calcular a margem.
-- Fica NULL nas vendas anteriores: o custo dessa altura não se consegue reconstruir.
ALTER TABLE SALE_ITEM ADD COLUMN UNIT_COST DECIMAL(19,2) NULL;
