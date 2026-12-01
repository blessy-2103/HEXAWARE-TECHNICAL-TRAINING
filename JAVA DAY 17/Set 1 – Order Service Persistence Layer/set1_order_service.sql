CREATE DATABASE IF NOT EXISTS day17_order_db;
USE day17_order_db;

DROP TABLE IF EXISTS orders;
DROP TABLE IF EXISTS products;
DROP VIEW IF EXISTS vw_order_summary;
DROP PROCEDURE IF EXISTS sp_place_order;

CREATE TABLE products (
    product_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    stock_qty INT NOT NULL CHECK (stock_qty >= 0),
    price DECIMAL(10, 2) NOT NULL
);

CREATE TABLE orders (
    order_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_name VARCHAR(120) NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INT NOT NULL CHECK (quantity > 0),
    status VARCHAR(30) NOT NULL DEFAULT 'CREATED',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_orders_product FOREIGN KEY (product_id) REFERENCES products(product_id)
);

CREATE OR REPLACE VIEW vw_order_summary AS
SELECT
    o.order_id,
    o.customer_name,
    p.name AS product_name,
    o.quantity,
    p.price,
    (o.quantity * p.price) AS total_amount,
    o.status
FROM orders o
JOIN products p ON o.product_id = p.product_id;

DELIMITER //
CREATE PROCEDURE sp_place_order(
    IN p_customer_name VARCHAR(120),
    IN p_product_id BIGINT,
    IN p_quantity INT,
    OUT p_order_id BIGINT,
    OUT p_status_msg VARCHAR(255)
)
BEGIN
    DECLARE v_stock INT;

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        SET p_order_id = NULL;
        SET p_status_msg = 'FAILED_SQL_ERROR';
    END;

    START TRANSACTION;
    SELECT stock_qty INTO v_stock
    FROM products
    WHERE product_id = p_product_id
    FOR UPDATE;

    IF v_stock IS NULL OR v_stock < p_quantity THEN
        ROLLBACK;
        SET p_order_id = NULL;
        SET p_status_msg = 'INSUFFICIENT_STOCK';
    ELSE
        UPDATE products
        SET stock_qty = stock_qty - p_quantity
        WHERE product_id = p_product_id;

        INSERT INTO orders (customer_name, product_id, quantity, status)
        VALUES (p_customer_name, p_product_id, p_quantity, 'CONFIRMED');

        SET p_order_id = LAST_INSERT_ID();
        SET p_status_msg = 'SUCCESS';
        COMMIT;
    END IF;
END //
DELIMITER ;

-- Seed data
INSERT INTO products (name, stock_qty, price) VALUES
    ('Mechanical Keyboard', 15, 3499.00),
    ('USB-C Hub', 5, 1799.00);

INSERT INTO orders (customer_name, product_id, quantity, status) VALUES
    ('Ananya Nair', 1, 1, 'CONFIRMED'),
    ('Rohan Kulkarni', 2, 1, 'PENDING');
