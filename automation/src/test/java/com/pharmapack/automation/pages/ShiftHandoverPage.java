package com.pharmapack.automation.pages;

import org.openqa.selenium.WebDriver;

/** Shift handover: hand a running run over, or accept it as the next shift. */
public class ShiftHandoverPage extends BasePage {

    public ShiftHandoverPage(WebDriver driver) { super(driver); }

    public void handOver(String runLabel, String fromShift, String toShift, String openIssues) {
        selectByText("sh-run", runLabel);
        selectByText("sh-from", fromShift);
        selectByText("sh-to", toShift);
        type("sh-issues", openIssues);
        click("sh-submit");
        sign();
    }

    public void acceptNewest() {
        click("sh-accept");
        sign();
    }
}
