SET @add_bug_type = (
    SELECT IF(
        EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE()
              AND table_name = 'tb_bug_info'
              AND column_name = 'bug_type'
        ),
        'SELECT 1',
        'ALTER TABLE tb_bug_info ADD COLUMN bug_type VARCHAR(64) NULL'
    )
);
PREPARE stmt FROM @add_bug_type;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @add_bug_environment = (
    SELECT IF(
        EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE()
              AND table_name = 'tb_bug_info'
              AND column_name = 'environment_name'
        ),
        'SELECT 1',
        'ALTER TABLE tb_bug_info ADD COLUMN environment_name VARCHAR(128) NULL'
    )
);
PREPARE stmt FROM @add_bug_environment;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
