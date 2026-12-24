-- Phase 10: pallets, and shipper and pallet labels.
-- Flyway applies this file by itself when the backend starts. Never edit it once released: add a new V11__... file instead.
-- A pallet holds the shippers first_shipper to last_shipper; numbers run on from pallet to pallet, voided ones are not on it.
CREATE TABLE pallets(id BIGINT AUTO_INCREMENT PRIMARY KEY,batch_id BIGINT NOT NULL,pallet_number INT NOT NULL,first_shipper BIGINT NOT NULL,last_shipper BIGINT NOT NULL,voided INT NOT NULL,created_by BIGINT NOT NULL,created_at DATETIME NOT NULL,UNIQUE(batch_id,pallet_number),FOREIGN KEY(batch_id) REFERENCES batches(id),FOREIGN KEY(created_by) REFERENCES users(id));
-- Every label ever made, for label accountability. For a PALLET label both numbers are the pallet number.
CREATE TABLE label_prints(id BIGINT AUTO_INCREMENT PRIMARY KEY,batch_id BIGINT NOT NULL,label_type VARCHAR(10) NOT NULL,first_number BIGINT NOT NULL,last_number BIGINT NOT NULL,units_each BIGINT NOT NULL,copies INT NOT NULL,reprint BOOLEAN NOT NULL,reason VARCHAR(500),printed_by BIGINT NOT NULL,printed_at DATETIME NOT NULL,FOREIGN KEY(batch_id) REFERENCES batches(id),FOREIGN KEY(printed_by) REFERENCES users(id));
