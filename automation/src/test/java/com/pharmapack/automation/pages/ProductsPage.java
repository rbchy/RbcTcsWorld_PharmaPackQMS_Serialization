package com.pharmapack.automation.pages;

import org.openqa.selenium.WebDriver;

/** Product master: the yield limits of a product. */
public class ProductsPage extends BasePage {

    public ProductsPage(WebDriver driver) { super(driver); }

    public void setLimits(String productCode, String min, String max, String reason) {
        selectByText("yl-product", productCode + " - Limits Demo");
        type("yl-min", min);
        type("yl-max", max);
        type("yl-reason", reason);
        click("yl-save");
        sign();
    }

    public void waitForProductRow(String productCode, String text) {
        wait.until(d -> visible("product-table").findElements(org.openqa.selenium.By.tagName("tr")).stream()
                .anyMatch(r -> r.getText().contains(productCode) && r.getText().contains(text)));
    }
}
