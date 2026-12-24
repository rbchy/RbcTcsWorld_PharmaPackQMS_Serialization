# Phase 2 Runbook

## 1. MySQL
```bash
mysql -u root -p < database/schema.sql
mysql -u root -p < database/seed.sql
mysql -u root -p < database/create_app_user.sql
mysql -u root -p < database/phase2-migration.sql
```
Verify:
```sql
USE pharmapack_qms;
SELECT id,product_code,product_name,status FROM products;
SELECT id,batch_number,product_id,batch_status FROM batches;
```

## 2. Backend
Set credentials if different from defaults:
```bash
export DB_USERNAME=pharmapack_app
export DB_PASSWORD='PharmaPack@123'
```
Run from project root:
```bash
mvn clean test
mvn spring-boot:run
```

## 3. API checks
```bash
curl -i http://localhost:8080/api/products
curl -i http://localhost:8080/api/batches
curl -i http://localhost:8080/api/aql/plans
```

## 4. Frontend
```bash
cd frontend
npm install
npm run build
npm run dev
```
Open `http://localhost:5173`.

## 5. Automation
In another terminal after backend is running:
```bash
mvn -f automation/pom.xml test
```

## Expected data flow
Product → Material → Batch → Production → AQL → Reconciliation → QA Review → Deviation/CAPA.


## Phase 4 setup — Serialization Line Simulation

1. Start MySQL and the `pharmapack_qms` database.
2. Apply `database/phase4-systech-serialization.sql` after the existing schema/phase migrations.
3. Start the Spring Boot application from the project root:
   `mvn spring-boot:run`
4. Start the React UI from `frontend`:
   `npm install`
   `npm run dev`
5. Log in and open **Serialization**.
6. Use **START LINE** to start the PLC simulator.
7. Generate serials for a batch. New serials are provisioned as `CREATED`.
8. Use **Print**, then the Vision Simulator with the correct DataMatrix/lot/expiry.
9. Commission only after a PASS vision result.
10. Use aggregation to create parent-child relationships.
11. Use controlled decommissioning for simulated exceptions.
12. Run automation with the backend running:
   `cd automation && mvn test -DbaseUrl=http://localhost:8080/api`

The simulation intentionally separates the concepts of line control, vision verification, serialization events, aggregation and QMS/audit data so they can be tested independently with Selenium, REST Assured, Cucumber and JDBC.


## Phase 5 setup — Integrated platform (PMC, planning, Digital Batch Record)

1. Start the backend. It updates the MySQL database itself (`db/common/V5__integrated_platform.sql`, recorded in `flyway_schema_history`); there is no SQL to run.
   Take a backup first if the data matters: `mysqldump -u root -p pharmapack_qms > backup.sql`.
2. Existing `AVAILABLE` material lots become `RELEASED`. Restart the UI as well.
3. **Materials PMC**: receive a lot, inspect it, release it as QA, then issue it to a batch and reconcile it.
4. **Planning**: create the packaging order and place the crew.
5. **Line Clearance**: answer the checklist as one user (for example `supervisor`), approve it as another (`qa_user`). Production cannot start before that.
6. **Shipper Tracking**: save the packing plan of the batch, then enter the last shipper number at hours 2, 4, 6 and 8. Log before you hand over or finish the run.
   **Labels**: make the shipper labels from the same plan (4 x 6 in label printer or Letter paper), stack packed shippers on pallets, and check a label by its code.
7. **Shift Handover**: hand a running batch over; another user accepts it. Finish the run on the **Production** tab when the batch is done.
8. **Lot Closing**: when all runs are finished and all material lots reconciled, enter the starting and unused units, check the yield, and close the lot. Do the FINAL QA review after this.
9. **Batch Record**: choose the batch, clear the checklist, then release it as `qa_user` or `admin`.
10. **Reports**: choose a report and a period, then download it as an Excel file. Leave both dates empty for all records.

Or run everything in containers: `docker compose up --build`, then open `http://localhost:8080`.

**After upgrading:** production runs from earlier versions could not be finished, so they are still running. Finish them on the **Production** tab; until then their line cannot be cleared for another batch.

A batch needs a closed lot before release. Close the lot of every unreleased batch, then do its FINAL QA review again.

**User administration:** `admin` opens the **Users** tab, adds a user with a temporary password and passes it on. The user must choose an own password at the first login. Every action that signs a record asks for the password again. API clients send it percent-encoded in the `X-Signature-Password` header.

**Locked users:** five wrong passwords in a row lock a user for 15 minutes. An administrator can unlock earlier in the **Users** tab. Change the numbers with `LOGIN_MAX_FAILURES` and `LOGIN_LOCK_MINUTES`.

**Presentation:** log in as `admin` and press **Make one for me to release** on the Dashboard. The batch record opens with every check passed: show the record, enter a reason, release and sign. The batch stays in the records. Set `DEMO_ENABLED=false` on a system with real records.
