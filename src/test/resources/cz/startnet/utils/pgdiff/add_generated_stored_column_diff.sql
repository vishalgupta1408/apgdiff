ALTER TABLE products
	ADD COLUMN IF NOT EXISTS price_with_tax numeric GENERATED ALWAYS AS (price * (1 + tax_rate)) STORED NOT NULL;
