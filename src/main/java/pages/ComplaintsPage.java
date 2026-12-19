package pages;

import data.Complaints;
import io.qameta.allure.Step;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import utilities.ConfigReader;
import utils.Assertions;

// The complaint form opens from the records of other modules, and the saved complaints are listed here by stage
public class ComplaintsPage extends BasePage<ComplaintsPage> {

    private static final String NAME_EN_FIELD = "Name (English)";
    private static final String NAME_AR_FIELD = "Name (Arabic)";
    private static final String USER_FIELD = "Assigned User";
    private static final String STAGE_FIELD = "Select Stage";
    private static final String PRIORITY_FIELD = "Priority";
    private static final String DETAILS_EN_FIELD = "Details (English)";
    private static final String DETAILS_AR_FIELD = "Details (Arabic)";
    private static final List<String> FIELDS = List.of(NAME_EN_FIELD, NAME_AR_FIELD, USER_FIELD, STAGE_FIELD,
            PRIORITY_FIELD, DETAILS_EN_FIELD, DETAILS_AR_FIELD);

    private static final String ENGLISH_ONLY_MESSAGE = "This field must contain only English letters, numbers";
    private static final String ARABIC_ONLY_MESSAGE = "This field must contain only Arabic letters, numbers";
    private static final String CREATED_MESSAGE = "Created successfully";

    private static final String VISITOR_LOG_TYPE = "visitor_gate_log";
    private static final String VISITOR_LOG_LABEL = "Visit Log Reports";
    private static final String CARD_ID_PREFIX = "complaint_";

    private final WebDriverWait wait;

