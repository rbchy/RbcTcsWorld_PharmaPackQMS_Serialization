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
| `production` | `/api/packaging-orders` | Packaging orders |
| `capa` | `/api/capa/{id}/close`, `/api/deviations/{id}/close` | Signed closure |
| `batchrecord` | `/api/batch-records/{batchId}`, `/release` | Digital Batch Record and release |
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
| QMS-01 | A deviation closes only after all its CAPA actions | 409 | `ClosureControllerTest` | `batch_record.feature` |
| DBR-01 | A batch is released only when every check passes | 409 | `ReleaseReadinessTest` | `batch_record.feature`, `ui_platform.feature` |
| DBR-02 | The status endpoint cannot bypass DBR-01 | 409 | `BatchControllerTest` | `batch_record.feature` |
| DBR-03 | Only QA or Admin releases, with an e-signature | 403 | | `batch_record.feature` |

**Release checklist:** batch open, line clearance approved for every line used, production output recorded, every issued lot reconciled, latest AQL result ACCEPT, batch reconciled, no open deviation or CAPA, all serialized units finished (when the batch has any), latest FINAL QA review PASS.

## Not done yet

- The source of the other two repositories (PharmaPackQMS and Pharmaceutical PMC / PPES) has not been merged. The PMC module here is new code, written to the platform design. PharmaPackQMS holds no line clearance code, only its tables and form design; the module here follows that design.
- Ending a production run, so a line cannot be cleared while another batch is still running on it.
- Carton and shipper tracking, shift handover, lot closing.
- Reports centre (Excel), user administration, password re-entry when signing.
- The Java package stays `com.pharmapack.qms`; the design names `com.pharmapack.mis`.
- The inspector and the releaser of a lot may be the same person.

Portfolio and training system. It is not validated for GMP production.
