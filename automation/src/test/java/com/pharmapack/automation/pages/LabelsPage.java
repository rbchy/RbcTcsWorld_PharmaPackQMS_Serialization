package com.pharmapack.automation.pages;

import org.openqa.selenium.*;

/** Labels: make shipper labels, read the preview, check a code. */
public class LabelsPage extends BasePage {

    public LabelsPage(WebDriver driver) { super(driver); }

    public void choose(String batchNumber) { selectByText("lb-batch", batchNumber); }

    public void makeShipperLabels(int last) {
        type("lb-last", String.valueOf(last));
        click("lb-make");
    }

    /** The human-readable code below the barcode of the preview. */
    public String previewCode() { return visible("lb-preview").findElement(By.cssSelector(".label__code")).getText().trim(); }

    public int barsInPreview() { return visible("lb-preview").findElements(By.cssSelector("svg rect")).size(); }

    public void check(String code) {
        type("lb-scan", code);
        click("lb-check");
    }

    public void waitForScan(String text) { wait.until(d -> visible("lb-scan-result").getText().contains(text)); }
}
