package com.pharmapack.automation.pages;

import org.openqa.selenium.WebDriver;

/** Header + left/top navigation that every logged-in screen shares. */
public class AppShell extends BasePage {

    public AppShell(WebDriver driver) { super(driver); }

    public boolean isLoaded() { return visible("nav-dashboard").isDisplayed() && visible("logout").isDisplayed(); }

    /** tab = the visible tab name, e.g. "Serialization", "Audit Trail". */
    public void goTo(String tab) {
        String id = "nav-" + tab.toLowerCase().replaceAll("\\s+", "-");
        // The menu can re-wrap while the page settles after login, so a click may land beside the button: check and repeat.
        wait.until(d -> {
            if (!isActive(id)) click(id);
            return isActive(id);
        });
    }

    private boolean isActive(String id) { return "page".equals(visible(id).getAttribute("aria-current")); }

    public void logout() { click("logout"); }

    public String notice() { return visible("notice").getText().trim(); }

    /** Shown in place of a form that the role of the user may not send. */
    public void waitForRoleNote(String text) { wait.until(d -> visible("role-note").getText().contains(text)); }
}
