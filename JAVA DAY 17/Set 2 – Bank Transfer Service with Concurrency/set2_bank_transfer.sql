CREATE DATABASE IF NOT EXISTS day17_bank_db;
USE day17_bank_db;

DROP TABLE IF EXISTS accounts;
DROP PROCEDURE IF EXISTS sp_transfer_funds;

CREATE TABLE accounts (
    account_id BIGINT PRIMARY KEY,
    holder_name VARCHAR(120) NOT NULL,
    balance DECIMAL(14, 2) NOT NULL CHECK (balance >= 0)
);

DELIMITER //
CREATE PROCEDURE sp_transfer_funds(
    IN p_from_id BIGINT,
    IN p_to_id BIGINT,
    IN p_amount DECIMAL(14, 2)
)
BEGIN
    DECLARE v_from_bal DECIMAL(14, 2);

    IF p_amount IS NULL OR p_amount <= 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'INVALID_AMOUNT';
    END IF;

    IF p_from_id = p_to_id THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'SAME_ACCOUNT_TRANSFER';
    END IF;

    SELECT balance INTO v_from_bal
    FROM accounts
    WHERE account_id = p_from_id
    FOR UPDATE;

    IF v_from_bal IS NULL OR v_from_bal < p_amount THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'INSUFFICIENT_FUNDS';
    END IF;

    UPDATE accounts
    SET balance = balance - p_amount
    WHERE account_id = p_from_id;

    UPDATE accounts
    SET balance = balance + p_amount
    WHERE account_id = p_to_id;
END //
DELIMITER ;

INSERT INTO accounts (account_id, holder_name, balance) VALUES
    (1001, 'Arjun Menon', 25000.00),
    (1002, 'Divya Sundaram', 12000.00),
    (1003, 'Harish Babu', 500.00);
