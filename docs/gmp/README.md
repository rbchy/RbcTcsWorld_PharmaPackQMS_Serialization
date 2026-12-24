# GMP batch guide: from start-up to lot closing

How a packaging batch runs from line start-up to a closed and released lot, who does what, and which steps PharmaPack QMS records.

> **Training document. It is not an approved SOP.** On a real site, the approved master batch record, the site SOPs, the safety data sheet and the EHS assessment come first. Where this guide and a site document differ, follow the site document. All limits and frequencies here are examples unless a regulation is named.

For the daily work on the line, see the [line leader and packer guide](LINE_LEADER_PACKER_GUIDE.md).

**Contents**

1. [How to read this guide](#1-how-to-read-this-guide)
2. [Who does what](#2-who-does-what)
3. [OEB 1 to OEB 5: exposure control](#3-oeb-1-to-oeb-5-exposure-control)
4. [Before the batch: validation and readiness](#4-before-the-batch-validation-and-readiness)
5. [Start-up](#5-start-up)
6. [During production](#6-during-production)
7. [End of production](#7-end-of-production)
8. [Leftover material: exhausted or sealed](#8-leftover-material-exhausted-or-sealed)
9. [Lot closing and yield](#9-lot-closing-and-yield)
10. [QA review and release](#10-qa-review-and-release)
11. [Deviations: when to stop](#11-deviations-when-to-stop)
12. [Checklists](#12-checklists)
13. [SOPs a site needs](#13-sops-a-site-needs)
14. [What the app does not cover](#14-what-the-app-does-not-cover)
15. [Sources](#15-sources)

---

## 1. How to read this guide

| Mark | Meaning |
|---|---|
| **App** | Recorded in PharmaPack QMS. The tab is named, and the app refuses the step when its rule is broken |
| **Site** | Done and recorded outside the app, on the site's own form or system |

The basic rules of every record: write it when it happens, in the name of the person who did it, complete and readable. Correct an error so that the first entry stays visible, with the reason, name and date. Never sign for someone else.

## 2. Who does what

| Function | Main tasks for a packaging batch |
|---|---|
| **Production supervisor / line lead** | Staffing and training check, line clearance, start-up, in-process follow-up, shift handover, counts, material reconciliation, lot closing. Stops the line when something is wrong |
| **Operator** | Runs the line by the batch record, performs in-process checks, records entries and stops, separates rejects |
| **Warehouse / PMC** | Receives, stores, issues and takes back material by lot; keeps quarantine and rejected stock apart |
| **QA (quality unit)** | Approves procedures, releases material, approves line clearance, reviews deviations and the batch record, decides on the batch |
| **QC** | Samples and tests; reports results against the specification |
| **Validation** | Qualifies equipment, validates process, cleaning and computer systems, keeps the validated state |
| **Engineering / maintenance** | Maintenance and calibration, utilities, exhaust and filter systems |
| **EHS** | Assigns the exposure controls and PPE for each OEB, monitors exposure, handles spills and waste rules |

One person can hold several roles, but never both sides of the same check. The app enforces this for line clearance and shift handover.

## 3. OEB 1 to OEB 5: exposure control

An **Occupational Exposure Band (OEB)** groups products by how harmful their active ingredient is to the people who handle it. A higher band means that less may reach the air. OEB protects **people**; GMP protects the **product**. Both apply at the same time.

**The bands are not standardized.** Each company defines its own, so check which scale a product uses. NIOSH uses bands A to E, which are a different scale. Commonly used ranges are:

| Band | Airborne limit (µg/m³) | Hazard |
|---|---|---|
| OEB 1 | above 1,000 | Low |
| OEB 2 | above 100 to 1,000 | Low to moderate |
| OEB 3 | above 10 to 100 | Moderate |
| OEB 4 | 1 to 10 | High, potent product |
| OEB 5 | below 1 | Very high, highly potent product |

**Typical controls on a packaging line.** Examples only; EHS decides for each product and task.

| Topic | OEB 1 and 2 | OEB 3 | OEB 4 | OEB 5 |
|---|---|---|---|---|
| Room | General ventilation | Ventilation with controlled air flow | Separate room, air flows inwards, controlled access | Dedicated or fully segregated area, air locks |
| Product feed and dust points | Covers, local exhaust where dust forms | Local exhaust at feed, deblistering and reject points | Closed transfer, enclosed feed with exhaust | Isolator or fully closed transfer |
| Cleaning | Vacuum, then the cleaning procedure | HEPA vacuum; no dry sweeping | HEPA vacuum and wet cleaning; no compressed air | Contained or wash-in-place cleaning before opening |
| PPE | Standard gowning, gloves, eye protection | Plus respiratory protection where EHS asks for it | Respirator by EHS assessment, double gloves, coverall | Highest level by EHS assessment, for entry and breakdown |
| Waste and rejects | Closed container | Closed, labelled container | Double-bagged, labelled as potent waste | Contained bag-out, potent waste route |

Points that are easy to miss:

- **Whole and broken tablets are not the same risk.** Intact coated tablets release little dust. Broken tablets, deblistering, cleaning and maintenance release much more. Assess each task, not only the product.
- **The exhaust system is a control, so prove it works.** Before start-up, check that the local exhaust runs, the filter pressure is within its limits and the hoods are in place. A failed exhaust on OEB 3 or higher is a reason to stop.
- **Changing from a high band to a low band** is the critical case for cross-contamination. It needs validated cleaning and QA approval, not only a visual check.
- **Respirators are the last layer.** They need fit testing and training, and they do not replace exhaust or closed handling.

**Spill of OEB 4 or OEB 5 product:** stop, leave the area, close it off, call EHS. Only trained people with the right PPE clean it. Report it as a deviation, and send exposed people to occupational health.

## 4. Before the batch: validation and readiness

A batch may run only on equipment, processes and systems in a validated state.

**Validation department**

| Activity | What it proves | Result |
|---|---|---|
| URS and design qualification | The equipment fits the need | Approved requirements |
| IQ, OQ, PQ | Installed right, works over its range, works in real use | Approved reports, no open critical item |
| Stage 1: process design | The process and its controls are understood | Control strategy, master batch record |
| Stage 2: process qualification | Facility and equipment are qualified, and the process performs (PPQ) | PPQ protocol approved **before** the run; report with a clear conclusion |
| Stage 3: continued process verification | The process stays in control in routine production | Trends of yield, rejects and defects |
| Packaging validation | Seal temperature, pressure and dwell time give a tight pack | Proven operating range |
| Cleaning validation | Residues stay below a health-based limit | Approved method, limits, hold times |
| Computer system validation | Software does what it should; records and signatures are protected | Validation report, periodic review |
| Change control and requalification | The state stays valid after a change, move or repair | Assessment before the change goes live |

A change to equipment, artwork, material, software or a batch size goes through change control before the batch, not after it.

**Readiness check by the supervisor (Site)**

- Current master batch record and SOP versions are at the line.
- Everybody is trained on this product, this line and its OEB class. **App: Training**; an untrained person cannot be placed
- Equipment is qualified, calibrated and within its maintenance date.
- The order, crew and shifts are planned. **App: Planning**

## 5. Start-up

| Step | Who | What | Where |
|---|---|---|---|
| 1 | Warehouse | Material lots received into quarantine, inspected, then released by QA | **App: Materials PMC** |
| 2 | Warehouse, supervisor | Only released, unexpired lots are issued; identity, lot and quantity checked against the batch record | **App: Materials PMC** |
| 3 | Operator | Previous product, labels, cartons and documents removed; line and surroundings clean | **App: Line Clearance** |
| 4 | Operator, supervisor | Line cleaning recorded, then verified by a second person; after OEB 4 or 5 by QA | **App: Cleaning and OEB** |
| 5 | Supervisor, EHS | OEB controls ready: exhaust, filters, enclosures, PPE, spill kit, waste containers | **Site** |
| 6 | Supervisor | Line clearance: all eight items answered | **App: Line Clearance** |
| 7 | **QA** | Clearance checked at the line and approved by a second person | **App: Line Clearance** |
| 8 | Operator | Lot number, expiry date, code and artwork verified on the first packs; specimen kept with the record | **Site**; code check in **App: Serialization** |
| 9 | Operator, QA | Challenge tests: missing tablet, wrong code, missing leaflet and leaking blister are all rejected | **Site** |
| 10 | Supervisor | Run started. The app refuses it without an approved clearance for this batch and line | **App: Production** |

If a challenge test fails, the line does not start.

## 6. During production

- **In-process checks.** Seal, print and count every hour; a failed check stops the entries. **App: In-Process Checks**. Other tests at the frequency of the batch record (**Site**): appearance, fill, seal and leak test, code and expiry, leaflet, carton closure, count per shipper. Record the result and the time, also when it is good.
- **Production entries.** Produced, good and reject quantities. **App: Production**
- **Shippers.** The last shipper number at hours 2, 4, 6 and 8. The app gives the first number, so none is skipped or used twice. **App: Shipper Tracking**
- **Labels.** Every label is recorded; a reprint needs a reason. **App: Labels**
- **Serial numbers.** Printed, checked by camera, commissioned, packed into cases. A rejected unit is decommissioned with a reason. **App: Serialization**
- **AQL inspection.** Sample size and limits come from the plan. **App: AQL**
- **Rejects.** Kept in a closed, labelled container, counted, never put back on the line without an approved rework procedure. **Site**; quantity in **App: Production**
- **Stops and interventions.** Time, cause, action, and what happened to the units in the affected zone. **Site**
- **Exposure control.** Exhaust and enclosures stay on and closed. An opened guard on OEB 4 or 5 is an exposure event, not only a stop. **Site**
- **Shift handover.** Counts, open issues and equipment condition; another person accepts and both sign. **App: Shift Handover**

## 7. End of production

1. Run the line empty. Count the last, part-full shipper and label it with its real quantity. **App: Shipper Tracking, Labels**
2. Close and label all bulk product, rejects and samples. Nothing stays unlabelled on the line.
3. Enter the last production quantities and finish the run. **App: Production**
4. Put the shippers on pallets and label them. They stay in quarantine until QA releases the batch. **App: Labels**; storage **Site**
5. Take the reserve samples and hand them to QA or QC. **Site**
6. Count every material left at the line, then follow section 8.
7. Clean the line with the validated method for the OEB class and record it; a second person verifies it. **App: Cleaning and OEB**. Status label: **Site**
8. Inspect the area **after** use as well; the batch record needs both inspections. **Site**

## 8. Leftover material: exhausted or sealed

At the end of a batch, every issued lot has one of these outcomes. A lot with no outcome keeps the batch open.

| Outcome | When | What to do | In the app |
|---|---|---|---|
| **Exhausted lot** | The whole lot was used up | Check that the physical stock is really zero. Deface the empty label or container so nobody can use it again. Explain a difference between the book balance and zero | Used and Rejected add up to Issued; the balance of the lot is 0 |
| **Sealed lot** | Part of the lot is left and still suitable | Count or weigh it. Close and seal the container the same shift. Label it with material, lot, quantity, expiry, date, name and, where it touched product, the OEB class. Second person checks. Return it to its storage condition | **Materials PMC → Return** with the counted quantity |
| **Destroy** | Printed with the lot number or expiry of this batch, damaged, or opened without protection | Count it, destroy it with a witness, record the quantity. Never return it to stock | Enter it as **Rejected**, with a remark |
| **Hold** | Its quality is in doubt | Label it "HOLD", separate it, open a deviation | Log it in **Deviations**; do not reconcile the lot yet |

Extra rules by band:

- **OEB 1 to 3:** wipe the outside of a sealed container before it leaves the room.
- **OEB 4 and 5:** material that was open in the room is normally waste, not return stock. A return needs a sealed inner container, a clean outer container and an EHS-approved route out of the room.

**Reconciliation of each lot** (App: Materials PMC):

```text
Issued = Returned + Used + Rejected
```

Any difference shows as `INVESTIGATION_REQUIRED`. The regulation asks for the reconciliation of **labeling**, and allows a waiver for cut or roll labeling with a 100 % check for correct labeling. This app asks for it on every issued lot.

## 9. Lot closing and yield

The supervisor closes the lot when all runs are finished and all material lots are reconciled. **App: Lot Closing**

```text
Variance = Starting - Good - Reject - Unused
Yield %  = Good / (Starting - Unused) x 100
```

Example, from the demo batch: 14,400 units started, 200 unused, 13,960 good, 240 rejected.

```text
Variance = 14,400 - 13,960 - 240 - 200 = 0
Yield    = 13,960 / (14,400 - 200) x 100 = 98.31 %
```

What the app checks before it closes the lot:

| Check | Result when it fails |
|---|---|
| Every run is finished | Closing is refused |
| Every issued material lot is reconciled | Closing is refused |
| Variance is 0 | An explanation is needed now, and the release stays blocked until QA reopens the lot and the figures agree |
| Yield is within the limits of the product | An explanation is needed, and a deviation before release |
| Shippers match the good quantity | An explanation is needed |

The person who closes the lot verifies the calculated yield and signs with a password. After that the batch takes no material, clearance or production. Only QA or Admin can reopen it, with a reason and a signature.

A yield **above** the upper limit is as serious as a low one: it points to a wrong count, a mix-up or units of another batch.

## 10. QA review and release

The quality unit reviews the complete record before any unit is shipped. An investigation covers other batches when they could be affected.

**In the app (Batch Record).** The release button works only when all of these pass: batch status, line clearance, production, in-process checks, shippers, materials, AQL, reconciliation, lot closing, closed deviations and CAPA, serialization, and a FINAL QA review that is newer than the lot closing.

**Outside the app.** QA also confirms:

- the master batch record version, and that every page and entry is complete
- printed specimens, in-process results and challenge tests
- cleaning, equipment log and environmental records
- QC results and certificates
- change controls and validation status
- reserve samples taken and stored

**The decision:** Release, Hold or Reject, with an e-signature. A person from production never releases a batch.

**After the release:** records are kept for at least one year after the expiry date of the batch, and reserve samples are kept for the same time; some OTC products have other periods. Yield, rejects, deviations and complaints go into the annual product review and into continued process verification.

## 11. Deviations: when to stop

Stop the line, separate the affected units and call QA when:

- a wrong or mixed product, label, leaflet or lot number is found
- a challenge test or an in-process check fails
- a label, carton or serial number count does not agree
- equipment works outside its qualified range, or its calibration has expired
- the exhaust or an enclosure fails on OEB 3 or higher, or potent product is spilled
- a step was skipped, or done by someone without training

Then: record what happened (**App: Deviations**), find the cause, decide on the affected units, define corrective and preventive actions (**App: CAPA**), and check later that they worked. A deviation closes only after all its CAPA actions.

## 12. Checklists

**Production supervisor: start of shift**

- [ ] Crew complete and trained for this product and OEB class
- [ ] Current batch record and SOPs at the line
- [ ] Exhaust, enclosures and PPE checked
- [ ] Line clearance approved by QA for this batch
- [ ] Material lots match the batch record, released and unexpired
- [ ] Code, lot and expiry verified on the first packs
- [ ] Challenge tests passed

**Production supervisor: end of batch**

- [ ] Line empty, last shipper counted and labelled
- [ ] Final quantities entered, run finished
- [ ] Rejects and samples counted, closed and labelled
- [ ] Every material lot exhausted, sealed and returned, destroyed or on hold
- [ ] Lot-coded labels and cartons destroyed with a witness
- [ ] All lots reconciled
- [ ] Variance and yield checked, lot closed and signed
- [ ] Line cleaned, log and status label completed

**QA**

- [ ] Line clearance checked at the line, not from the desk
- [ ] Material released before use
- [ ] Deviations assessed, with their effect on other batches
- [ ] CAPA closed, effectiveness recorded
- [ ] FINAL review done after the lot closing
- [ ] Release, Hold or Reject signed

**Validation**

- [ ] Equipment, process, cleaning and software in a validated state
- [ ] No open change control that affects this batch
- [ ] PPQ or trial batches run under an approved protocol
- [ ] Batch data added to the process trends
- [ ] Requalification dates checked

## 13. SOPs a site needs

| Topic | Owner | Related app tab |
|---|---|---|
| Document control and good documentation practice | QA | Audit Trail |
| Training and qualification of personnel | QA, production | Training |
| Receipt, sampling, storage and issue of packaging material | Warehouse, QA | Materials PMC |
| Line clearance | Production, QA | Line Clearance |
| Operation of each packaging line | Production | Production |
| In-process control and AQL sampling | Production, QA | In-Process Checks, AQL |
| Printing, coding and serialization | Production | Serialization, Labels |
| Handling of rejects, rework and waste | Production, EHS | Production |
| Shift handover | Production | Shift Handover |
| Return and destruction of leftover material | Warehouse, production | Materials PMC |
| Material reconciliation, yield and lot closing | Production | Lot Closing |
| Batch record review and release | QA | Batch Record |
| Deviation, investigation and CAPA | QA | Deviations, CAPA |
| Cleaning, equipment log and status labels | Production | Cleaning and OEB |
| OEB classification, containment, PPE and spill response | EHS | Cleaning and OEB |
| Exhaust and HVAC: checks, filter change, failure | Engineering, EHS | |
| Calibration and preventive maintenance | Engineering | |
| Validation, change control and requalification | Validation, QA | |
| User access, e-signatures, backup and restore | IT, QA | Users, E-Signatures |
| Reserve samples and record retention | QA, QC | |

## 14. What the app does not cover

PharmaPack QMS is a portfolio and training system. It is **not validated for GMP production**. These items need the site's own records:

- containment checks, exposure monitoring and PPE; the app holds only the OEB class of products and lines
- seal numbers of returned containers and witnessed destruction
- cleaning validation and residue limits, equipment status, calibration and maintenance
- in-process tests other than seal, print and count, such as the leak test result
- training material and tests, reserve samples, storage and transport conditions
- validation documents and change control
- distribution records, complaints and recall

## 15. Sources

- [21 CFR Part 211](https://www.ecfr.gov/current/title-21/chapter-I/subchapter-C/part-211), current good manufacturing practice for finished pharmaceuticals. Used here: 211.22 quality unit, 211.67 and 211.182 cleaning and equipment log, 211.100 procedures and deviations, 211.103 yield, 211.122, 211.125 and 211.130 labeling, issue, reconciliation and line inspection, 211.134 inspection of packed product, 211.170 reserve samples, 211.180 and 211.188 records, 211.192 review and investigation
- [FDA, Process Validation: General Principles and Practices](https://www.hhs.gov/guidance/sites/default/files/hhs-guidance-documents/FDA/Process-Validation--General-Principles-and-Practices.pdf), guidance, January 2011
- [3M, Occupational Exposure Banding bulletin](https://multimedia.3m.com/mws/media/2337850O/3m-psd-pharma-tech-bulletin-occupational-exposure-banding-emea-english-pdf-file.pdf) and [suggested containment strategy](https://multimedia.3m.com/mws/media/1734862O/suggested-containment-control-strategy-and-ppe-based-on-active-pharmaceutical-ingredient.pdf), for the ranges in section 3
- [ECA, difference between OEB and OEL](https://www.gmp-compliance.org/gmp-news/containment-what-is-the-difference-between-oeb-and-oel): the bands are company-defined
- [NIOSH, occupational exposure banding](https://www.cdc.gov/niosh/topics/oeb/): bands A to E

The control examples per band in section 3, the challenge tests and the checklists describe common practice. They are not quoted from a regulation. Regulations change: check the current text before you use it.
