package com.pharmapack.automation.pages;

import org.openqa.selenium.*;

import java.util.List;

/** The tables of the open tab. */
public class ListPage extends BasePage {

    public ListPage(WebDriver driver) { super(driver); }

    /** Waits for one row that holds every text; the list reloads after a save. */
    public void waitForRow(List<String> texts) {
        wait.until(d -> {
            try {
                return d.findElements(By.cssSelector("tbody tr")).stream().map(WebElement::getText).anyMatch(row -> texts.stream().allMatch(row::contains));
            } catch (StaleElementReferenceException reloading) { return false; }
        });
    }
}
