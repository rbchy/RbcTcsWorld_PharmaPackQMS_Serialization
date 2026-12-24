package com.pharmapack.automation.steps;

import com.pharmapack.automation.pages.*;
import com.pharmapack.automation.ui.DriverManager;
import io.cucumber.java.en.*;

import static org.junit.jupiter.api.Assertions.*;

/** UI steps for the integrated-platform screens; UiSteps starts and stops the browser. */
public class PlatformUiSteps {

    private String lotNumber;

    private MaterialsPmcPage pmc() { return new MaterialsPmcPage(DriverManager.get()); }
    private LineClearancePage lineClearance() { return new LineClearancePage(DriverManager.get()); }
    private BatchRecordPage record() { return new BatchRecordPage(DriverManager.get()); }

    @Given("I open the {string} tab")
    public void openTab(String tab) { new AppShell(DriverManager.get()).goTo(tab); }

    @When("I receive {int} of material {string} from supplier {string}")
    public void receive(int quantity, String material, String supplier) {
        lotNumber = "UI-" + System.currentTimeMillis();
        pmc().receive(material, supplier, lotNumber, quantity);
        assertTrue(pmc().waitForNotice("QUARANTINE"));
        pmc().choose(lotNumber);
    }

    @Then("the lot cannot be issued")
    public void cannotIssue() { assertFalse(pmc().issueOffered(), "A quarantined lot must not offer Issue"); }

    @When("the lot passes inspection and is released")
    public void passAndRelease() {
        pmc().inspectAsPassed();
        assertTrue(pmc().waitForNotice("Inspection recorded"));
        pmc().release("Meets specification");
    }

    @Then("the lot can be issued")
    public void canIssue() { pmc().waitForIssueForm(); }

    @When("I clear {string} for batch {string}")
    public void clearLine(String line, String batchNumber) {
        lineClearance().performAllPass(batchNumber, line);
        lineClearance().waitForNotice("waiting for QA");
    }

    @When("I approve the newest line clearance")
    public void approveClearance() { lineClearance().approveNewest("Checked at the line"); }

    @When("I hand the run of batch {string} on {string} over from {string} to {string}")
    public void handOver(String batchNumber, String line, String from, String to) {
        new ShiftHandoverPage(DriverManager.get()).handOver(batchNumber + " on " + line, from, to, "None");
    }

    @When("I accept the newest handover")
    public void acceptHandover() { new ShiftHandoverPage(DriverManager.get()).acceptNewest(); }

    @When("I log shippers for {string} at {string} up to number {int}")
    public void logShippers(String shift, String checkpoint, int last) { new ShipperPage(DriverManager.get()).log(shift, checkpoint, last); }

    @Then("the next shipper number is {string}")
    public void nextShipper(String number) { new ShipperPage(DriverManager.get()).waitForFirstNumber(number); }

    @When("I enter {int} starting and {int} unused units")
    public void enterUnits(int starting, int unused) { new LotClosingPage(DriverManager.get()).enter(starting, unused); }

    @Then("the live yield shows {string}")
    public void liveYield(String text) { new LotClosingPage(DriverManager.get()).waitForYield(text); }

    @When("I close the lot")
    public void closeLot() { new LotClosingPage(DriverManager.get()).close(); }

    @When("I sign on screen with the password {string}")
    public void signOnScreen(String password) { new LotClosingPage(DriverManager.get()).sign(password); }

    @Then("the signature is refused on screen")
    public void signatureRefused() { new LotClosingPage(DriverManager.get()).waitForRefusedSignature(); }

    @When("I replace the password {string} by {string}")
    public void replacePassword(String current, String next) { new LoginPage(DriverManager.get()).chooseNewPassword(current, next); }

    /** The group form: one signed session per course. */
    @When("every employee is trained in every course since {string} on screen")
    public void trainEveryone(String day) { new TrainingPage(DriverManager.get()).trainEveryoneInEverything(day); }

    @Then("the screen says {string} instead of the form")
    public void roleNote(String text) { new AppShell(DriverManager.get()).waitForRoleNote(text); }

    @Then("the form {string} offers only {string} as {string}")
    public void onlyOption(String button, String option, String label) {
        assertEquals(java.util.List.of(option), new FormPage(DriverManager.get(), button).options(label));
    }

    private LabelsPage labels() { return new LabelsPage(DriverManager.get()); }

    @When("I make shipper labels up to number {int}")
    public void makeLabels(int last) { labels().makeShipperLabels(last); }

    @Then("the preview shows a barcode for number {string}")
    public void preview(String number) {
        assertTrue(labels().previewCode().endsWith("-" + number), "Preview code was " + labels().previewCode());
        assertTrue(labels().barsInPreview() > 20, "The preview has no barcode");
    }

    @When("I check the label in the preview")
    public void checkPreview() { labels().check(labels().previewCode()); }

    @Then("the check says {string}")
    public void checkSays(String text) { labels().waitForScan(text); }

    @When("I choose the report {string}")
    public void chooseReport(String report) { new ReportsPage(DriverManager.get()).choose(report); }

    @Then("the report shows the column {string}")
    public void reportColumn(String name) { new ReportsPage(DriverManager.get()).waitForColumn(name); }

    @When("I download the report")
    public void downloadReport() { new ReportsPage(DriverManager.get()).download(); }

    @Then("I see the notice {string}")
    public void seeNotice(String text) { lineClearance().waitForNotice(text); }

    @When("I log out")
    public void logOut() { new AppShell(DriverManager.get()).logout(); }

    @When("I open the batch record of {string}")
    public void openRecord(String batchNumber) { record().open(batchNumber); }

    @Then("the release check {string} is {string}")
    public void releaseCheck(String code, String status) { assertEquals(status, record().checkStatus(code)); }

    @When("I make a demo batch to release myself")
    public void makeDemo() { new DashboardPage(DriverManager.get()).makeDemoToRelease(); }

    @When("I release the open batch record")
    public void releaseRecord() { record().release("Shown in the presentation"); }

    @Then("the batch cannot be released")
    public void cannotRelease() {
        record().typeReason("Trying to release early");
        assertFalse(record().releaseEnabled(), "Release must stay disabled while a check fails");
    }
}
