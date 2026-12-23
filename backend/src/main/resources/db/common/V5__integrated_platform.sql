-- Phase 5: integrated platform - PMC (packaging material control), planning and the Digital Batch Record.
-- Flyway applies this file by itself when the backend starts, on MySQL and on the desktop edition (H2). Do not run it by hand.
-- Never edit it once it has been released: add a new V6__... file instead.

-- ---------------------------------------------------------------- suppliers
CREATE TABLE suppliers(id BIGINT AUTO_INCREMENT PRIMARY KEY,supplier_code VARCHAR(80) NOT NULL UNIQUE,supplier_name VARCHAR(200) NOT NULL,contact_email VARCHAR(180),qualification_status VARCHAR(30) NOT NULL DEFAULT 'APPROVED');

-- ---------------------------------------------------------------- material lots: receiving, quarantine, release
ALTER TABLE material_lots ADD COLUMN supplier_id BIGINT;
ALTER TABLE material_lots ADD COLUMN received_quantity DECIMAL(15,3) NOT NULL DEFAULT 0;
ALTER TABLE material_lots ADD COLUMN received_at DATETIME;
ALTER TABLE material_lots ADD COLUMN received_by BIGINT;
ALTER TABLE material_lots ALTER COLUMN status SET DEFAULT 'QUARANTINE';
ALTER TABLE material_lots ADD CONSTRAINT fk_lot_supplier FOREIGN KEY(supplier_id) REFERENCES suppliers(id);
ALTER TABLE material_lots ADD CONSTRAINT fk_lot_received_by FOREIGN KEY(received_by) REFERENCES users(id);

CREATE TABLE material_inspections(id BIGINT AUTO_INCREMENT PRIMARY KEY,material_lot_id BIGINT NOT NULL,inspected_by BIGINT,inspected_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,sample_size INT NOT NULL,defects_found INT NOT NULL DEFAULT 0,coa_verified BOOLEAN NOT NULL,result VARCHAR(10) NOT NULL,remarks VARCHAR(1000),FOREIGN KEY(material_lot_id) REFERENCES material_lots(id),FOREIGN KEY(inspected_by) REFERENCES users(id));
-- One row per stock movement. material_lots.quantity is the balance still available in the store.
CREATE TABLE material_transactions(id BIGINT AUTO_INCREMENT PRIMARY KEY,material_lot_id BIGINT NOT NULL,batch_id BIGINT,transaction_type VARCHAR(20) NOT NULL,quantity DECIMAL(15,3) NOT NULL,performed_by BIGINT,performed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,remarks VARCHAR(1000),FOREIGN KEY(material_lot_id) REFERENCES material_lots(id),FOREIGN KEY(batch_id) REFERENCES batches(id),FOREIGN KEY(performed_by) REFERENCES users(id),CHECK(quantity>0));
-- issued = returned + used + rejected, per material lot and batch
CREATE TABLE material_reconciliations(id BIGINT AUTO_INCREMENT PRIMARY KEY,batch_id BIGINT NOT NULL,material_lot_id BIGINT NOT NULL,issued_quantity DECIMAL(15,3) NOT NULL,returned_quantity DECIMAL(15,3) NOT NULL,used_quantity DECIMAL(15,3) NOT NULL,rejected_quantity DECIMAL(15,3) NOT NULL,variance DECIMAL(15,3) NOT NULL,status VARCHAR(50) NOT NULL,calculated_by BIGINT,calculated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,remarks VARCHAR(1000),UNIQUE(batch_id,material_lot_id),FOREIGN KEY(batch_id) REFERENCES batches(id),FOREIGN KEY(material_lot_id) REFERENCES material_lots(id),FOREIGN KEY(calculated_by) REFERENCES users(id));

-- ---------------------------------------------------------------- planning: orders, employees, shifts, crew and overtime
ALTER TABLE packaging_orders ADD COLUMN order_number VARCHAR(80);
ALTER TABLE packaging_orders ADD CONSTRAINT uq_packaging_order_number UNIQUE(order_number);
CREATE TABLE employees(id BIGINT AUTO_INCREMENT PRIMARY KEY,employee_code VARCHAR(80) NOT NULL UNIQUE,full_name VARCHAR(150) NOT NULL,job_role VARCHAR(80) NOT NULL,status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE');
CREATE TABLE shifts(id BIGINT AUTO_INCREMENT PRIMARY KEY,shift_code VARCHAR(30) NOT NULL UNIQUE,shift_name VARCHAR(80) NOT NULL,start_time VARCHAR(5) NOT NULL,end_time VARCHAR(5) NOT NULL);
CREATE TABLE crew_assignments(id BIGINT AUTO_INCREMENT PRIMARY KEY,batch_id BIGINT NOT NULL,line_id BIGINT NOT NULL,shift_id BIGINT NOT NULL,employee_id BIGINT NOT NULL,work_date DATE NOT NULL,duty VARCHAR(80) NOT NULL,overtime_minutes INT NOT NULL DEFAULT 0,UNIQUE(batch_id,shift_id,employee_id,work_date),FOREIGN KEY(batch_id) REFERENCES batches(id),FOREIGN KEY(line_id) REFERENCES packaging_lines(id),FOREIGN KEY(shift_id) REFERENCES shifts(id),FOREIGN KEY(employee_id) REFERENCES employees(id));

-- ---------------------------------------------------------------- demo data, and lots that existed before this phase
INSERT INTO suppliers(supplier_code,supplier_name,contact_email,qualification_status) VALUES('SUP-001','Demo Supplier','supply@example.com','APPROVED'),('SUP-002','Demo Foil Works','foil@example.com','CONDITIONAL'),('SUP-003','Demo Suspended Vendor','vendor@example.com','SUSPENDED');
UPDATE material_lots SET supplier_id=(SELECT id FROM suppliers WHERE supplier_code='SUP-001') WHERE supplier='Demo Supplier';
UPDATE material_lots SET received_quantity=quantity,received_at=CURRENT_TIMESTAMP;
UPDATE material_lots SET status=CASE WHEN status='AVAILABLE' THEN 'RELEASED' ELSE 'QUARANTINE' END;
INSERT INTO employees(employee_code,full_name,job_role) VALUES('EMP-001','Demo Line Lead','LINE_LEAD'),('EMP-002','Demo Machine Operator','OPERATOR'),('EMP-003','Demo Packer','PACKER'),('EMP-004','Demo QA Inspector','QA_INSPECTOR');
INSERT INTO shifts(shift_code,shift_name,start_time,end_time) VALUES('S1','First Shift','07:00','15:00'),('S2','Second Shift','15:00','23:00'),('S3','Third Shift','23:00','07:00');
