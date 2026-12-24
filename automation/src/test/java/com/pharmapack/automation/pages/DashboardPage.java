package com.pharmapack.automation.pages;

import org.openqa.selenium.WebDriver;

/** The start screen, with the demo batch for administrators. */
public class DashboardPage extends BasePage {

    public DashboardPage(WebDriver driver) { super(driver); }

    /** Leaves the browser in the record of the new batch. */
    public void makeDemoToRelease() {
        click("demo-open");
        visible("dbr");
    }
}
