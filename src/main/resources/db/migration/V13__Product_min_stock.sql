-- Stock mínimo de alerta por produto, na unidade do produto. NULL usa o valor por omissão (5).
ALTER TABLE PRODUCT ADD COLUMN MIN_STOCK DECIMAL(10,3) NULL;
