package pages;

import api.SaudiPlate;
import data.Permits;
import io.qameta.allure.Step;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import utilities.ConfigReader;
import utils.Assertions;
import utils.TextUtils;

public class PermitsPage extends BasePage<PermitsPage> {

    // Field labels as displayed in the Add Permit form
    public static final String PLATE_ARABIC_FIELD = "Plate Number (Arabic)";
    public static final String PLATE_ENGLISH_FIELD = "Plate Number (English)";
    public static final String VEHICLE_TYPE_FIELD = "Vehicle Type";
    public static final String PROJECT_FIELD = "Project";
    public static final String START_DATE_FIELD = "Start Date";
    public static final String END_DATE_FIELD = "End Date";
    private static final String TYPE_FIELD = "Type";

    // Value format of the Start/End Date inputs, e.g. "2026-11-22 16:45"
    private static final DateTimeFormatter DATE_TIME_VALUE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // Date part of a calendar day aria-label, e.g. "November 1, 2026"
    private static final DateTimeFormatter DAY_ARIA_LABEL_FORMAT =
            DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);
    private static final Pattern DAY_ARIA_LABEL_DATE =
            Pattern.compile("[A-Za-z]+ \\d{1,2}, \\d{4}$");

    private static final String SEARCH_FINISHED_SCRIPT =
            "const request = performance.getEntriesByType('resource')"
                    + ".filter(e => e.name.includes('/visitors?') && e.name.includes(arguments[0])).pop();"
                    + "return !!request && request.responseStatus === 200"
                    + " && !document.querySelector('.v-data-table-rows-loading')"
                    + " && !!document.querySelector('tbody tr td:nth-child(2), tr.v-data-table-rows-no-data');";

    private static final int ARABIC_PLATE_GROUP = 1;
    private static final int ENGLISH_PLATE_GROUP = 2;
    private static final int MAX_MONTH_NAVIGATIONS = 240;

    // Validity of the permits created by the helpers: from today to the last day of the month
    private static final LocalTime PERMIT_START_TIME = LocalTime.of(8, 30);
    private static final LocalTime PERMIT_END_TIME = LocalTime.of(23, 45);

    private final WebDriverWait wait;
    private WebElement permitForm;

    public PermitsPage(WebDriver driver) {
        super(driver);
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    // Locators: Form

    private final By addPermitBtn = By.xpath("//p[.='Add']");

    private final By permitFormLocator =
            By.xpath("//div[contains(@class,'v-dialog')]//form[contains(@class,'v-form')]");

    private final By vehicleTypeInput =
            By.xpath("//div[contains(@class,'v-dialog')]//input[@placeholder='Vehicle Type']");

    private final By driverInput =
            By.xpath("//div[contains(@class,'v-dialog')]//input[@placeholder='Driver']");

    private final By visitReasonInput =
            By.xpath("//div[contains(@class,'v-dialog')]//textarea[@placeholder='Reason for visit']");

    private final By startDateInput =
            By.xpath("//input[@placeholder='Start Date' and @readonly]");

    private final By endDateInput =
            By.xpath("//input[@placeholder='End Date' and @readonly]");

    private final By closeFormBtn =
            By.xpath("//div[contains(@class,'v-dialog')]//button[normalize-space()='Close']");

    // Column that wraps a form field (label, input and validation message)
    private String fieldColumn(String fieldLabel) {
        return "//div[contains(@class,'v-dialog')]"
                + "//div[contains(@class,'field-label') and normalize-space()='" + fieldLabel + "']"
                + "/ancestor::div[contains(@class,'v-col')][1]";
    }

    private By selectField(String fieldLabel) {
        return By.xpath(fieldColumn(fieldLabel) + "//div[@role='combobox']");
    }

    private By selectedValue(String fieldLabel) {
        return By.xpath(fieldColumn(fieldLabel) + "//*[contains(@class,'v-select__selection-text')]");
    }

    private By validationMessage(String fieldLabel) {
        return By.xpath(fieldColumn(fieldLabel) + "//div[contains(@class,'v-messages__message')]");
    }

    private By dropdownOption(String optionText) {
        return By.xpath(
                "//div[contains(@class,'v-overlay--active')]"
                        + "//div[@role='option'][normalize-space()='" + optionText + "']");
    }

    // group 1 = Arabic plate, group 2 = English plate
    private By getPlateInput(String inputMode, int character, int group) {
        return By.xpath(
                "(//input[@aria-label='Please enter OTP character "
                        + character
                        + "' and @inputmode='"
                        + inputMode
                        + "'])[" + group + "]"
        );
    }

    // Locators: Date/Time Picker

    private final By pickerContainer = By.cssSelector(".picker-container");

    private final By nextMonthBtn =
            By.cssSelector(".picker-container [data-testid='next-month']");

    private final By previousMonthBtn =
            By.cssSelector(".picker-container [data-testid='prev-month']");

    // Day buttons exist only for days of the displayed month (enabled or disabled)
    private final By displayedMonthDay =
            By.cssSelector(".picker-container .v-date-picker-month__day-btn[aria-label]");

    private final By confirmDateButton = By.xpath(
            "//div[contains(@class,'picker-container')]"
                    + "//div[contains(@class,'picker-actions')]"
                    + "//button[normalize-space()='Confirm']");

    private final By cancelDateButton = By.xpath(
            "//div[contains(@class,'picker-container')]"
                    + "//div[contains(@class,'picker-actions')]"
                    + "//button[normalize-space()='Cancel']");

    private By calendarDayButton(LocalDate date) {
        return By.xpath(
                "//div[contains(@class,'picker-container')]"
                        + "//button[contains(@class,'v-date-picker-month__day-btn')"
                        + " and contains(@aria-label, ', " + date.format(DAY_ARIA_LABEL_FORMAT) + "')]");
    }

    private By calendarDay(LocalDate date) {
        return By.xpath(
                "//div[contains(@class,'picker-container')]"
                        + "//button[contains(@class,'v-date-picker-month__day-btn')"
                        + " and contains(@aria-label, ', " + date.format(DAY_ARIA_LABEL_FORMAT) + "')]"
                        + "/parent::div");
    }

    // Exact class token match: 'time-input' must not match the 'time-inputs' wrapper
    private By timeInput(String label) {
        return By.xpath(
                "//div[contains(@class,'picker-container')]"
                        + "//div[contains(concat(' ',normalize-space(@class),' '),' time-input ')]"
                        + "[.//label[normalize-space()='" + label + "']]//input");
    }

    // Locators: Table & Pop-ups

    private final By noDataRow = By.cssSelector("tr.v-data-table-rows-no-data");

    private final By errorPopup = By.cssSelector(".swal2-popup.swal2-icon-error");

    private final By popupConfirmBtn = By.cssSelector(".swal2-confirm");

    private String permitRow(SaudiPlate plate) {
        return "//tbody//tr[td[2]"
                + "[.//span[normalize-space()='" + englishLetters(plate) + "']]"
                + "[.//span[normalize-space()='" + plate.getPlateNumber() + "']]]";
    }

    // Table that finished loading (data rows or the no-data row) without the permit
    private By loadedTableWithoutPermit(SaudiPlate plate) {
        return By.xpath("//tbody[not(" + permitRow(plate).replaceFirst("//tbody", ".") + ")]"
                + "[.//tr[td[2] or contains(@class,'v-data-table-rows-no-data')]]");
    }

    private By permitRowLocator(SaudiPlate plate) {
        return By.xpath(permitRow(plate));
    }

    private By permitCell(SaudiPlate plate, int column) {
        return By.xpath(permitRow(plate) + "/td[" + column + "]");
    }

    private By permitDeleteBtn(SaudiPlate plate) {
        return By.xpath(permitRow(plate) + "//button[contains(@class,'delete')]");
    }

    private By permitEditBtn(SaudiPlate plate) {
        return By.xpath(permitRow(plate) + "//button[contains(@class,'edit')]");
    }

    // Plate Helpers

    private static String englishLetters(SaudiPlate plate) {
        return plate.getPlateEn().split(" ")[1];
    }

    private static String arabicLettersInInputOrder(SaudiPlate plate) {
        return new StringBuilder(plate.getPlateAr().split(" ")[0]).reverse().toString();
    }

    private static boolean sameCharacter(String current, char expected) {
        if (current.length() != 1) {
            return false;
        }
        char actual = current.charAt(0);
        if (Character.isDigit(actual) && Character.isDigit(expected)) {
            // Arabic plate inputs display Arabic-Indic digits
            return Character.getNumericValue(actual) == Character.getNumericValue(expected);
        }
        return actual == expected;
    }

    private void typePlateCharacter(By input, char character) {
        WebElement element = wait.until(ExpectedConditions.elementToBeClickable(input));
        String current = element.getDomProperty("value");

        if (current != null && sameCharacter(current, character)) {
            return;
        }
        if (current != null && !current.isEmpty()) {
            element.clear();
        }
        element.sendKeys(String.valueOf(character));
    }

    private void enterPlateNumbers(String number, int group) {
        for (int i = 0; i < number.length(); i++) {
            typePlateCharacter(getPlateInput("numeric", i + 1, group), number.charAt(i));
        }
    }

    private void enterPlateLetters(String letters, int group) {
        for (int i = 0; i < letters.length(); i++) {
            typePlateCharacter(getPlateInput("text", i + 1, group), letters.charAt(i));
        }
    }

    private String readPlateInputs(String inputMode, int count, int group) {
        StringBuilder value = new StringBuilder();
        for (int i = 1; i <= count; i++) {
            String character = driver.findElement(getPlateInput(inputMode, i, group)).getDomProperty("value");
            value.append(character == null ? "" : character);
        }
        return value.toString();
    }

    // Form Actions

    @Step("Click Add Permits Button")
    public PermitsPage clickAddPermitBtn() {
        jsClick(addPermitBtn);
        permitForm = wait.until(ExpectedConditions.visibilityOfElementLocated(permitFormLocator));
        return this;
    }

    @Step("Enter Saudi Plate Number: {plate}")
    public PermitsPage enterPlateNumber(SaudiPlate plate) {

        String number = String.valueOf(plate.getPlateNumber());

        // Arabic plate - Group 1
        enterPlateLetters(arabicLettersInInputOrder(plate), ARABIC_PLATE_GROUP);
        enterPlateNumbers(number, ARABIC_PLATE_GROUP);

        // English plate - Group 2
        enterPlateLetters(englishLetters(plate), ENGLISH_PLATE_GROUP);
        enterPlateNumbers(number, ENGLISH_PLATE_GROUP);

        return this;
    }

    private PermitsPage selectFromDropdown(String fieldLabel, String option) {
        click(selectField(fieldLabel));
        wait.until(ExpectedConditions.elementToBeClickable(dropdownOption(option))).click();
        wait.until(ExpectedConditions.textToBe(selectedValue(fieldLabel), option));
        return this;
    }

    @Step("Select Permit Type: {type}")
    public PermitsPage selectPermitType(String type) {
        return selectFromDropdown(TYPE_FIELD, type);
    }

    @Step("Select Project: {projectName}")
    public PermitsPage selectProject(String projectName) {
        return selectFromDropdown(PROJECT_FIELD, projectName);
    }

    private void typeText(By locator, String text) {
        WebElement input = wait.until(ExpectedConditions.elementToBeClickable(locator));

        // clear() is not used: the Edit form restores the saved value once the input is focused again
        String current = input.getDomProperty("value");
        if (current != null && !current.isEmpty()) {
            input.sendKeys(Keys.END);
            for (int i = 0; i < current.length(); i++) {
                input.sendKeys(Keys.BACK_SPACE);
            }
        }
        input.sendKeys(text);
        wait.until(ExpectedConditions.domPropertyToBe(input, "value", text));
    }

    @Step("Enter Vehicle Type: {vehicleType}")
    public PermitsPage enterVehicleType(String vehicleType) {
        typeText(vehicleTypeInput, vehicleType);
        return this;
    }

    @Step("Enter Driver: {driverName}")
    public PermitsPage enterDriver(String driverName) {
        typeText(driverInput, driverName);
        return this;
    }

    @Step("Enter Reason for visit: {reason}")
    public PermitsPage enterVisitReason(String reason) {
        typeText(visitReasonInput, reason);
        return this;
    }

    // The Edit form fills its inputs after opening, so wait for a value before reading it
    private String readFormValue(By locator) {
        return wait.until(d -> {
            String value = d.findElement(locator).getDomProperty("value");
            return value == null || value.isEmpty() ? null : value;
        });
    }

    @Step("Get Vehicle Type input")
    public WebElement getVehicleTypeInput() {
        return driver.findElement(vehicleTypeInput);
    }

    @Step("Get Vehicle Type value")
    public String getVehicleTypeValue() {
        return readFormValue(vehicleTypeInput);
    }

    @Step("Get Reason for visit input")
    public WebElement getVisitReasonInput() {
        return driver.findElement(visitReasonInput);
    }

    @Step("Get Reason for visit value")
    public String getVisitReasonValue() {
        return readFormValue(visitReasonInput);
    }

    @Step("Click Save Permit")
    public PermitsPage clickSavePermit() {
        return clickSaveButton();
    }

    @Step("Wait for permit form to close")
    public boolean isPermitFormClosed() {
        try {
            return wait.until(ExpectedConditions.invisibilityOf(permitForm));
        } catch (TimeoutException e) {
            return false;
        }
    }

    // Calendar Actions

    private void openDatePicker(By dateInput) {
        WebElement input = wait.until(ExpectedConditions.elementToBeClickable(dateInput));
        js.executeScript("arguments[0].scrollIntoView({block:'center'});", input);
        input.click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(pickerContainer));
    }

    private YearMonth getDisplayedMonth() {
        return wait.until(d -> {
            try {
                // "Today, Sunday, November 22, 2026" -> "November 22, 2026"
                String label = d.findElement(displayedMonthDay).getDomAttribute("aria-label");
                Matcher matcher = DAY_ARIA_LABEL_DATE.matcher(label);
                return matcher.find()
                        ? YearMonth.from(LocalDate.parse(matcher.group(), DAY_ARIA_LABEL_FORMAT))
                        : null;
            } catch (StaleElementReferenceException e) {
                return null;
            }
        });
    }

    // Returns false when the target month cannot be reached (navigation button disabled)
    private boolean navigateToMonth(YearMonth target) {
        for (int i = 0; i < MAX_MONTH_NAVIGATIONS; i++) {
            YearMonth displayed = getDisplayedMonth();
            if (displayed.equals(target)) {
                return true;
            }

            WebElement navButton = driver.findElement(
                    target.isAfter(displayed) ? nextMonthBtn : previousMonthBtn);
            if (!navButton.isEnabled()) {
                return false;
            }
            navButton.click();
            wait.until(d -> !displayed.equals(getDisplayedMonth()));
        }
        throw new IllegalStateException("Could not navigate the date picker to " + target);
    }

    private void setTimeField(String label, int value) {
        // Locale.ROOT keeps Latin digits on machines with an Arabic default locale
        String expected = String.format(Locale.ROOT, "%02d", value);
        WebElement input = wait.until(ExpectedConditions.elementToBeClickable(timeInput(label)));

        // The field resets to "00" when cleared and shifts typed digits in from the right
        input.click();
        input.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
        input.sendKeys(expected);

        wait.until(ExpectedConditions.domPropertyToBe(input, "value", expected));
    }

    @Step("Select day in date picker: {date}")
    public PermitsPage selectDayInPicker(LocalDate date) {
        if (!navigateToMonth(YearMonth.from(date))) {
            throw new IllegalArgumentException("Month of " + date + " is not reachable in the date picker");
        }

        WebElement dayButton = wait.until(ExpectedConditions.presenceOfElementLocated(calendarDayButton(date)));
        if (!dayButton.isEnabled()) {
            throw new IllegalArgumentException("Date " + date + " is disabled in the date picker");
        }
        // A native click can be intercepted by the time section or miss while the menu
        // is still animating; the selected-state check below verifies the result.
        js.executeScript("arguments[0].scrollIntoView({block:'center'}); arguments[0].click();", dayButton);

        // Confirms the requested day is selected (not just today's highlighted day)
        wait.until(ExpectedConditions.attributeContains(
                calendarDay(date), "class", "v-date-picker-month__day--selected"));
        return this;
    }

    @Step("Set time in date picker: {time}")
    public PermitsPage setTimeInPicker(LocalTime time) {
        setTimeField("Hours", time.getHour());
        setTimeField("Minutes", time.getMinute());
        return this;
    }



    @Step("Confirm selected date and time")
    public PermitsPage confirmDatePicker() {
        WebElement picker = driver.findElement(pickerContainer);
        wait.until(ExpectedConditions.elementToBeClickable(confirmDateButton)).click();
        wait.until(ExpectedConditions.invisibilityOf(picker));
        return this;
    }

    @Step("Cancel date picker")
    public PermitsPage cancelDatePicker() {
        WebElement picker = driver.findElement(pickerContainer);
        wait.until(ExpectedConditions.elementToBeClickable(cancelDateButton)).click();
        wait.until(ExpectedConditions.invisibilityOf(picker));
        return this;
    }

    private PermitsPage selectDateTime(By dateInput, LocalDate date, LocalTime time) {
        openDatePicker(dateInput);
        selectDayInPicker(date);
        setTimeInPicker(time);
        confirmDatePicker();

        String expected = date.atTime(time).format(DATE_TIME_VALUE_FORMAT);
        wait.until(ExpectedConditions.domPropertyToBe(driver.findElement(dateInput), "value", expected));
        return this;
    }

    // Public Date Methods

    @Step("Select Start Date and Time: {date} {time}")
    public PermitsPage selectStartDateTime(LocalDate date, LocalTime time) {
        return selectDateTime(startDateInput, date, time);
    }

    @Step("Select End Date and Time: {date} {time}")
    public PermitsPage selectEndDateTime(LocalDate date, LocalTime time) {
        return selectDateTime(endDateInput, date, time);
    }

    @Step("Get Start Date value")
    public String getStartDateValue() {
        return driver.findElement(startDateInput).getDomProperty("value");
    }

    @Step("Get End Date value")
    public String getEndDateValue() {
        return driver.findElement(endDateInput).getDomProperty("value");
    }

    // Pop-ups

    @Step("Check error pop-up is displayed")
    public boolean isErrorPopupDisplayed() {
        return isElementPresent(errorPopup);
    }

    @Step("Wait for pop-up to close")
    public PermitsPage waitForPopupToClose() {
        // The popup closes by itself, so it may already be gone
        new WebDriverWait(driver, Duration.ofSeconds(15))
                .until(d -> Boolean.TRUE.equals(js.executeScript(
                        "return !document.querySelector('.swal2-container');")));
        return this;
    }

    // Table
    @Step("Check permit is displayed in table: {plate}")
    public boolean isPermitDisplayedInTable(SaudiPlate plate) {
        return isRowDisplayed(permitRowLocator(plate));
    }

    @Step("Check table shows no data")
    public boolean isNoDataDisplayedInTable() {
        try {
            wait.until(ExpectedConditions.visibilityOfElementLocated(noDataRow));
            return true;
        } catch (TimeoutException e) {
            return false;
        }
    }

    @Step("Get permit row")
    public WebElement getPermitRow(SaudiPlate plate) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(permitRowLocator(plate)));
    }

    @Step("Get permit ID in table")
    public String getPermitIdInTable(SaudiPlate plate) {
        return getText(permitCell(plate, 1));
    }

    @Step("Get English plate in table")
    public String getPlateEnglishInTable(SaudiPlate plate) {
        return getText(permitCell(plate, 2));
    }

    @Step("Get Arabic plate in table")
    public String getPlateArabicInTable(SaudiPlate plate) {
        return getText(permitCell(plate, 3));
    }

    // Reads the saved plate back in the format of the API, e.g. "SEJ - 6423" in the table is "6423 SEJ" in the API
    @Step("Get saved plate of permit: {plate}")
    public SaudiPlate getSavedPlate(SaudiPlate plate) {
        String[] english = getPlateEnglishInTable(plate).replaceAll("\\s", "").split("-");
        String[] arabic = TextUtils.normalizeArabicNumbers(getPlateArabicInTable(plate))
                .replaceAll("\\s", "").split("-");
        return new SaudiPlate(Integer.parseInt(english[1]),
                english[1] + " " + english[0], arabic[0] + " " + arabic[1]);
    }

    @Step("Get driver in table")
    public String getDriverInTable(SaudiPlate plate) {
        return getText(permitCell(plate, 4));
    }

    @Step("Get project in table")
    public String getProjectInTable(SaudiPlate plate) {
        return getText(permitCell(plate, 5));
    }

    @Step("Get permit type in table")
    public String getPermitTypeInTable(SaudiPlate plate) {
        return getText(permitCell(plate, 6));
    }

    @Step("Get creation date in table")
    public String getCreationDateInTable(SaudiPlate plate) {
        return getText(permitCell(plate, 7));
    }

    @Step("Edit permit: {plate}")
    public PermitsPage editPermit(SaudiPlate plate) {
        getPermitRow(plate);
        click(permitEditBtn(plate));
        permitForm = wait.until(ExpectedConditions.visibilityOfElementLocated(permitFormLocator));
        return this;
    }

    // Helpers: Permit records

    // Loads the system first because the Visits menu must be collapsed before opening a page from it
    @Step("Open Permits page")
    public PermitsPage open() {
        driver.get(ConfigReader.get("baseUrl"));
        openPermits();
        return this;
    }

    @Step("Search permit: {plate}")
    public PermitsPage searchPermit(SaudiPlate plate) {
        return searchInputs(String.valueOf(plate.getPlateNumber()));
    }

    private boolean isTableEmpty() {
        return Boolean.TRUE.equals(js.executeScript(
                "return !!document.querySelector('tr.v-data-table-rows-no-data');"));
    }

    @Step("Search permit and check it is listed: {plate}")
    public boolean isPermitListed(SaudiPlate plate) {
        js.executeScript("performance.clearResourceTimings();");
        searchPermit(plate);
        // The response tells an empty result from a table that is still loading, without waiting for a timeout
        new WebDriverWait(driver, Duration.ofSeconds(20))
                .withMessage("Permits search did not finish: " + plate)
                .until(d -> Boolean.TRUE.equals(js.executeScript(SEARCH_FINISHED_SCRIPT,
                        "search=" + plate.getPlateNumber() + "&")));
        return !isTableEmpty() && isPermitDisplayedInTable(plate);
    }

    @Step("Wait for popup to close and search the saved permit: {plate}")
    public PermitsPage searchSavedPermit(SaudiPlate plate) {
        return waitForPopupToClose().searchPermit(plate);
    }

    // English plate as the table shows it, without spaces, e.g. "SEJ-6423"
    public static String tablePlateEnglish(SaudiPlate plate) {
        return englishLetters(plate) + "-" + plate.getPlateNumber();
    }

    // Arabic plate as the table shows it, without spaces and with the digits normalized
    public static String tablePlateArabic(SaudiPlate plate) {
        return plate.getPlateAr().split(" ")[0] + "-" + plate.getPlateNumber();
    }

    private PermitsPage selectPermitPeriod() {
        LocalDate today = LocalDate.now();
        return selectStartDateTime(today, PERMIT_START_TIME)
                .selectEndDateTime(YearMonth.from(today).atEndOfMonth(), PERMIT_END_TIME);
    }

    @Step("Fill Employee permit form: {plate}")
    public PermitsPage fillEmployeePermitForm(SaudiPlate plate, Permits data) {
        return enterPlateNumber(plate)
                .selectPermitType(data.employeeType)
                .enterVehicleType(data.VEHICLE_TYPE)
                .enterDriver(data.DRIVER)
                .selectProject(data.PROJECT)
                .selectPermitPeriod();
    }

    @Step("Fill Visitor permit form: {plate}")
    public PermitsPage fillVisitorPermitForm(SaudiPlate plate, Permits data) {
        return enterPlateNumber(plate)
                .selectPermitType(data.visitorType)
                .enterVehicleType(data.VEHICLE_TYPE)
                .enterDriver(data.DRIVER)
                .enterVisitReason(data.VISIT_REASON)
                .selectPermitPeriod();
    }

    @Step("Create Employee permit: {plate}")
    public PermitsPage createEmployeePermit(SaudiPlate plate, Permits data) {
        return clickAddPermitBtn()
                .fillEmployeePermitForm(plate, data)
                .clickSavePermit();
    }

    @Step("Create Visitor permit: {plate}")
    public PermitsPage createVisitorPermit(SaudiPlate plate, Permits data) {
        return clickAddPermitBtn()
                .fillVisitorPermitForm(plate, data)
                .clickSavePermit();
    }

    @Step("Change vehicle type and driver in the open Edit form")
    public PermitsPage updateVehicleTypeAndDriver(Permits data) {
        return enterVehicleType(data.EDITED_VEHICLE_TYPE)
                .enterDriver(data.EDITED_DRIVER)
                .clickSavePermit();
    }

    @Step("Convert the permit in the open Edit form to a Visitor permit")
    public PermitsPage convertToVisitorPermit(Permits data) {
        return selectPermitType(data.visitorType)
                .enterVisitReason(data.VISIT_REASON)
                .clickSavePermit();
    }

    private boolean isRowDisplayed(By row) {
        try {
            wait.until(ExpectedConditions.visibilityOfElementLocated(row));
            return true;
        } catch (TimeoutException e) {
            return false;
        }
    }

    // The row disappears while the request is still running, so wait for the reloaded table
    private PermitsPage confirmDelete(By loadedTableWithoutPermit) {
        wait.until(ExpectedConditions.elementToBeClickable(popupConfirmBtn)).click();
        new WebDriverWait(driver, Duration.ofSeconds(15))
                .until(ExpectedConditions.presenceOfElementLocated(loadedTableWithoutPermit));
        return this;
    }

    @Step("Delete permit: {plate}")
    public PermitsPage deletePermit(SaudiPlate plate) {
        getPermitRow(plate);
        click(permitDeleteBtn(plate));
        return confirmDelete(loadedTableWithoutPermit(plate));
    }

    // Deleting a visitor car clears the plate of its permit, so such a permit can only be found by its ID
    private By permitRowById(String id) {
        return By.xpath("//tbody//tr[td[1][normalize-space()='" + id + "']]");
    }

    @Step("Check permit is displayed in table by ID: {id}")
    public boolean isPermitDisplayedInTable(String id) {
        return isRowDisplayed(permitRowById(id));
    }

    @Step("Delete permit by ID: {id}")
    public PermitsPage deletePermit(String id) {
        WebElement row = wait.until(ExpectedConditions.visibilityOfElementLocated(permitRowById(id)));
        row.findElement(By.xpath(".//button[contains(@class,'delete')]")).click();
        return confirmDelete(By.xpath(
                "//tbody[not(.//tr[td[1][normalize-space()='" + id + "']])][.//tr[td[2]]]"));
    }

    @Step("Open Permits page and delete permit: {plate}")
    public PermitsPage openAndDeletePermit(SaudiPlate plate) {
        return open()
                .searchPermit(plate)
                .verifyPermitIsDisplayed(plate)
                .deletePermit(plate);
    }


    // Assertions and Validations

    @Step("Verify permit is displayed in table: {plate}")
    public PermitsPage verifyPermitIsDisplayed(SaudiPlate plate) {
        Assertions.myAssertTrue(isPermitDisplayedInTable(plate),
                "Permit is not displayed in the table: " + plate);
        return this;
    }

    @Step("Verify permit is displayed in table by ID: {id}")
    public PermitsPage verifyPermitIsDisplayed(String id) {
        Assertions.myAssertTrue(isPermitDisplayedInTable(id),
                "Permit is not displayed in the table, ID: " + id);
        return this;
    }

    @Step("Verify no permit uses the plate: {plate}")
    public PermitsPage verifyPlateIsUnused(SaudiPlate plate) {
        Assertions.myAssertFalse(isPermitListed(plate),
                "A permit already exists for the generated plate: " + plate);
        return this;
    }

    private void verifyPermitSaved(String expectedMessage) {
        Assertions.myAssertTrue(isPermitFormClosed(), "Permit form did not close after saving");

        waitForSuccessMessage(expectedMessage);
        Assertions.myAssertEquals(getSuccessMessage(), getSuccessMessageText(), expectedMessage,
                "Permit was not saved");
    }

    @Step("Verify permit is created: {plate}")
    public PermitsPage verifyPermitCreated(SaudiPlate plate, String expectedType, Permits data) {
        verifyPermitSaved(data.CREATED_MESSAGE);
        searchSavedPermit(plate);
        verifyPermitIsDisplayed(plate);

        Assertions.myAssertEqualsIgnoreSpaces(getPermitRow(plate),
                getPlateEnglishInTable(plate), tablePlateEnglish(plate), "Incorrect English plate in table");
        Assertions.myAssertEqualsIgnoreSpaces(getPermitRow(plate),
                TextUtils.normalizeArabicNumbers(getPlateArabicInTable(plate)), tablePlateArabic(plate),
                "Incorrect Arabic plate in table");
        return verifyTypeInTable(plate, expectedType);
    }

    @Step("Verify permit is updated: {plate}")
    public PermitsPage verifyPermitUpdated(SaudiPlate plate, String permitId, Permits data) {
        verifyPermitSaved(data.UPDATED_MESSAGE);
        searchSavedPermit(plate);
        verifyPermitIsDisplayed(plate);

        Assertions.myAssertEquals(getPermitRow(plate), getPermitIdInTable(plate), permitId,
                "A different permit record was updated");
        return this;
    }

    @Step("Verify driver in table: {expectedDriver}")
    public PermitsPage verifyDriverInTable(SaudiPlate plate, String expectedDriver) {
        Assertions.myAssertEquals(getPermitRow(plate), getDriverInTable(plate), expectedDriver,
                "Incorrect driver in table");
        return this;
    }

    @Step("Verify project in table: {expectedProject}")
    public PermitsPage verifyProjectInTable(SaudiPlate plate, String expectedProject) {
        Assertions.myAssertEquals(getPermitRow(plate), getProjectInTable(plate), expectedProject,
                "Incorrect project in table");
        return this;
    }

    @Step("Verify permit type in table: {expectedType}")
    public PermitsPage verifyTypeInTable(SaudiPlate plate, String expectedType) {
        Assertions.myAssertEquals(getPermitRow(plate), getPermitTypeInTable(plate), expectedType.toUpperCase(),
                "Incorrect permit type in table");
        return this;
    }

    @Step("Verify vehicle type in Edit form: {expectedVehicleType}")
    public PermitsPage verifyVehicleTypeInEditForm(String expectedVehicleType) {
        Assertions.myAssertEquals(getVehicleTypeInput(), getVehicleTypeValue(), expectedVehicleType,
                "Incorrect vehicle type in Edit form");
        return this;
    }

    @Step("Verify reason for visit in Edit form: {expectedReason}")
    public PermitsPage verifyVisitReasonInEditForm(String expectedReason) {
        Assertions.myAssertEquals(getVisitReasonInput(), getVisitReasonValue(), expectedReason,
                "Incorrect reason for visit");
        return this;
    }
}
