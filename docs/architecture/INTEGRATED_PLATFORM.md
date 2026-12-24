# Integrated platform: one batch, one record

Phase 5 connects packaging materials (PMC), planning, production, quality and serialization around the batch.
It is the first implemented step of the [unified platform design](../unified-platform/README.md).

```mermaid
flowchart LR
    SUP[Supplier] --> LOT[Material lot<br/>QUARANTINE]
    LOT -->|inspection PASS + QA release| REL[RELEASED lot]
    REL -->|issue / return| B((Batch))
    ORD[Packaging order] --> B
    CREW[Crew · shift · overtime] --> B
    LC[Line clearance<br/>QA approved] -->|allows| PROD[Production]
    PROD <-->|shift handover| PROD2[Next shift]
    PROD --> B
    QUAL[AQL · reconciliation · deviation · CAPA · QA review] --> B
    SER[Serialization · vision] --> B
    B --> DBR[Digital Batch Record]
    DBR -->|every check passes + e-signature| OUT[RELEASED batch]
```

## Modules added

All are packages of the same Spring Boot application, under `com.pharmapack.qms`.

| Package | Endpoints | Purpose |
|---|---|---|
| `supplier` | `/api/suppliers` | Supplier master and qualification |
| `pmc` | `/api/pmc/lots`, `/transactions`, `/reconciliations` | Receiving, inspection, disposition, issue, return, reconciliation |
| `workforce` | `/api/workforce/employees`, `/shifts`, `/assignments` | Employees, shifts, crew placement, overtime |
| `clearance` | `/api/line-clearances`, `/checklist`, `/{id}/decision` | Line clearance and the production gate |
| `production` | `/api/packaging-orders`, `/api/production/runs`, `/runs/{id}/finish`, `/entries` | Packaging orders, production runs |
| `shipper` | `/api/shipper-tracking/{batchId}`, `/plan`, `/logs`, `/logs/{id}/correction` | Packing plan, shipper numbers per checkpoint and shift |
| `label` | `/api/labels/{batchId}`, `/shippers`, `/pallets`, `/pallets/{id}/print`, `/scan/{code}` | Pallets, shipper and pallet labels, label accountability |
| `handover` | `/api/shift-handovers`, `/{id}/accept` | Shift handover of a running run |
| `closing` | `/api/lot-closings/{batchId}`, `/close`, `/reopen` | Lot closing, batch yield and batch reconciliation |
| `capa` | `/api/capa/{id}/close`, `/api/deviations/{id}/close` | Signed closure |
| `batchrecord` | `/api/batch-records/{batchId}`, `/release` | Digital Batch Record and release |
| `report` | `/api/reports/{type}`, `/{type}/excel` | Batch, yield, shipper and material reports, on screen and as .xlsx |
| `demo` | `/api/demo`, `/api/demo/batch` | Complete demo batch for a presentation |
| `user` | `/api/users`, `/{id}/status`, `/{id}/reset-password`, `/api/auth/change-password` | User administration, own password |
| `dashboard` | `/api/dashboard` | KPIs |

## Rules and the tests that prove them

