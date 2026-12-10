-- A reservation must refer to an order line that belongs to the same order and product.
-- The order_items primary key alone cannot enforce agreement across these three columns.
ALTER TABLE order_items
    ADD CONSTRAINT uq_order_items_id_order_product_quantity UNIQUE (id, order_id, product_id, quantity);

ALTER TABLE inventory_reservations
    ADD CONSTRAINT fk_inventory_reservation_order_item_identity
    FOREIGN KEY (order_item_id, order_id, product_id, quantity)
    REFERENCES order_items (id, order_id, product_id, quantity);