    public ComplaintsPage(WebDriver driver) {
        super(driver);
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    // Locators: Complaint cards

    private static final String CARD = "//div[starts-with(@id,'" + CARD_ID_PREFIX + "')]";

    private final By anyCard = By.xpath(CARD);

    private By cardsByName(String name) {
        return By.xpath(CARD + "[.//h4[normalize-space()='" + name + "']]");
    }

    private static String card(String id) {
        return "//div[@id='" + CARD_ID_PREFIX + id + "']";
    }

    private By cardName(String id) {
        return By.xpath(card(id) + "//h4");
    }

    private By cardStage(String id) {
        return By.xpath(card(id) + "/ancestor::div[contains(@class,'stage-cont')][1]"
                + "//h5[contains(@class,'stage-title')]");
    }

    private By cardMenuBtn(String id) {
        return By.xpath(card(id) + "//i[contains(@class,'mdi-dots-horizontal')]");
    }

    private final By deleteMenuItem = By.xpath("//div[contains(@class,'v-overlay--active')]"
            + "//div[contains(@class,'actions_item')][normalize-space()='Delete']");

    private final By deletePopup = By.cssSelector(".swal2-popup");

    private final By confirmDeleteBtn = By.cssSelector(".swal2-confirm");

    // Navigation

    // The cards of every stage are loaded by one request
    @Step("Open Complaints page")
    public ComplaintsPage open() {
        driver.get(ConfigReader.get("baseUrl"));
        openComplaints();
        new WebDriverWait(driver, Duration.ofSeconds(30)).withMessage("No complaint was loaded")
                .until(ExpectedConditions.presenceOfElementLocated(anyCard));
        return this;
    }

    // Form

    @Step("Fill complaint form: {reference}")
    public ComplaintsPage fillForm(Complaints data, String reference) {
        typeText(textField(NAME_EN_FIELD), name(data, reference));
        typeText(textField(NAME_AR_FIELD), data.NAME_AR + " " + reference.split(" ")[0]);
        selectFromDropdown(USER_FIELD, data.ASSIGNED_USER);
        selectFromDropdown(STAGE_FIELD, data.STAGE);
        selectFromDropdown(PRIORITY_FIELD, data.PRIORITY);
        typeText(textField(DETAILS_EN_FIELD), data.DETAILS_EN);
        typeText(textField(DETAILS_AR_FIELD), data.DETAILS_AR);
        return this;
    }

    // The message is checked because the form closes even if the complaint is not saved
    @Step("Save complaint")
    public ComplaintsPage saveForm() {
        clickSaveButton();
        waitForSuccessMessage(CREATED_MESSAGE);
        return this;
    }

    // Complaints

    // The reference makes the name unique, so a test only ever finds its own complaint
    public static String name(Complaints data, String reference) {
        return data.NAME_EN + " " + reference;
    }

    @Step("Get IDs of complaints: {name}")
    public List<String> getComplaintIds(String name) {
        return driver.findElements(cardsByName(name)).stream()
                .map(card -> card.getDomAttribute("id").substring(CARD_ID_PREFIX.length())).toList();
    }

    @Step("Open complaint and read its saved data: {id}")
    private Map<?, ?> openAndReadComplaint(String id) {
        return readResponse("/complaints/" + id, () -> click(cardName(id)));
    }

    // Moves the complaint to the trash. The name in the confirmation is checked before anything is deleted
    @Step("Delete complaint {id}: {name}")
    public ComplaintsPage deleteComplaint(String id, String name) {
        click(cardMenuBtn(id));
        clickInOverlay(deleteMenuItem);
        WebElement popup = wait.until(ExpectedConditions.visibilityOfElementLocated(deletePopup));
        Assertions.myAssertTrue(popup.getText().contains(name),
                "The confirmation is not about complaint " + name + ": " + popup.getText());
        wait.until(ExpectedConditions.elementToBeClickable(confirmDeleteBtn)).click();
        wait.withMessage("Complaint " + id + " is still listed after deleting it")
                .until(d -> !getComplaintIds(name).contains(id));
        return this;
    }

    @Step("Delete the complaints of a failed test: {name}")
    public ComplaintsPage openAndDeleteComplaints(String name) {
        for (String id : open().getComplaintIds(name)) {
            deleteComplaint(id, name);
        }
        return this;
    }

    // Assertions and Validations

    // Needs an empty form. It is closed without being saved
    @Step("Verify every field is required and only accepts its own language")
    public ComplaintsPage verifyFormValidation(Complaints data) {
        clickSaveButton();
        FIELDS.forEach(this::verifyFieldIsRequired);

        typeText(textField(NAME_EN_FIELD), data.NAME_AR);
        typeText(textField(NAME_AR_FIELD), data.NAME_EN);
        typeText(textField(DETAILS_EN_FIELD), data.DETAILS_AR);
        typeText(textField(DETAILS_AR_FIELD), data.DETAILS_EN);
        clickSaveButton();
        verifyValidationMessage(NAME_EN_FIELD, ENGLISH_ONLY_MESSAGE);
        verifyValidationMessage(NAME_AR_FIELD, ARABIC_ONLY_MESSAGE);
        verifyValidationMessage(DETAILS_EN_FIELD, ENGLISH_ONLY_MESSAGE);
        verifyValidationMessage(DETAILS_AR_FIELD, ARABIC_ONLY_MESSAGE);
        closeDialog();
        return this;
    }

    @Step("Verify no complaint is named: {name}")
    public ComplaintsPage verifyNotListed(String name) {
        List<String> ids = getComplaintIds(name);
        Assertions.myAssertTrue(ids.isEmpty(), "Complaints named " + name + " are listed: " + ids);
        return this;
    }

    // Returns the ID of the only complaint with the name
    @Step("Verify one complaint is listed in {stage}: {name}")
    public String verifyListedOnce(String name, String stage, String priority) {
        List<String> ids = getComplaintIds(name);
        Assertions.myAssertTrue(ids.size() == 1, "Expected one complaint named " + name + " but found " + ids);
        String id = ids.get(0);
        // The title of a stage is followed by its number of complaints
        String shownStage = driver.findElement(cardStage(id)).getText().replaceAll("\\s*\\d+$", "").trim();
        Assertions.myAssertTrue(shownStage.equals(stage),
                "Complaint " + id + " should be in " + stage + " but is in " + shownStage);
        String text = driver.findElement(By.xpath(card(id))).getText();
        Assertions.myAssertTrue(text.contains(priority) && text.contains(VISITOR_LOG_LABEL),
                "Complaint " + id + " does not show " + priority + " and " + VISITOR_LOG_LABEL + ": " + text);
        return id;
    }

    // The linked log is not displayed by ID, and the plate could belong to another log of the same vehicle
    @Step("Verify complaint {id} is linked to visitor log {logId}")
    public ComplaintsPage verifyLinkedToVisitorLog(String id, String logId) {
        verifyLinkedLog(id, openAndReadComplaint(id), logId);
        return this;
    }

    private static void verifyLinkedLog(String id, Map<?, ?> complaint, String logId) {
        String type = readValue(complaint, "related", "type");
        String relatedId = readValue(complaint, "related", "data", "id");
        Assertions.myAssertTrue(type.equals(VISITOR_LOG_TYPE) && relatedId.equals(logId),
                "Complaint " + id + " should be linked to visitor log " + logId + " but is linked to " + type + " "
                        + relatedId);
    }

    @Step("Verify saved data of complaint {id}")
    public ComplaintsPage verifySavedComplaint(String id, String logId, Complaints data) {
        Map<?, ?> complaint = openAndReadComplaint(id);
        verifyLinkedLog(id, complaint, logId);
        // Only the names, because the saved users also have their contact details
        List<String> users = ((List<?>) complaint.get("assigners")).stream()
                .map(user -> readValue((Map<?, ?>) user, "name")).toList();
        Assertions.myAssertTrue(users.equals(List.of(data.ASSIGNED_USER)),
                "Complaint " + id + " should only be assigned to " + data.ASSIGNED_USER + " but found: " + users);
        Assertions.myAssertTrue(readValue(complaint, "translation_details", "en").equals(data.DETAILS_EN)
                        && readValue(complaint, "translation_details", "ar").equals(data.DETAILS_AR),
                "Incorrect details of complaint " + id + ": " + complaint.get("translation_details"));
        return this;
    }
}
