package com.pharmapack.automation.pages;

import org.openqa.selenium.WebDriver;

import java.util.List;

/** Training: choose a course, choose the people, sign once. */
public class TrainingPage extends BasePage {

    public TrainingPage(WebDriver driver) { super(driver); }

    public void trainEveryoneInEverything(String day) {
        FormPage form = new FormPage(driver, "Save training and sign");
        wait.until(d -> form.options("Course").size() > 1);
        List<String> courses = form.options("Course").stream().filter(c -> !c.equals("Select")).toList();
        for (String course : courses) {
            form.fill("Course", course);
            form.fill("Trained on", day);
            click("tr-all");
            form.press();
            sign();
            wait.until(d -> all("notice").stream().anyMatch(n -> n.getText().contains(course.split(" ")[0])));
        }
    }
}
