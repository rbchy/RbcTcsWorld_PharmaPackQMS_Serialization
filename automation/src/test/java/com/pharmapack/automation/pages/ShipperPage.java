package com.pharmapack.automation.pages;

import org.openqa.selenium.WebDriver;

/** Shipper tracking: packing plan, then the last shipper number at each checkpoint. */
public class ShipperPage extends BasePage {

    public ShipperPage(WebDriver driver) { super(driver); }

    public void choose(String batchNumber) { selectByText("sp-batch", batchNumber); }

    public void log(String shift, String checkpoint, int lastNumber) {
        selectByText("sp-shift", shift);
        selectByText("sp-hour", checkpoint);
        type("sp-last", String.valueOf(lastNumber));
        click("sp-submit");
    }

    /** Waits until the screen offers this first number. */
    public void waitForFirstNumber(String number) { wait.until(d -> number.equals(visible("sp-first").getText().trim())); }
}
