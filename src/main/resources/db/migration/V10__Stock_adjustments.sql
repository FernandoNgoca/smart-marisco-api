-- Motivo dos ajustes manuais (quebras, perdas, consumo interno, acertos de contagem).
-- Fica NULL para entradas, vendas e pedidos.
ALTER TABLE STOCK_MOVEMENT ADD COLUMN REASON VARCHAR(30) NULL;
