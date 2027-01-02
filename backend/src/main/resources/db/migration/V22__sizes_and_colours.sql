-- A product that comes in sizes or colours, like a shoe. Every size and colour is still its own item, with its own
-- stock, price and history, so sales, refunds and reports work exactly as before. The product only groups them.
CREATE TABLE products (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID        NOT NULL,
    name        VARCHAR(60) NOT NULL,
    request_id  UUID        NOT NULL,      -- saving the same form twice makes one product
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_products_business FOREIGN KEY (business_id) REFERENCES businesses (id),
    CONSTRAINT uq_products_id_business UNIQUE (id, business_id),
    CONSTRAINT uq_products_request UNIQUE (business_id, request_id)
);
CREATE UNIQUE INDEX uq_products_business_name ON products (business_id, lower(name));

ALTER TABLE items ADD COLUMN product_id UUID;
ALTER TABLE items ADD COLUMN size VARCHAR(20);
ALTER TABLE items ADD COLUMN colour VARCHAR(30);
ALTER TABLE items ADD CONSTRAINT fk_items_product FOREIGN KEY (product_id, business_id) REFERENCES products (id, business_id);
-- a size or a colour only means something within a product, and inside one there is at least one of them
ALTER TABLE items ADD CONSTRAINT ck_items_variant CHECK ((product_id IS NOT NULL) = (size IS NOT NULL OR colour IS NOT NULL));
CREATE UNIQUE INDEX uq_items_variant ON items (product_id, lower(COALESCE(size, '')), lower(COALESCE(colour, '')))
    WHERE product_id IS NOT NULL;
