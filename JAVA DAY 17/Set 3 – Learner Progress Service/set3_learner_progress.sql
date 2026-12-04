CREATE DATABASE IF NOT EXISTS day17_learner_db;
USE day17_learner_db;

DROP TABLE IF EXISTS learners;
DROP VIEW IF EXISTS vw_learner_progress;

CREATE TABLE learners (
    learner_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    course_code VARCHAR(40) NOT NULL,
    completion_pct INT NOT NULL DEFAULT 0 CHECK (completion_pct BETWEEN 0 AND 100),
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE OR REPLACE VIEW vw_learner_progress AS
SELECT
    learner_id,
    full_name,
    course_code,
    completion_pct,
    updated_at
FROM learners;

-- Seed 500 learners for batch update and concurrent loading tests
DELIMITER //
CREATE PROCEDURE seed_learners(IN p_count INT)
BEGIN
    DECLARE i INT DEFAULT 1;
    WHILE i <= p_count DO
        INSERT INTO learners (full_name, course_code, completion_pct)
        VALUES (
            CONCAT('Learner ', i),
            IF(i % 2 = 0, 'JAVA-FS-2026', 'CLOUD-DE-2026'),
            (i * 7) % 101
        );
        SET i = i + 1;
    END WHILE;
END //
DELIMITER ;

CALL seed_learners(500);
DROP PROCEDURE IF EXISTS seed_learners;
