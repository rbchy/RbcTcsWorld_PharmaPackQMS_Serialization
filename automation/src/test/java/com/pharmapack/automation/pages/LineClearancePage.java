package com.pharmapack.automation.pages;

import org.openqa.selenium.*;

import java.util.List;

/** Line clearance: answer the checklist, then approve as a second person. */
public class LineClearancePage extends BasePage {

    public LineClearancePage(WebDriver driver) { super(driver); }

    public void performAllPass(String batchNumber, String line) {
        selectByText("lc-batch", batchNumber);
        selectByText("lc-line", line);
        visible("lc-checklist");
        List<WebElement> pass = driver.findElements(By.cssSelector("[data-testid^='lc-pass-']"));
        pass.forEach(this::click);
        click("lc-submit");
    }

    public void approveNewest(String reason) {
        type("lc-reason", reason);
        click("lc-approve");
        sign();
    }

    public void waitForNotice(String text) {
        wait.until(d -> all("notice").stream().anyMatch(n -> n.getText().contains(text)));
    }
}
