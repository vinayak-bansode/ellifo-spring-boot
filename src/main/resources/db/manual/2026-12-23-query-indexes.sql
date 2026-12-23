-- Run once against the target MySQL database. The app uses ddl-auto=validate,
-- so these query indexes are installed separately from Hibernate startup.

SET @index_exists = (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'academic_planners' AND index_name = 'idx_planner_org_start');
SET @ddl = IF(@index_exists = 0, 'CREATE INDEX idx_planner_org_start ON academic_planners (organization_id, start_date)', 'SELECT 1');
PREPARE index_statement FROM @ddl; EXECUTE index_statement; DEALLOCATE PREPARE index_statement;

SET @index_exists = (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'academic_planners' AND index_name = 'idx_planner_org_year_status');
SET @ddl = IF(@index_exists = 0, 'CREATE INDEX idx_planner_org_year_status ON academic_planners (organization_id, academic_year_id, status)', 'SELECT 1');
PREPARE index_statement FROM @ddl; EXECUTE index_statement; DEALLOCATE PREPARE index_statement;

SET @index_exists = (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'attendance' AND index_name = 'idx_attendance_org_std_date');
SET @ddl = IF(@index_exists = 0, 'CREATE INDEX idx_attendance_org_std_date ON attendance (organization_id, standard_id, attendance_date)', 'SELECT 1');
PREPARE index_statement FROM @ddl; EXECUTE index_statement; DEALLOCATE PREPARE index_statement;

SET @index_exists = (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'attendance' AND index_name = 'idx_attendance_org_student_date');
SET @ddl = IF(@index_exists = 0, 'CREATE INDEX idx_attendance_org_student_date ON attendance (organization_id, student_id, attendance_date)', 'SELECT 1');
PREPARE index_statement FROM @ddl; EXECUTE index_statement; DEALLOCATE PREPARE index_statement;

SET @index_exists = (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'online_tests' AND index_name = 'idx_online_test_org_year_status');
SET @ddl = IF(@index_exists = 0, 'CREATE INDEX idx_online_test_org_year_status ON online_tests (organization_id, academic_year_id, status)', 'SELECT 1');
PREPARE index_statement FROM @ddl; EXECUTE index_statement; DEALLOCATE PREPARE index_statement;

SET @index_exists = (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'online_tests' AND index_name = 'idx_online_test_org_standard_subject');
SET @ddl = IF(@index_exists = 0, 'CREATE INDEX idx_online_test_org_standard_subject ON online_tests (organization_id, standard_id, subject_id)', 'SELECT 1');
PREPARE index_statement FROM @ddl; EXECUTE index_statement; DEALLOCATE PREPARE index_statement;

SET @index_exists = (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'generated_documents' AND index_name = 'idx_generated_document_org_created');
SET @ddl = IF(@index_exists = 0, 'CREATE INDEX idx_generated_document_org_created ON generated_documents (organization_id, created_at)', 'SELECT 1');
PREPARE index_statement FROM @ddl; EXECUTE index_statement; DEALLOCATE PREPARE index_statement;

SET @index_exists = (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'generated_documents' AND index_name = 'idx_generated_document_org_bulk');
SET @ddl = IF(@index_exists = 0, 'CREATE INDEX idx_generated_document_org_bulk ON generated_documents (organization_id, bulk_request_id)', 'SELECT 1');
PREPARE index_statement FROM @ddl; EXECUTE index_statement; DEALLOCATE PREPARE index_statement;
