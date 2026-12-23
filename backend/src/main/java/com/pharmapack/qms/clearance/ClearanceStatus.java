package com.pharmapack.qms.clearance;

/** FAILED: an item did not pass, so the line must be cleared again. PENDING waits for QA, who approves or rejects it. */
public enum ClearanceStatus { FAILED, PENDING, APPROVED, REJECTED }
