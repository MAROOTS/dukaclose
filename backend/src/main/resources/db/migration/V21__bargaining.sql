-- Bargaining. An item with a lowest price can be sold for less than its normal price, down to that lowest price.
-- No lowest price means the price is fixed, which is how every item starts.
ALTER TABLE shop_inventory ADD COLUMN lowest_price_minor BIGINT;
ALTER TABLE shop_inventory ADD CONSTRAINT ck_si_lowest_price CHECK (
    lowest_price_minor IS NULL
        OR (price_minor IS NOT NULL AND lowest_price_minor > 0 AND lowest_price_minor < price_minor));

-- What was given away on a sale line, fixed when it was sold. list_price_minor is the normal price of that moment,
-- and is empty when the line was sold at it. Lines from before this change were all sold at the normal price.
ALTER TABLE sale_lines ADD COLUMN list_price_minor BIGINT;
ALTER TABLE sale_lines ADD COLUMN discount_minor BIGINT NOT NULL DEFAULT 0;
ALTER TABLE sale_lines ADD CONSTRAINT ck_sl_discount CHECK (
    (list_price_minor IS NULL AND discount_minor = 0)
        OR (list_price_minor IS NOT NULL AND list_price_minor > unit_price_minor AND discount_minor > 0));
