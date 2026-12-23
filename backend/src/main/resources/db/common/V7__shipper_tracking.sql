-- Phase 7: carton and shipper tracking.
-- Flyway applies this file by itself when the backend starts. Never edit it once released: add a new V8__... file instead.
-- The packing plan of a batch: what goes into a shipper, where numbering starts, and the standard rate.
CREATE TABLE shipper_plans(id BIGINT AUTO_INCREMENT PRIMARY KEY,batch_id BIGINT NOT NULL UNIQUE,units_per_carton INT NOT NULL,cartons_per_shipper INT NOT NULL,first_shipper_number BIGINT NOT NULL,standard_per_hour DECIMAL(10,2) NOT NULL,FOREIGN KEY(batch_id) REFERENCES batches(id));
-- One row per checkpoint. Numbers run on without a gap through the whole batch; last_number = first_number - 1 means nothing was packed.
CREATE TABLE shipper_logs(id BIGINT AUTO_INCREMENT PRIMARY KEY,shipper_plan_id BIGINT NOT NULL,production_run_id BIGINT NOT NULL,shift_id BIGINT NOT NULL,work_date DATE NOT NULL,checkpoint_hour INT NOT NULL,hours_worked DECIMAL(4,2) NOT NULL,first_number BIGINT NOT NULL,last_number BIGINT NOT NULL,voided INT NOT NULL,standard_quantity DECIMAL(12,2) NOT NULL,recorded_by BIGINT NOT NULL,recorded_at DATETIME NOT NULL,remarks VARCHAR(1000),UNIQUE(production_run_id,shift_id,work_date,checkpoint_hour),FOREIGN KEY(shipper_plan_id) REFERENCES shipper_plans(id),FOREIGN KEY(production_run_id) REFERENCES production_runs(id),FOREIGN KEY(shift_id) REFERENCES shifts(id),FOREIGN KEY(recorded_by) REFERENCES users(id));
-- The last shipper number the outgoing shift signed for; null when the batch has no packing plan.
ALTER TABLE shift_handovers ADD COLUMN last_shipper_number BIGINT;
