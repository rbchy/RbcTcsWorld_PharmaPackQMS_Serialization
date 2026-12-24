-- Phase 12: OEB classes, line cleaning log, hourly in-process checks and training records.
-- Flyway applies this file by itself when the backend starts. Never edit it once released: add a new V13__... file instead.

-- NULL: not assessed yet. A product without a class cannot go on a line. The two products of the demo data get one here.
ALTER TABLE products ADD COLUMN oeb INT;
UPDATE products SET oeb=2 WHERE product_code IN ('PMP-001','PMP-002');
-- The highest class a line is built for. 2 means: no special containment, until QA records something else.
ALTER TABLE packaging_lines ADD COLUMN max_oeb INT NOT NULL DEFAULT 2;

-- last_run_id: the latest run of the line when it was cleaned. The cleaning counts until another run starts.
-- equipment_id: only this machine was cleaned; NULL: the whole line.
CREATE TABLE line_cleanings(id BIGINT AUTO_INCREMENT PRIMARY KEY,line_id BIGINT NOT NULL,equipment_id BIGINT,last_run_id BIGINT,cleaning_type VARCHAR(10) NOT NULL,method VARCHAR(500) NOT NULL,remarks VARCHAR(1000),status VARCHAR(20) NOT NULL,cleaned_by BIGINT NOT NULL,cleaned_at DATETIME NOT NULL,verified_by BIGINT,verified_at DATETIME,verification_reason VARCHAR(1000),FOREIGN KEY(line_id) REFERENCES packaging_lines(id),FOREIGN KEY(equipment_id) REFERENCES equipment(id),FOREIGN KEY(last_run_id) REFERENCES production_runs(id),FOREIGN KEY(cleaned_by) REFERENCES users(id),FOREIGN KEY(verified_by) REFERENCES users(id));
ALTER TABLE line_clearances ADD COLUMN cleaning_id BIGINT;
ALTER TABLE line_clearances ADD CONSTRAINT fk_clearance_cleaning FOREIGN KEY(cleaning_id) REFERENCES line_cleanings(id);

-- Runs from before this version have no hourly checks and must stay releasable: FALSE for them, TRUE for every new run.
ALTER TABLE production_runs ADD COLUMN ipc_required BOOLEAN NOT NULL DEFAULT FALSE;
CREATE TABLE in_process_checks(id BIGINT AUTO_INCREMENT PRIMARY KEY,production_run_id BIGINT NOT NULL,seal_ok BOOLEAN NOT NULL,print_ok BOOLEAN NOT NULL,expected_count INT NOT NULL,actual_count INT NOT NULL,passed BOOLEAN NOT NULL,minutes_late INT NOT NULL,remarks VARCHAR(1000),checked_by BIGINT NOT NULL,checked_at DATETIME NOT NULL,FOREIGN KEY(production_run_id) REFERENCES production_runs(id),FOREIGN KEY(checked_by) REFERENCES users(id));

-- min_oeb: needed only for products of this class or higher; NULL: needed for every product.
CREATE TABLE training_courses(id BIGINT AUTO_INCREMENT PRIMARY KEY,course_code VARCHAR(40) NOT NULL UNIQUE,course_name VARCHAR(150) NOT NULL,valid_months INT NOT NULL,min_oeb INT,status VARCHAR(20) NOT NULL);
CREATE TABLE training_sessions(id BIGINT AUTO_INCREMENT PRIMARY KEY,course_id BIGINT NOT NULL,trained_on DATE NOT NULL,expires_on DATE NOT NULL,passed BOOLEAN NOT NULL,remarks VARCHAR(1000),trainer_id BIGINT NOT NULL,created_at DATETIME NOT NULL,FOREIGN KEY(course_id) REFERENCES training_courses(id),FOREIGN KEY(trainer_id) REFERENCES users(id));
CREATE TABLE training_records(id BIGINT AUTO_INCREMENT PRIMARY KEY,session_id BIGINT NOT NULL,employee_id BIGINT NOT NULL,UNIQUE(session_id,employee_id),FOREIGN KEY(session_id) REFERENCES training_sessions(id),FOREIGN KEY(employee_id) REFERENCES employees(id));
INSERT INTO training_courses(course_code,course_name,valid_months,min_oeb,status) VALUES('GMP','GMP basics and hygiene',12,NULL,'ACTIVE'),('GDP','Good documentation practice',12,NULL,'ACTIVE'),('LINE','Line clearance, in-process checks and rejects',12,NULL,'ACTIVE'),('SAFETY','Machine and line safety',12,NULL,'ACTIVE'),('OEB45','Potent products: containment, PPE and spills',12,4,'ACTIVE');
