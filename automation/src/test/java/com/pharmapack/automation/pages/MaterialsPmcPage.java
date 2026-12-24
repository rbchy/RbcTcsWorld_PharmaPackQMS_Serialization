package com.pharmapack.automation.pages;

import org.openqa.selenium.WebDriver;

/** Packaging Material Control: receive a lot, inspect it, release it. */
public class MaterialsPmcPage extends BasePage {

    public MaterialsPmcPage(WebDriver driver) { super(driver); }

    public void receive(String material, String supplier, String lotNumber, int quantity) {
        selectByText("pmc-material", material);
        selectByText("pmc-supplier", supplier);
        type("pmc-lot-number", lotNumber);
        type("pmc-quantity", String.valueOf(quantity));
        click("pmc-receive");
    }

    public void choose(String lotNumber) { selectByText("pmc-lot", lotNumber); }

    public void inspectAsPassed() {
        click("pmc-coa");
        click("pmc-inspect");
    }

    public void release(String reason) {
        type("pmc-reason", reason);
        click("pmc-release");
        sign();
    }

    /** The issue form exists only for a RELEASED lot. */
    public boolean issueOffered() { return isShown("pmc-issue"); }

    /** Waits until the notice shows this text, then returns true; times out otherwise. */
    public boolean waitForNotice(String text) {
        return wait.until(d -> all("notice").stream().anyMatch(n -> n.getText().contains(text)));
    }

    public void waitForIssueForm() { visible("pmc-issue"); }
}