| ID | Rule | Refused with | Unit test | API / UI scenario |
|---|---|---|---|---|
| PMC-01 | A received lot starts in QUARANTINE | | `PmcServiceTest` | `pmc.feature` |
| PMC-02 | A suspended supplier cannot deliver | 409 | `PmcServiceTest` | `pmc.feature` |
| PMC-03 | Release needs a PASS as the latest inspection | 409 | `PmcServiceTest` | `pmc.feature`, `ui_platform.feature` |
| PMC-04 | Only QA or Admin decides on a lot, with an e-signature | 403 | `PmcServiceTest` | `pmc.feature` |
| PMC-05 | Only a RELEASED, unexpired lot can be issued, up to its balance | 409 | `PmcServiceTest` | `pmc.feature`, `ui_platform.feature` |
| PMC-06 | A return cannot exceed what is still out with the batch | 409 | `PmcServiceTest` | |
| PMC-07 | Issued = Returned + Used + Rejected, otherwise INVESTIGATION_REQUIRED | | `PmcServiceTest` | `pmc.feature` |
| PMC-08 | A movement after reconciliation asks for a recalculation | | `PmcServiceTest` | |
| PLN-01 | An order cannot plan more than the batch lot size | 400 | | `planning.feature` |
| PLN-02 | One placement per employee, shift and day | 409 | | `planning.feature` |
| LCL-01 | All eight checklist items are answered; FAIL and N/A need remarks | 400 | `LineClearanceServiceTest` | `line_clearance.feature` |
| LCL-02 | A FAIL fails the clearance; the line is cleared again | | `LineClearanceServiceTest` | |
| LCL-03 | QA or Admin approves, with an e-signature, and never their own clearance | 403 / 409 | `LineClearanceServiceTest` | `line_clearance.feature`, `ui_platform.feature` |
| LCL-04 | Production starts only if the latest clearance of the line is approved for that batch | 409 | `LineClearanceServiceTest`, `ProductionControllerTest` | `line_clearance.feature` |
| LCL-05 | A batch that is released, rejected or on hold cannot be cleared or started | 409 | `LineClearanceServiceTest` | |
| PRD-01 | One running batch per line; the line is not cleared or started again before that run is finished | 409 | `ProductionServiceTest`, `LineClearanceServiceTest` | `shift_handover.feature` |
| PRD-02 | A finished run takes no entries; an empty run is finished only with remarks | 409 / 400 | `ProductionServiceTest` | `shift_handover.feature` |
| HND-01 | A handover holds the totals of the outgoing shift only, and names the open issues | 400 | `ShiftHandoverServiceTest` | `shift_handover.feature` |
| HND-02 | Another person accepts; both sides sign | 409 | `ShiftHandoverServiceTest` | `shift_handover.feature`, `ui_platform.feature` |
| HND-03 | No entries and no finish while a handover waits | 409 | `ProductionServiceTest` | `shift_handover.feature` |
| HND-04 | Only the shift that has the run hands it over | 409 | `ShiftHandoverServiceTest` | |
| SHP-01 | The first shipper number is the last recorded number of the batch + 1; the user cannot enter it | | `ShipperServiceTest` | `shipper_tracking.feature`, `ui_platform.feature` |
| SHP-02 | Checkpoints go forward only; another shift logs only after a handover | 409 | `ShipperServiceTest` | `shipper_tracking.feature` |
| SHP-03 | Nothing packed, voided shippers, or more than planned need remarks | 400 | `ShipperServiceTest` | `shipper_tracking.feature` |
| SHP-04 | The packing plan is fixed from the first logged shipper on | 409 | `ShipperServiceTest` | `shipper_tracking.feature` |
| SHP-05 | Only the newest entry is corrected, with a reason, and not after a signed handover | 409 | `ShipperServiceTest` | `shipper_tracking.feature` |
| LOT-01 | A lot closes only when every run is finished and every issued lot is reconciled | 409 | `LotClosingServiceTest` | `lot_closing.feature` |
| LOT-02 | Good and reject come from production entries; yield = good / (starting - unused), compared with its limits before rounding | | `LotClosingServiceTest` | `lot_closing.feature`, `ui_platform.feature` |
| LOT-06 | Yield limits belong to the product; QA or Admin sets them with a reason and a signature, and a closing keeps the limits of its day | 400 / 403 | `YieldLimitServiceTest`, `LotClosingServiceTest` | `yield_limits.feature`, `ui_platform.feature` |
| LOT-03 | Variance, a yield outside its limits, or shippers that do not match need an explanation | 400 | `LotClosingServiceTest` | `lot_closing.feature` |
| LOT-04 | A closed lot takes no material, clearance, production or manual reconciliation | 409 | `BatchControllerTest` | `lot_closing.feature` |
| LOT-05 | Only QA or Admin reopens, with a reason; a released or rejected batch stays closed | 403 / 409 | `LotClosingServiceTest` | `lot_closing.feature` |
| LBL-01 | Every label is recorded; a number that was labelled before, or beyond the plan, needs a reason | 400 | `LabelServiceTest` | `labels.feature` |
| LBL-02 | A closed lot gets no new shipper labels, a released batch no new labels at all; damaged ones can be replaced. No labels on HOLD or REJECTED | 409 | `LabelServiceTest` | |
| LBL-03 | A pallet starts after the last one and holds only shippers logged as packed | 409 | `LabelServiceTest` | `labels.feature` |
| LBL-04 | The packing plan is fixed from the first label on, and the shipper log cannot drop below a pallet | 409 | `ShipperServiceTest` | `labels.feature` |
| QMS-01 | A deviation closes only after all its CAPA actions | 409 | `ClosureControllerTest` | `batch_record.feature` |
| DBR-01 | A batch is released only when every check passes | 409 | `ReleaseReadinessTest` | `batch_record.feature`, `ui_platform.feature` |
| DBR-02 | The status endpoint cannot bypass DBR-01 | 409 | `BatchControllerTest` | `batch_record.feature` |
| DBR-03 | Only QA or Admin releases, with an e-signature | 403 | | `batch_record.feature` |
| RPT-01 | The screen and the Excel file are made from the same rows | | `ReportServiceTest`, `ExcelWriterTest` | `reports.feature`, `ui_platform.feature` |
| RPT-02 | Issued material is listed before it is reconciled; outdated figures are left empty | | `ReportServiceTest` | `reports.feature` |
| RPT-03 | Every export is written to the audit trail | | `ReportServiceTest` | `reports.feature` |
| SIG-01 | Every signature needs the signer's password (`X-Signature-Password`, percent-encoded); without it nothing changes, and a wrong one is audited | 400 / 403 | `SignatureServiceTest` | `esignature.feature`, `ui_platform.feature` |
| USR-01 | Only Admin manages users; administrators cannot disable themselves or drop their own ADMIN role | 403 / 409 | `UserServiceTest` | `users.feature` |
| USR-02 | A password set by an administrator opens nothing but the change of password | 403 | `JwtAuthFilterTest` | `users.feature`, `ui_platform.feature` |
| USR-03 | Disabling a user, or a new password, ends all sessions at once | 401 | `JwtAuthFilterTest`, `UserServiceTest` | `users.feature` |
| USR-05 | Five wrong passwords in a row, at login, signature or change of password, lock a user for 15 minutes; Admin can unlock earlier | 423 | `LoginAttemptsTest`, `SignatureServiceTest` | `users.feature` |
| CLN-01 | A line is cleared only after a cleaning of the whole line since its last run, verified and not older than the hold time (72 h, `CLEANING_HOLD_HOURS`) | 409 | `CleaningServiceTest` | `cleaning_oeb.feature` |
| CLN-02 | A second person verifies a cleaning with a signature; after an OEB 4 or 5 product only QA or Admin | 409 / 403 | `CleaningServiceTest` | `cleaning_oeb.feature` |
| CLN-03 | A change of product needs a MAJOR cleaning; a running line is not cleaned | 409 | `CleaningServiceTest` | `cleaning_oeb.feature` |
| OEB-01 | A product without an OEB class, or above the class of the line, does not go on the line; QA signs both classes | 409 | `CleaningServiceTest`, `ContainmentServiceTest` | `cleaning_oeb.feature` |
| IPC-01 | Seal, print and count are checked every 60 minutes with 15 minutes of grace; an overdue or failed check stops the entries | 409 | `HourlyCheckTest`, `ProductionServiceTest` | `in_process_checks.feature` |
| IPC-02 | A failed or late check needs remarks; the count passes only when it is exact | 400 | `HourlyCheckTest` | `in_process_checks.feature` |
| IPC-03 | For the release every run that made something was checked and ended on a good check, and a failed check has a deviation. Runs from before version 12 of the database are exempt | 409 | `ReleaseReadinessTest` | `in_process_checks.feature` |
| TRN-01 | An employee is placed on a line only with every training that the class of the product needs, valid on that day | 409 | `TrainingServiceTest` | `training.feature` |
| TRN-02 | The trainer signs once for a group; a later failed result ends an earlier pass | | `TrainingServiceTest` | `training.feature` |
| ACC-01 | Every change has one rule in `AccessPolicy` that names its roles; a change without a rule is refused | 403 | `AccessPolicyTest` | `access_control.feature` |
| ACC-02 | An inspector records IPQC reviews; FINAL and LINE_CLEARANCE reviews need QA or Admin | 403 | `QAReviewControllerTest` | `access_control.feature`, `ui_operations.feature` |
| ACC-03 | Reviewer, inspector, and who opened or calculated a record come from the login, never from the request | | `QAReviewControllerTest` | `access_control.feature` |
| ACC-04 | A line leader puts a batch on HOLD; only QA lets it go on, rejects it or takes back a released one; a rejection is final | 403 / 409 | `BatchServiceTest` | `access_control.feature` |
| ACC-05 | An id in a create request never overwrites a product, material, machine or line | | `ProductServiceTest`, `MasterControllerTest` | `access_control.feature` |
| USR-04 | VIEWER reads everything and changes nothing | 403 | | `users.feature` |
| DEMO-01 | A demo batch takes the same steps through the same rules as the screens; a broken rule leaves nothing behind | | | `demo_batch.feature` |
| DEMO-02 | It uses its own product, line, stock and people. The demo people cannot log in, and no demo signature carries the name of a real user | 409 | `DemoActorsTest` | `demo_batch.feature` |
| DEMO-03 | Only Admin starts it, and `DEMO_ENABLED=false` switches it off | 403 / 409 | `DemoBatchServiceTest` | `demo_batch.feature` |

