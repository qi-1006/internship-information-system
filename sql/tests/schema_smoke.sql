-- Run only against a fresh disposable test schema after internship_system.sql.
-- Use the mysql CLI without --force. Fixtures roll back, AUTO_INCREMENT counters advance.
SET NAMES utf8mb4;
DELIMITER //
CREATE PROCEDURE test_internship_schema()
BEGIN
    DECLARE owner_uid, student_uid, admin_uid, company_id, cat_id, posting_id, app_id BIGINT;
    DECLARE caught BOOLEAN DEFAULT FALSE;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    START TRANSACTION;
    INSERT INTO sys_user (username, password_hash, role)
    VALUES ('fixture-owner', 'not-a-login-hash', 'ENTERPRISE');
    SET owner_uid = LAST_INSERT_ID();
    INSERT INTO sys_user (username, password_hash) VALUES ('fixture-student', 'not-a-login-hash');
    SET student_uid = LAST_INSERT_ID();
    INSERT INTO sys_user (username, password_hash, role)
    VALUES ('fixture-admin', 'not-a-login-hash', 'ADMIN');
    SET admin_uid = LAST_INSERT_ID();
    INSERT INTO enterprise_profile (user_id, company_name) VALUES (owner_uid, '示例科技');
    SET company_id = LAST_INSERT_ID();
    INSERT INTO job_category (name) VALUES ('软件开发');
    SET cat_id = LAST_INSERT_ID();
    INSERT INTO internship_job (enterprise_id, title) VALUES (company_id, 'Java 开发实习生');
    SET posting_id = LAST_INSERT_ID();

    SET caught = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR 3819 SET caught = TRUE;
        UPDATE internship_job SET status = 'PENDING' WHERE id = posting_id;
    END;
    IF NOT caught THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Incomplete submission accepted';
    END IF;

    SET caught = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR 3819 SET caught = TRUE;
        UPDATE internship_job SET salary_min = 220, salary_max = 160 WHERE id = posting_id;
    END;
    IF NOT caught THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Reversed salary range accepted';
    END IF;

    SET caught = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR 3819 SET caught = TRUE;
        UPDATE internship_job SET salary_min = 180 WHERE id = posting_id;
    END;
    IF NOT caught THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'One-sided salary range accepted';
    END IF;

    SET caught = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR 3819 SET caught = TRUE;
        UPDATE internship_job SET status = 'REJECTED', audit_comment = '  ' WHERE id = posting_id;
    END;
    IF NOT caught THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Blank rejection reason accepted';
    END IF;

    SET caught = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR 1452 SET caught = TRUE;
        INSERT INTO job_favorite (student_id, job_id) VALUES (student_uid, -1);
    END;
    IF NOT caught THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Orphan favorite accepted';
    END IF;

    UPDATE internship_job SET category_id = cat_id, city = '洛阳', salary_min = 150, salary_max = 200,
        description = '参与接口开发', requirements = '熟悉 Java', deadline = CURRENT_DATE + INTERVAL 7 DAY,
        status = 'PENDING', version = version + 1
    WHERE id = posting_id AND status = 'DRAFT';

    SET caught = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR 3819 SET caught = TRUE;
        UPDATE internship_job SET status = 'PUBLISHED' WHERE id = posting_id;
    END;
    IF NOT caught THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Missing publication time accepted';
    END IF;

    UPDATE internship_job SET status = 'PUBLISHED', published_at = CURRENT_TIMESTAMP(3), version = version + 1
    WHERE id = posting_id AND status = 'PENDING' AND version = 1;
    IF ROW_COUNT() <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Expected one successful approval';
    END IF;
    INSERT INTO operation_log (actor_id, action, target_type, target_id, from_status, to_status)
    VALUES (admin_uid, 'APPROVE', 'JOB', posting_id, 'PENDING', 'PUBLISHED');

    UPDATE internship_job SET status = 'REJECTED', audit_comment = 'stale', version = version + 1
    WHERE id = posting_id AND status = 'PENDING' AND version = 1;
    IF ROW_COUNT() <> 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Stale approval overwrote publication';
    END IF;

    SET caught = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR 3819 SET caught = TRUE;
        UPDATE internship_job SET is_deleted = 1 WHERE id = posting_id;
    END;
    IF NOT caught THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Published job could be deleted';
    END IF;

    INSERT INTO job_favorite (student_id, job_id) VALUES (student_uid, posting_id);

    SET caught = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR 1062 SET caught = TRUE;
        INSERT INTO job_favorite (student_id, job_id) VALUES (student_uid, posting_id);
    END;
    IF NOT caught THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Duplicate favorite accepted';
    END IF;

    DELETE FROM job_favorite WHERE student_id = student_uid AND job_id = posting_id;
    INSERT INTO job_favorite (student_id, job_id) VALUES (student_uid, posting_id);

    INSERT INTO job_application (job_id, student_id, contact_phone, self_introduction)
        VALUES (posting_id, student_uid, '00000000000', '熟悉 Java 与 SQL');
    SET app_id = LAST_INSERT_ID();

    SET caught = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR 1062 SET caught = TRUE;
        INSERT INTO job_application (job_id, student_id, contact_phone, self_introduction)
        VALUES (posting_id, student_uid, '00000000000', '熟悉 Java 与 SQL');
    END;
    IF NOT caught THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Duplicate application accepted';
    END IF;

    UPDATE job_application SET status = 'WITHDRAWN', version = version + 1
    WHERE id = app_id AND student_id = student_uid AND status = 'PENDING' AND version = 0;
    UPDATE job_application SET status = 'PENDING', submitted_at = CURRENT_TIMESTAMP(3), version = version + 1
    WHERE id = app_id AND student_id = student_uid AND status = 'WITHDRAWN' AND version = 1;
    IF ROW_COUNT() <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Withdrawal and resubmission failed';
    END IF;

    UPDATE job_application a
    JOIN internship_job j ON j.id = a.job_id
    JOIN enterprise_profile e ON e.id = j.enterprise_id
    SET a.status = 'REVIEWING', a.version = a.version + 1
    WHERE a.id = app_id AND e.user_id = owner_uid AND a.status = 'PENDING' AND a.version = 2;
    IF ROW_COUNT() <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Enterprise could not review its own application';
    END IF;

    ROLLBACK;
    SELECT 'PASS - schema checks and workflow examples' AS result;
END//
DELIMITER ;
CALL test_internship_schema();
DROP PROCEDURE test_internship_schema;
