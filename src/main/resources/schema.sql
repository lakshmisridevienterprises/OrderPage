ALTER TABLE IF EXISTS product ADD COLUMN IF NOT EXISTS stock_quantity numeric(19,3);
ALTER TABLE IF EXISTS product ALTER COLUMN stock_quantity TYPE numeric(19,3);
ALTER TABLE IF EXISTS order_line ALTER COLUMN quantity TYPE numeric(19,3);
ALTER TABLE IF EXISTS stock_movement ALTER COLUMN quantity TYPE numeric(19,3);