**Release checklist:** batch open, line clearance approved for every line used, every run finished with output recorded, shippers logged (when the batch has a packing plan), every issued lot reconciled, latest AQL result ACCEPT, batch reconciled, lot closed (a yield outside its limits also needs a deviation), no open deviation or CAPA, all serialized units finished (when the batch has any), latest FINAL QA review PASS and not older than the lot closing.

**Yield limits:** 95 to 100 % for products without limits of their own, set with `YIELD_MIN_PERCENT` and `YIELD_MAX_PERCENT`. Each closing keeps the limits that applied. They are example values: use the limits of your batch record.

## Not done yet

- The source of the other two repositories (PharmaPackQMS and Pharmaceutical PMC / PPES) has not been merged. The PMC module here is new code, written to the platform design. PharmaPackQMS holds no line clearance code, only its tables and form design; the module here follows that design.
- The label barcode is an internal code (`S<batch id>-<shipper>`, `P<batch id>-<pallet>`), not a GS1 SSCC: that needs a GS1 company prefix.
- One shipper number sequence per batch: a batch that runs on two lines at the same time shares it.
- Password expiry.
- The Java package stays `com.pharmapack.qms`; the design names `com.pharmapack.mis`.
- The inspector and the releaser of a lot may be the same person.

Portfolio and training system. It is not validated for GMP production.
