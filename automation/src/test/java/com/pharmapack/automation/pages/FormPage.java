package com.pharmapack.automation.pages;

import org.openqa.selenium.*;

/** Any form of the app, found as a user finds it: by the words on its button and its labels. */
public class FormPage extends BasePage {

    private final String button;

    public FormPage(WebDriver driver, String button) {
        super(driver);
        this.button = button;
    }

    /** Fills a text, number or date field, or picks the option with that text, or else the first one that contains it. */
    public void fill(String label, String value) {
        WebElement field = find("//label[starts-with(normalize-space(.), '" + label + "')]//*[self::input or self::select]");
        scrollIntoView(field);
        if (field.getTagName().equals("select")) {
            wait.until(d -> field.findElements(By.tagName("option")).stream().anyMatch(o -> o.getText().contains(value)));
            set(field, "(Array.from(e.options).find(o => o.text.trim() === v) || Array.from(e.options).find(o => o.text.includes(v))).value", value);
        } else if (field.getAttribute("type").startsWith("date")) {
            set(field, "v", value); // typing into a date field depends on the language of the browser
        } else {
            field.clear();
            field.sendKeys(value);
        }
    }

    public java.util.List<String> options(String label) {
        return find("//label[starts-with(normalize-space(.), '" + label + "')]//select").findElements(By.tagName("option")).stream().map(o -> o.getText().trim()).toList();
    }

    public void press() { click(find("//button[normalize-space(.)='" + button + "']")); }

    public void waitForFieldError(String text) { wait.until(d -> find("").getText().contains(text)); }

    private WebElement find(String inside) {
        By form = By.xpath("//form[.//button[normalize-space(.)='" + button + "']]" + inside);
        return wait.until(org.openqa.selenium.support.ui.ExpectedConditions.visibilityOfElementLocated(form));
    }

    /** Through the native setter, so React notices the change. */
    private void set(WebElement field, String value, String text) {
        ((JavascriptExecutor) driver).executeScript("const e = arguments[0], v = arguments[1];"
                + "Object.getOwnPropertyDescriptor(Object.getPrototypeOf(e), 'value').set.call(e, " + value + ");"
                + "e.dispatchEvent(new Event(e.tagName === 'SELECT' ? 'change' : 'input', { bubbles: true }));", field, text);
    }
}
