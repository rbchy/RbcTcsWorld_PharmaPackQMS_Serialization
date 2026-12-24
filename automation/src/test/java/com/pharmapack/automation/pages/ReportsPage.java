package com.pharmapack.automation.pages;

import org.openqa.selenium.WebDriver;

/** Reports Centre: choose a report, read it on screen, download it. */
public class ReportsPage extends BasePage {

    public ReportsPage(WebDriver driver) { super(driver); }

    public void choose(String report) { selectByText("report-type", report); }

    public void waitForColumn(String name) { wait.until(d -> visible("report-table").getText().contains(name)); }

    public void download() { click("report-download"); }
}
