package com.pharmapack.automation.pages;

import org.openqa.selenium.WebDriver;

/** Digital Batch Record: one batch, its release checklist and the release button. */
public class BatchRecordPage extends BasePage {

    public BatchRecordPage(WebDriver driver) { super(driver); }

    public void open(String batchNumber) {
        selectByText("dbr-batch", batchNumber);
        visible("dbr");
    }

    /** PASS, FAIL or NOT_APPLICABLE */
    public String checkStatus(String code) { return visible("check-" + code).getAttribute("data-status"); }

    public void typeReason(String reason) { type("dbr-reason", reason); }

    public void release(String reason) {
        typeReason(reason);
        click("dbr-release");
        sign();
    }

    public boolean releaseEnabled() { return visible("dbr-release").isEnabled(); }
}
