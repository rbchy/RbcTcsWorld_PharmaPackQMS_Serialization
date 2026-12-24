package com.pharmapack.automation.pages;

import org.openqa.selenium.WebDriver;

/** Lot closing: enter starting and unused units, read the live yield, close. */
public class LotClosingPage extends BasePage {

    public LotClosingPage(WebDriver driver) { super(driver); }

    public void choose(String batchNumber) { selectByText("lot-batch", batchNumber); }

    public void enter(int starting, int unused) {
        type("lot-starting", String.valueOf(starting));
        type("lot-unused", String.valueOf(unused));
    }

    public void waitForYield(String text) { wait.until(d -> visible("lot-yield").getText().contains(text)); }

    public void waitForRefusedSignature() { visible("sign-error"); }

    /** Opens the signature dialog. */
    public void close() { click("lot-close"); }
}
