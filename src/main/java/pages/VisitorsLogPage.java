package pages;

import api.SaudiPlate;
import io.qameta.allure.Step;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import utilities.ConfigReader;
import utilities.ExcelReader;
import utils.Assertions;
import utils.TextUtils;

public class VisitorsLogPage extends BasePage<VisitorsLogPage> {

    public record VisitorLog(String id, String date, String plateEnglish, String plateArabic,
                             String detectionStatus, String entryStatus) {

        // The table shows "HAH - 1515"
        String letters() {
            return plateEnglish.split(" - ")[0];
        }

        String number() {
            return plateEnglish.split(" - ")[1];
        }

        String arabicLetters() {
            return plateArabic.split(" - ")[0];
        }

        LocalDateTime dateTime() {
            return LocalDateTime.parse(date, TABLE_DATE_FORMAT);
        }
    }

    // Saved data of a log that the table does not show
    public record LogDetails(String permitId, String permitType, String permitPlate, String locationId) {
    }

    // The complete list and the cards at the same moment
    public record Snapshot(List<VisitorLog> logs, Map<String, Integer> counters) {
    }

    private record DateRange(LocalDateTime start, LocalDateTime end) {
        boolean contains(VisitorLog log) {
            return !log.dateTime().isBefore(start) && !log.dateTime().isAfter(end);
        }
    }

    private static final String ENTRY = "Entry";
    private static final String EXIT = "Exit";
    private static final String EMPLOYEE = "Employee";
    private static final String VISITOR = "Visitor";

    private static final String STATUS_FIELD = "Set Status";
    private static final String NOTES_FIELD = "Notes";

    private static final String INSIDE_COUNTER = "Inside car count";
    private static final String EXIT_COUNTER = "Exit car count";
    private static final String EMPLOYEE_COUNTER = "Employee entry count";
    private static final String VISITOR_COUNTER = "Visitor entry count";
    private static final List<String> COUNTERS =
            List.of(INSIDE_COUNTER, EXIT_COUNTER, EMPLOYEE_COUNTER, VISITOR_COUNTER);

    private static final String ID_HEADER = "ID";
    private static final String DATE_HEADER = "Date of entry / exit";
    private static final String DETECTION_STATUS_HEADER = "Detection Status";
    private static final List<String> TABLE_COLUMNS = List.of(ID_HEADER, DATE_HEADER, "Plate Number (English)",
            "Plate Number (Arabic)", DETECTION_STATUS_HEADER, "entry status", "Management");
    private static final List<String> EXPORT_COLUMNS = List.of("Plate number in Arabic", "Plate number in English",
            "Entry time", "Visitor Type", "Entry Type");
    private static final List<String> PAGE_SIZES = List.of("10", "20", "30", "40", "50", "100");

    // No plate can have these letters and digits
    private static final String UNKNOWN_PLATE = "ZZZ9999";

    private static final DateTimeFormatter TABLE_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DETAILS_DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter EXPORT_DATE_FORMAT =
            DateTimeFormatter.ofPattern("d MMMM yyyy - hh:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter FILTER_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter PICKER_DAY_FORMAT =
            DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.ENGLISH);

    // Positions of the table columns while all of them are shown in Table Settings
    private static final int ID_COLUMN = 1;
    private static final int DATE_COLUMN = 2;
    private static final int PLATE_ENGLISH_COLUMN = 3;
    private static final int PLATE_ARABIC_COLUMN = 4;
    private static final int DETECTION_STATUS_COLUMN = 5;
    private static final int ENTRY_STATUS_COLUMN = 6;
    private static final int MANAGEMENT_COLUMN = 7;

    private final WebDriverWait wait;

    public VisitorsLogPage(WebDriver driver) {
        super(driver);
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    // Locators: Table
    // Rows are located by ID because the entry and the exit of a vehicle are separate logs with the same plate

    private String logRow(String id) {
        return "//tbody//tr[td[" + ID_COLUMN + "][normalize-space()='" + id + "']]";
    }

    private By logCell(String id, int column) {
        return By.xpath(logRow(id) + "/td[" + column + "]");
    }

    private By changeStatusBtn(String id) {
        return By.xpath(logRow(id) + "/td[" + MANAGEMENT_COLUMN + "]//button[contains(@class,'edit')]");
    }

    // The red button adds a complaint, although it has the style of a delete button
    private By addComplaintBtn(String id) {
        return By.xpath(logRow(id) + "/td[" + MANAGEMENT_COLUMN + "]//button[contains(@class,'delete')]");
    }

    // Locators: Toolbar and Filter

    // The toolbar buttons only have an icon, so they are located by their order.
    // The first one is Gates Controller, which sends commands to the real gates, so it must never be clicked
    private By toolbarBtn(int position) {
        return By.xpath("(//button[contains(@class,'bg-filter-btn')]"
                + "[not(ancestor::div[contains(@class,'v-overlay-container')])])[" + position + "]");
    }

    private final By tableSettingsBtn = toolbarBtn(2);
    private final By exportBtn = toolbarBtn(3);
    private final By refreshBtn = toolbarBtn(4);

    private final By moreOptionsBtn = By.xpath("//button[.//i[contains(@class,'mdi-dots-vertical')]]");

    private static final String FILTER_MENU_ITEM = "//div[contains(@class,'v-overlay--active')]"
            + "//div[contains(@class,'v-list-item')][contains(normalize-space(),'Filter')]";

    private final By openAllDownloadsBtn = By.xpath("//div[contains(@class,'v-overlay--active')]"
            + "//div[contains(@class,'v-list-item')][contains(normalize-space(),'All Downloads')]//button");

    private final By openFilterBtn = By.xpath("(" + FILTER_MENU_ITEM + "//button)[1]");

    // Only shown while a filter is applied
    private final By resetFilterBtn = By.xpath("(" + FILTER_MENU_ITEM + "//button)[2]");

    private static final String FILTER_DIALOG =
            "//div[contains(@class,'v-dialog') and contains(@class,'v-overlay--active')]";

    private final By submitFilterBtn = By.xpath(FILTER_DIALOG + "//button[@type='submit']");

    private static final String START_DATE = "Start Date";
    private static final String END_DATE = "End Date";

    private By filterDate(String field) {
        return By.xpath(FILTER_DIALOG + "//input[@placeholder='" + field + "']");
    }

    private By filterDateField(String field) {
        return By.xpath(filterDateFieldPath(field));
    }

    private By clearFilterDateIcon(String field) {
        return By.xpath(filterDateFieldPath(field) + "//div[contains(@class,'v-field__clearable')]/i");
    }

    private static String filterDateFieldPath(String field) {
        return FILTER_DIALOG + "//div[contains(concat(' ',@class,' '),' v-field ')]"
                + "[.//input[@placeholder='" + field + "']]";
    }

    // The placeholders disappear after a reset, so the dropdowns are located by their order
    private By filterDropdown(int position) {
        return By.xpath("(" + FILTER_DIALOG + "//form//div[contains(@class,'v-field') and @role='combobox'])["
                + position + "]");
    }

    private final By entryStatusFilter = filterDropdown(1);
    private final By typeFilter = filterDropdown(2);

    // The Export dialog has the same date fields and dropdowns as the Filter dialog
    private final By selectedFileType = By.cssSelector(".v-dialog.v-overlay--active input[type='radio']:checked");
    private final By cancelExportBtn = By.xpath(FILTER_DIALOG + "//button[normalize-space()='Cancel']");

    private final By previousMonthBtn =
            By.cssSelector(".picker-container button[aria-label='Previous month']");

    private By columnHeader(String column) {
        return By.xpath("//div[contains(@class,'v-data-table')]//thead//th[normalize-space()='" + column + "']");
    }

    private By counterCard(String title) {
        return By.xpath("//div[contains(@class,'card')][.//h3[normalize-space()='" + title + "']]");
    }

    // Locators: Log details

    private static final String DETAILS_DIALOG =
            "//div[contains(@class,'v-dialog') and contains(@class,'v-overlay--active')]";

    private By detailsTab(String entryStatus) {
        return By.xpath(DETAILS_DIALOG + "//button[@value='" + entryStatus.toLowerCase(Locale.ENGLISH) + "']");
    }

    private By detailsField(String title) {
        return By.xpath(DETAILS_DIALOG + "//div[contains(concat(' ',@class,' '),' info-section ')]"
                + "[.//h4[normalize-space()='" + title + "']]//p");
    }

    private final By closeDetailsBtn = By.xpath(DETAILS_DIALOG + "//button[contains(@class,'close-btn-modal')]");

    // Table loading

    @Override
    protected String tableApi() {
        return "/visitor-logs";
    }

    // Navigation

    // Loads the system first because the Visits menu must be collapsed before opening a page from it
    @Step("Open Visitors Log page")
    public VisitorsLogPage open() {
        driver.get(ConfigReader.get("baseUrl"));
        openVisitorsLog();
        return waitForTableToLoad();
    }

    // Toolbar

    @Step("Refresh table")
    public VisitorsLogPage refreshTable() {
        return loadTable(() -> click(refreshBtn), url -> true);
    }

    @Step("Reload the browser page")
    public VisitorsLogPage reloadPage() {
        driver.navigate().refresh();
        return waitForTableToLoad();
    }

    @Step("Toggle column in table settings: {column}")
    public VisitorsLogPage toggleColumn(String column) {
        click(tableSettingsBtn);
        clickInOverlay(columnCheckbox(column));
        clickInOverlay(applyColumnsBtn);
        waitForMenuToClose();
        return this;
    }

    @Step("Sort by {column}, direction: {direction}")
    private VisitorsLogPage sortBy(String column, String direction) {
        return loadTable(() -> click(columnHeader(column)),
                url -> queryParameter(url, "sortDirection").equals(direction));
    }

    // Search

    // A search from a later page first requests that page and then the first one
    @Step("Search logs: {text}")
    public VisitorsLogPage searchLogs(String text) {
        return loadTable(() -> searchInputs(text),
                url -> queryParameter(url, "search").equals(text) && queryParameter(url, "page").equals("1"));
    }

    // Location

    private void closeMenu() {
        new Actions(driver).sendKeys(Keys.ESCAPE).perform();
        waitForMenuToClose();
    }

    // The texts are empty until the opening animation of the menu shows them
    private List<String> getOpenMenuOptions() {
        return wait.until(d -> {
            List<?> options = (List<?>) js.executeScript(
                    "return [...document.querySelectorAll('.v-menu.v-overlay--active [role=option]')]"
                            + ".map(option => option.innerText.trim());");
            return options.isEmpty() || options.contains("") ? null : options.stream().map(String::valueOf).toList();
        });
    }

    @Step("Get locations")
    public List<String> getLocations() {
        click(dropdownFilter);
        List<String> locations = getOpenMenuOptions();
        closeMenu();
        return locations;
    }

    @Step("Select location: {location}")
    public VisitorsLogPage selectLocation(String location) {
        return loadTable(() -> {
            click(dropdownFilter);
            clickInOverlay(menuOption(location));
            waitForMenuToClose();
        }, url -> !queryParameter(url, "location_id").isEmpty());
    }

    @Step("Clear location")
    public VisitorsLogPage clearLocation() {
        return loadTable(() -> clickClearIcon(dropdownFilter, clearDropdownFilterIcon),
                url -> queryParameter(url, "location_id").isEmpty());
    }

    @Step("Get selected location")
    public String getSelectedLocation() {
        return driver.findElement(dropdownFilter).getText().trim();
    }

    // Filter dialog

    @Step("Open Filter dialog")
    private void openFilterDialog() {
        click(moreOptionsBtn);
        clickInOverlay(openFilterBtn);
        wait.until(ExpectedConditions.elementToBeClickable(submitFilterBtn));
    }

    // The menu of the Filter button is still open below the dialog
    private void closeFilterMenu() {
        new Actions(driver).sendKeys(Keys.ESCAPE).perform();
        waitForDialogToClose();
    }

    private String getFilterDate(String field) {
        return driver.findElement(filterDate(field)).getDomProperty("value");
    }

    // The backdrop of the Filter menu stays below the dialog, so only the options are waited for.
    // The sidebar items are options too, but they are not in an overlay
    private void chooseFilterOption(By dropdown, String option) {
        if (option == null) {
            return;
        }
        clickInOverlay(dropdown);
        clickInOverlay(menuOption(option));
        wait.until(d -> Boolean.TRUE.equals(js.executeScript(
                "return ![...document.querySelectorAll('.v-overlay [role=option]')].some(o => o.getClientRects().length);")));
    }

    private void clearFilterDate(String field) {
        if (!getFilterDate(field).isEmpty()) {
            clickClearIcon(filterDateField(field), clearFilterDateIcon(field));
            wait.until(d -> getFilterDate(field).isEmpty());
        }
    }

    private YearMonth getPickerMonth() {
        Object label = js.executeScript(
                "const day = document.querySelector('.picker-container .v-date-picker-month__day-btn[aria-label]');"
                        + "return day && day.ariaLabel;");
        return label == null ? null : YearMonth.from(LocalDate.parse((String) label, PICKER_DAY_FORMAT));
    }

    // A click can be lost while the picker is still opening, so the shown month decides the next click
    private void goToPickerMonth(YearMonth month) {
        YearMonth shown = wait.until(d -> getPickerMonth());
        while (shown.isAfter(month)) {
            YearMonth previous = shown;
            clickInOverlay(previousMonthBtn);
            try {
                new WebDriverWait(driver, Duration.ofSeconds(2)).until(d -> !previous.equals(getPickerMonth()));
            } catch (TimeoutException ignored) {
                // The click was lost
            }
            shown = getPickerMonth();
        }
        Assertions.myAssertTrue(shown.equals(month), "Date picker shows " + shown + " instead of " + month);
    }

    private void pickDate(String field, LocalDate date) {
        clickInOverlay(filterDate(field));
        goToPickerMonth(YearMonth.from(date));
        WebElement day = wait.until(ExpectedConditions.presenceOfElementLocated(pickerDay(date)));
        js.executeScript("arguments[0].click();", day);
        clickInOverlay(confirmDateBtn);
        wait.until(d -> getFilterDate(field).startsWith(date.toString()));
        wait.until(d -> Boolean.TRUE.equals(js.executeScript(
                "return ![...document.querySelectorAll('.picker-container')].some(p => p.getClientRects().length);")));
    }

    // Returns the date with the time that the picker added to it
    private LocalDateTime pickFilterDate(String field, LocalDate date) {
        pickDate(field, date);
        return LocalDateTime.parse(getFilterDate(field), FILTER_DATE_FORMAT);
    }

    private void submitFilter(Predicate<String> expectedRequest) {
        loadTable(() -> clickInOverlay(submitFilterBtn), expectedRequest);
        closeFilterMenu();
    }

    // Clears the dates because the dialog starts with the current time as the Start Date. Null skips a filter
    @Step("Filter by entry status: {entryStatus}, type: {type}")
    public VisitorsLogPage filterLogs(String entryStatus, String type) {
        openFilterDialog();
        clearFilterDate(START_DATE);
        clearFilterDate(END_DATE);
        chooseFilterOption(entryStatusFilter, entryStatus);
        chooseFilterOption(typeFilter, type);
        submitFilter(url -> queryParameter(url, "entry_status").isEmpty() == (entryStatus == null)
                && queryParameter(url, "type").equalsIgnoreCase(Objects.toString(type, ""))
                && queryParameter(url, "start_date").isEmpty());
        return this;
    }

    @Step("Filter from {from} to {to} by entry status: {entryStatus}")
    private DateRange filterByDates(LocalDate from, LocalDate to, String entryStatus) {
        openFilterDialog();
        DateRange range = new DateRange(pickFilterDate(START_DATE, from), pickFilterDate(END_DATE, to));
        chooseFilterOption(entryStatusFilter, entryStatus);
        submitFilter(url -> !queryParameter(url, "entry_status").isEmpty()
                && queryParameter(url, "start_date").startsWith(from.toString())
                && queryParameter(url, "end_date").startsWith(to.toString()));
        return range;
    }

    @Step("Reset filters")
    public VisitorsLogPage resetFilters() {
        click(moreOptionsBtn);
        loadTable(() -> clickInOverlay(resetFilterBtn), url -> queryParameter(url, "entry_status").isEmpty()
                && queryParameter(url, "type").isEmpty() && queryParameter(url, "start_date").isEmpty());
        closeFilterMenu();
        return this;
    }

    // Export

    // The menu that opens the dialog stays open below it
    @Override
    protected void openAllDownloads() {
        click(moreOptionsBtn);
        clickInOverlay(openAllDownloadsBtn);
    }

    @Override
    protected void closeAllDownloads() {
        super.closeAllDownloads();
        closeMenu();
    }

    @Step("Open Export dialog")
    public VisitorsLogPage openExportDialog() {
        click(exportBtn);
        wait.until(ExpectedConditions.elementToBeClickable(filterDate(START_DATE)));
        return this;
    }

    @Step("Cancel export")
    public VisitorsLogPage cancelExport() {
        clickInOverlay(cancelExportBtn);
        waitForDialogToClose();
        return this;
    }

    // A null status or type is left empty
    @Step("Fill Export dialog for {month}, entry status: {entryStatus}, type: {type}")
    public VisitorsLogPage fillExportDialog(YearMonth month, String entryStatus, String type) {
        pickDate(START_DATE, month.atDay(1));
        pickDate(END_DATE, month.atEndOfMonth());
        chooseFilterOption(entryStatusFilter, entryStatus);
        chooseFilterOption(typeFilter, type);
        return this;
    }

    // Adds an export to All Downloads, which can't be deleted from there
    @Step("Export logs of {month} as {fileType}, entry status: {entryStatus}, type: {type}")
    private Path exportAndDownload(YearMonth month, String entryStatus, String type, String fileType) {
        int previousExportId = getLatestExport().id();
        openExportDialog().fillExportDialog(month, entryStatus, type).submitExport(fileType);
        Export export = waitForNewExport(previousExportId);
        Assertions.myAssertTrue(export.startDate().equals(month.atDay(1).toString())
                        && export.endDate().equals(month.atEndOfMonth().toString()),
                "All Downloads does not show the exported dates of " + month + ": " + export);
        return downloadExport(export.id(), fileType.equals(PDF) ? ".pdf" : ".xlsx");
    }

    // Table

    private static List<VisitorLog> toLogs(List<List<String>> rows) {
        return rows.stream().map(row -> new VisitorLog(row.get(ID_COLUMN - 1), row.get(DATE_COLUMN - 1),
                row.get(PLATE_ENGLISH_COLUMN - 1), row.get(PLATE_ARABIC_COLUMN - 1),
                row.get(DETECTION_STATUS_COLUMN - 1), row.get(ENTRY_STATUS_COLUMN - 1))).toList();
    }

    @Step("Get displayed logs")
    public List<VisitorLog> getDisplayedLogs() {
        return toLogs(getDisplayedRows());
    }

    @Step("Get logs of all pages")
    public List<VisitorLog> getAllLogs() {
        return toLogs(getAllRows());
    }

    // The table has no location column, so the logs of a location are the ones its filter lists
    @Step("Get logs of every location")
    public Map<String, List<VisitorLog>> getLogsByLocation() {
        Map<String, List<VisitorLog>> logs = new LinkedHashMap<>();
        for (String location : getLocations()) {
            logs.put(location, selectLocation(location).getAllLogs());
        }
        clearLocation();
        return logs;
    }

    // Read from the whole card, because a blank card has no value element
    @Step("Get counters")
    public Map<String, String> getCounters() {
        Map<String, String> counters = new LinkedHashMap<>();
        for (String title : COUNTERS) {
            counters.put(title, driver.findElement(counterCard(title)).getText().replace(title, "").trim());
        }
        return counters;
    }

    private Map<String, Integer> getCounterValues() {
        Map<String, Integer> values = new LinkedHashMap<>();
        getCounters().forEach((title, value) -> values.put(title, Integer.parseInt(value)));
        return values;
    }

    @Step("Open the page and read every log and counter")
    public Snapshot openAndReadSnapshot() {
        open();
        Map<String, Integer> counters = getCounterValues();
        return new Snapshot(getAllLogs(), counters);
    }

    @Step("Get log row: {id}")
    public WebElement getLogRow(String id) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(By.xpath(logRow(id))));
    }

    @Step("Get entry or exit date in table: {id}")
    public String getDateInTable(String id) {
        return getText(logCell(id, DATE_COLUMN));
    }

    @Step("Get English plate in table: {id}")
    public String getPlateEnglishInTable(String id) {
        return getText(logCell(id, PLATE_ENGLISH_COLUMN));
    }

    @Step("Get Arabic plate in table: {id}")
    public String getPlateArabicInTable(String id) {
        return getText(logCell(id, PLATE_ARABIC_COLUMN));
    }

    @Step("Get Detection Status in table: {id}")
    public String getDetectionStatusInTable(String id) {
        return getText(logCell(id, DETECTION_STATUS_COLUMN));
    }

    @Step("Get Entry Status in table: {id}")
    public String getEntryStatusInTable(String id) {
        return getText(logCell(id, ENTRY_STATUS_COLUMN));
    }

    @Step("Click Change Status button: {id}")
    public VisitorsLogPage clickChangeStatusBtn(String id) {
        getLogRow(id);
        click(changeStatusBtn(id));
        return this;
    }

    @Step("Click Add Complaint button: {id}")
    public VisitorsLogPage clickAddComplaintBtn(String id) {
        getLogRow(id);
        click(addComplaintBtn(id));
        return this;
    }

    // Detection status

    // The message is checked because the form closes even if the status is not saved
    @Step("Change Detection Status of log {id} to {status}")
    public VisitorsLogPage changeDetectionStatus(String id, String status, String notes) {
        clickChangeStatusBtn(id);
        selectFromDropdown(STATUS_FIELD, status);
        typeText(textField(NOTES_FIELD), notes);
        clickSaveButton();
        waitForSuccessMessage("Status updated successfully");
        waitForDialogToClose();
        return this;
    }

    // Logs of a vehicle

    // Search only finds logs that are linked to a permit
    @Step("Search logs of vehicle: {plate}")
    public VisitorsLogPage searchVehicle(SaudiPlate plate) {
        return searchLogs(String.valueOf(plate.getPlateNumber()));
    }

    @Step("Get displayed logs of vehicle: {plate}")
    public List<VisitorLog> getVehicleLogs(SaudiPlate plate) {
        return select(getDisplayedLogs(), log ->
                log.plateEnglish().replace(" ", "").equals(PermitsPage.tablePlateEnglish(plate)));
    }

    // Needs the vehicle to be searched first. The log may take a moment to be saved after the passage is sent
    @Step("Wait for a new log of vehicle: {plate}")
    public VisitorLog waitForNewLog(SaudiPlate plate, List<VisitorLog> previousLogs) {
        Set<String> previousIds = ids(previousLogs);
        List<VisitorLog> newLogs = new WebDriverWait(driver, Duration.ofSeconds(30), Duration.ofSeconds(2))
                .withMessage("The passage has no log linked to the permit of " + plate
                        + ". A passage that is not recognized as permitted is saved in Gates instead")
                .until(d -> {
                    List<VisitorLog> found = select(refreshTable().getVehicleLogs(plate),
                            log -> !previousIds.contains(log.id()));
                    return found.isEmpty() ? null : found;
                });
        Assertions.myAssertTrue(newLogs.size() == 1, "One passage should create one log but found: " + newLogs);
        return newLogs.get(0);
    }

    // The permit of a log is not displayed
    @Step("Open log details: {id}")
    public LogDetails openLogDetails(String id) {
        Map<?, ?> log = readResponse("/visitor-logs/" + id, () -> click(logCell(id, PLATE_ENGLISH_COLUMN)));
        return new LogDetails(readValue(log, "visitor", "id"), readValue(log, "visitor", "type"),
                readValue(log, "visitor", "car", "plate", "en"), readValue(log, "location", "id"));
    }

    @Step("Close log details")
    public VisitorsLogPage closeLogDetails() {
        clickInOverlay(closeDetailsBtn);
        waitForDialogToClose();
        return this;
    }

    // Helpers: Comparing logs

    private static Set<String> ids(List<VisitorLog> logs) {
        return logs.stream().map(VisitorLog::id).collect(Collectors.toSet());
    }

    private static List<VisitorLog> select(List<VisitorLog> logs, Predicate<VisitorLog> condition) {
        return logs.stream().filter(condition).toList();
    }

    private static List<VisitorLog> common(List<VisitorLog> logs, List<VisitorLog> others) {
        Set<String> otherIds = ids(others);
        return select(logs, log -> otherIds.contains(log.id()));
    }

    // Assertions and Validations: Shared checks

    private void verifyLogs(List<VisitorLog> expectedLogs, String message) {
        Set<String> found = ids(getAllLogs());
        Assertions.myAssertTrue(found.equals(ids(expectedLogs)),
                message + ". Expected log IDs " + ids(expectedLogs) + " but found " + found);
    }

    // A test can't check a filter that has nothing to find
    private static void requireLogs(List<VisitorLog> logs, String description) {
        Assertions.myAssertFalse(logs.isEmpty(), "Stage has no data for this check: " + description);
    }

    @Step("Verify Inside plus Exit equals the {total} listed logs")
    private void verifyCountersAddUp(int total) {
        Map<String, String> counters = getCounters();
        Assertions.myAssertTrue(Integer.parseInt(counters.get(INSIDE_COUNTER))
                        + Integer.parseInt(counters.get(EXIT_COUNTER)) == total,
                "Inside and Exit don't add up to the " + total + " listed logs: " + counters);
    }

    @Step("Verify the complete list and its counters are restored")
    private void verifyCompleteList(List<VisitorLog> allLogs, Map<String, String> allCounters) {
        verifyLogs(allLogs, "The complete list is not restored");
        Map<String, String> counters = getCounters();
        Assertions.myAssertTrue(counters.equals(allCounters),
                "Counters are not restored. Expected " + allCounters + " but found " + counters);
    }

    // Assertions and Validations: Table controls

    @Step("Verify pagination")
    public VisitorsLogPage verifyPagination() {
        String footer = getFooterInfo();
        return verifyPagination(Integer.parseInt(footer.substring(footer.lastIndexOf(' ') + 1)));
    }

    @Step("Verify items per page")
    public VisitorsLogPage verifyItemsPerPage() {
        int total = getAllLogs().size();
        click(itemsPerPage);
        List<String> sizes = getOpenMenuOptions();
        closeMenu();
        Assertions.myAssertTrue(sizes.equals(PAGE_SIZES), "Expected page sizes " + PAGE_SIZES + " but found " + sizes);
        for (int size : List.of(50, 20, 10)) {
            setItemsPerPage(size).verifyFooter(1, Math.min(size, total), total);
        }
        return this;
    }

    private void verifySorted(String column, Comparator<VisitorLog> order) {
        for (String direction : List.of("asc", "desc")) {
            List<VisitorLog> logs = sortBy(column, direction).getAllLogs();
            Comparator<VisitorLog> expected = direction.equals("asc") ? order : order.reversed();
            // Logs with the same value can be in any order, so only neighbours in the wrong order are reported
            List<String> wrong = new ArrayList<>();
            for (int i = 1; i < logs.size(); i++) {
                if (expected.compare(logs.get(i - 1), logs.get(i)) > 0) {
                    wrong.add(logs.get(i - 1) + " before " + logs.get(i));
                }
            }
            Assertions.myAssertTrue(wrong.isEmpty(), column + " is not sorted " + direction + ": " + wrong);
        }
    }

    @Step("Verify sorting")
    public VisitorsLogPage verifySorting() {
        List<String> sortable = driver.findElements(By.cssSelector("th.v-data-table__th--sortable")).stream()
                .map(header -> header.getText().trim()).toList();
        Assertions.myAssertTrue(sortable.equals(List.of(ID_HEADER, DATE_HEADER)), "Sortable columns are " + sortable);

        verifySorted(ID_HEADER, Comparator.comparingInt(log -> Integer.parseInt(log.id())));
        verifySorted(DATE_HEADER, Comparator.comparing(VisitorLog::dateTime));
        return this;
    }

    // Every ID must be listed once when the sorted list is read page by page
    @Step("Verify sorting by ID is kept across pages and by Refresh")
    public VisitorsLogPage verifySortingAcrossPages() {
        Set<String> allIds = ids(getAllLogs());
        setItemsPerPage(10);
        sortBy(ID_HEADER, "asc");
        List<String> listedIds = new ArrayList<>(getDisplayedLogs().stream().map(VisitorLog::id).toList());
        goToPage("Next page");
        List<VisitorLog> secondPage = getDisplayedLogs();
        refreshTable();
        Assertions.myAssertTrue(getDisplayedLogs().equals(secondPage), "Refresh changed the page or the sorting");

        listedIds.addAll(secondPage.stream().map(VisitorLog::id).toList());
        while (isPaginationEnabled("Next page")) {
            goToPage("Next page");
            listedIds.addAll(getDisplayedLogs().stream().map(VisitorLog::id).toList());
        }
        Assertions.myAssertTrue(listedIds.equals(allIds.stream().sorted(Comparator.comparingInt(Integer::parseInt))
                .toList()), "IDs are repeated, missing or not in order across pages: " + listedIds);
        return this;
    }

    private void verifyColumns(List<String> expectedColumns) {
        List<String> columns = getColumns();
        Assertions.myAssertTrue(columns.equals(expectedColumns),
                "Expected table columns " + expectedColumns + " but found: " + columns);
    }

    // The setting is saved in the browser of the test, so a failure never changes what other users see
    @Step("Verify Table Settings hide a column, keep it hidden after a reload, and show it again")
    public VisitorsLogPage verifyTableSettings() {
        List<String> remainingColumns =
                TABLE_COLUMNS.stream().filter(column -> !column.equals(DETECTION_STATUS_HEADER)).toList();
        verifyColumns(TABLE_COLUMNS);
        toggleColumn(DETECTION_STATUS_HEADER).verifyColumns(remainingColumns);
        reloadPage().verifyColumns(remainingColumns);
        toggleColumn(DETECTION_STATUS_HEADER).verifyColumns(TABLE_COLUMNS);
        return this;
    }

    // Assertions and Validations: Vehicle entry and exit

    @Step("Verify displayed logs of vehicle {plate} are: {expectedLogs}")
    public VisitorsLogPage verifyVehicleLogs(SaudiPlate plate, List<VisitorLog> expectedLogs) {
        List<VisitorLog> logs = getVehicleLogs(plate);
        Assertions.myAssertTrue(logs.size() == expectedLogs.size() && logs.containsAll(expectedLogs),
                "Expected only the logs " + expectedLogs + " but found: " + logs);
        return this;
    }

    @Step("Verify entry log {log} of permit {permitId}")
    public VisitorsLogPage verifyEntryLog(VisitorLog log, SaudiPlate plate, String permitId, String locationId,
                                          String passageDate) {
        return verifyPassageLog(log, ENTRY, plate, permitId, locationId, passageDate);
    }

    @Step("Verify exit log {log} of permit {permitId}")
    public VisitorsLogPage verifyExitLog(VisitorLog log, SaudiPlate plate, String permitId, String locationId,
                                         String passageDate) {
        return verifyPassageLog(log, EXIT, plate, permitId, locationId, passageDate);
    }

    private VisitorsLogPage verifyPassageLog(VisitorLog log, String entryStatus, SaudiPlate plate, String permitId,
                                             String locationId, String passageDate) {
        String id = log.id();
        Assertions.myAssertEquals(getLogRow(id), getEntryStatusInTable(id), entryStatus,
                "Incorrect Entry Status of log " + id);
        Assertions.myAssertEqualsIgnoreSpaces(getLogRow(id), getPlateEnglishInTable(id),
                PermitsPage.tablePlateEnglish(plate), "Incorrect English plate of log " + id);
        Assertions.myAssertEqualsIgnoreSpaces(getLogRow(id),
                TextUtils.normalizeArabicNumbers(getPlateArabicInTable(id)),
                PermitsPage.tablePlateArabic(plate), "Incorrect Arabic plate of log " + id);
        Assertions.myAssertEquals(getLogRow(id), getDateInTable(id), passageDate + ":00",
                "Incorrect date of log " + id);

        LogDetails details = openLogDetails(id);
        Assertions.myAssertTrue(details.equals(
                        new LogDetails(permitId, VISITOR.toLowerCase(Locale.ENGLISH), plate.getPlateEn(), locationId)),
                "Log " + id + " should be linked to permit " + permitId + " at location " + locationId
                        + " but found: " + details);
        Assertions.myAssertTrue(isDisplayed(detailsTab(entryStatus)),
                "Details of log " + id + " are not shown as " + entryStatus);
        String displayedDate = getText(detailsField(entryStatus + " Date"));
        Assertions.myAssertTrue(displayedDate.equals(log.dateTime().format(DETAILS_DATE_FORMAT)),
                "Incorrect date in the details of log " + id + ": " + displayedDate);
        return closeLogDetails();
    }

    // Assertions and Validations: Detection status

    // The form is closed without being saved
    @Step("Verify status and notes are required: {id}")
    public VisitorsLogPage verifyStatusFormValidation(String id, String status) {
        clickChangeStatusBtn(id);
        clickSaveButton();
        verifyFieldIsRequired(STATUS_FIELD);
        verifyFieldIsRequired(NOTES_FIELD);

        selectFromDropdown(STATUS_FIELD, status);
        typeText(textField(NOTES_FIELD), "   ");
        clickSaveButton();
        verifyFieldIsRequired(NOTES_FIELD);
        closeDialog();
        return this;
    }

    // Saved notes are not shown anywhere in Visitors Log, so they can't be verified
    @Step("Change the Detection Status to {status} and verify nothing else changes: {plate}")
    public VisitorsLogPage verifyDetectionStatusChange(VisitorLog log, SaudiPlate plate, String status, String notes) {
        Assertions.myAssertFalse(log.detectionStatus().equals(status), "The log already has the new status: " + log);
        LogDetails details = openLogDetails(log.id());
        closeLogDetails();
        VisitorLog changedLog = new VisitorLog(log.id(), log.date(), log.plateEnglish(), log.plateArabic(), status,
                log.entryStatus());

        changeDetectionStatus(log.id(), status, notes).verifyVehicleLogs(plate, List.of(changedLog));
        open().searchVehicle(plate).verifyVehicleLogs(plate, List.of(changedLog));
        LogDetails savedDetails = openLogDetails(log.id());
        Assertions.myAssertTrue(savedDetails.equals(details),
                "Changing the status changed the log from " + details + " to " + savedDetails);
        return closeLogDetails();
    }

    // Assertions and Validations: Counters
    // It is not confirmed whether Inside counts every entry or only the vehicles that are still inside. Both give the
    // same value for the first entry of a vehicle, so Inside is only checked there and is printed in the other cases

    private static int count(List<VisitorLog> logs, String entryStatus) {
        return select(logs, log -> log.entryStatus().equals(entryStatus)).size();
    }

    // Needs the vehicle to be searched first, because the cards follow the search
    @Step("Verify the counters of {permitType} vehicle: {plate}")
    private void verifyVehicleCounters(SaudiPlate plate, String permitType) {
        List<VisitorLog> logs = getVehicleLogs(plate);
        int entries = count(logs, ENTRY);
        Map<String, Integer> expected = new LinkedHashMap<>(Map.of(EXIT_COUNTER, count(logs, EXIT),
                EMPLOYEE_COUNTER, permitType.equals(EMPLOYEE) ? entries : 0,
                VISITOR_COUNTER, permitType.equals(VISITOR) ? entries : 0));
        Map<String, Integer> counters = getCounterValues();
        if (logs.size() == 1 && entries == 1) {
            expected.put(INSIDE_COUNTER, 1);
        } else {
            System.out.println("Not checked: Inside is " + counters.remove(INSIDE_COUNTER) + " for " + logs);
        }
        Assertions.myAssertTrue(counters.equals(expected),
                "Counters of " + plate + " should be " + expected + " but are " + counters);
    }

    // Other users can add logs at the same time. Their type is unknown, so it only widens the expected change of the
    // Employee and Visitor counters. Without other logs every expected change is exact
    private static void verifyCounterChange(Snapshot before, Snapshot after, VisitorLog newLog, String permitType) {
        Set<String> previousIds = ids(before.logs());
        List<VisitorLog> addedLogs = select(after.logs(), log -> !previousIds.contains(log.id()));
        Assertions.myAssertTrue(addedLogs.contains(newLog), newLog + " is missing from the complete list");

        int entries = count(after.logs(), ENTRY);
        Map<String, Integer> counters = after.counters();
        Assertions.myAssertTrue(counters.get(EXIT_COUNTER) == count(after.logs(), EXIT)
                        && counters.get(EMPLOYEE_COUNTER) + counters.get(VISITOR_COUNTER) == entries,
                "Counters don't match the " + entries + " entries and " + count(after.logs(), EXIT)
                        + " exits of the list: " + counters);

        int newEntry = newLog.entryStatus().equals(ENTRY) ? 1 : 0;
        int otherEntries = count(addedLogs, ENTRY) - newEntry;
        int otherExits = addedLogs.size() - 1 - otherEntries;
        int insideChange = counters.get(INSIDE_COUNTER) - before.counters().get(INSIDE_COUNTER);
        if (newEntry == 1) {
            Assertions.myAssertTrue(insideChange >= 1 - otherExits && insideChange <= 1 + otherEntries,
                    INSIDE_COUNTER + " should change by 1 after " + newLog + " but changed by " + insideChange);
        } else {
            System.out.println("Not checked: Inside changed by " + insideChange + " after " + newLog);
        }
        for (Map.Entry<String, String> type
                : Map.of(EMPLOYEE, EMPLOYEE_COUNTER, VISITOR, VISITOR_COUNTER).entrySet()) {
            int expected = type.getKey().equals(permitType) ? newEntry : 0;
            int change = counters.get(type.getValue()) - before.counters().get(type.getValue());
            Assertions.myAssertTrue(change >= expected && change <= expected + otherEntries,
                    type.getValue() + " should change by " + expected + " after " + newLog + " but changed by "
                            + change + " with " + otherEntries + " entries of other vehicles");
        }
    }

    @Step("Verify the entry of {permitType} vehicle is counted: {plate}")
    public Snapshot verifyEntryCounted(Snapshot before, SaudiPlate plate, String permitType) {
        return verifyPassageCounted(before, plate, ENTRY, permitType);
    }

    @Step("Verify the exit of {permitType} vehicle is counted: {plate}")
    public Snapshot verifyExitCounted(Snapshot before, SaudiPlate plate, String permitType) {
        return verifyPassageCounted(before, plate, EXIT, permitType);
    }

    // Returns the new values to compare the next passage with
    private Snapshot verifyPassageCounted(Snapshot before, SaudiPlate plate, String entryStatus, String permitType) {
        VisitorLog newLog = open().searchLogs(plate.getPlateEn()).waitForNewLog(plate, before.logs());
        System.out.println(permitType + " log: " + newLog);
        Assertions.myAssertTrue(newLog.entryStatus().equals(entryStatus),
                "Expected an " + entryStatus + " log but found " + newLog);
        verifyVehicleCounters(plate, permitType);

        Snapshot after = openAndReadSnapshot();
        System.out.println("Counters: " + before.counters() + " -> " + after.counters());
        verifyCounterChange(before, after, newLog, permitType);
        return after;
    }

    // Assertions and Validations: Search, Location and Filters

    // Searches a plate that has a visitor permit, because the Visitor type only lists those logs
    @Step("Verify search by letters, number, complete plate and Arabic letters")
    public VisitorsLogPage verifySearch(List<VisitorLog> allLogs) {
        Map<String, String> allCounters = getCounters();
        List<VisitorLog> visitorLogs = filterLogs(null, VISITOR).getAllLogs();
        requireLogs(visitorLogs, "a log with a visitor permit");
        resetFilters();
        VisitorLog log = visitorLogs.get(0);

        verifySearchFinds(log, log.number() + " " + log.letters(),
                found -> found.plateEnglish().equals(log.plateEnglish()));
        verifySearchFinds(log, log.letters(), found -> found.letters().equals(log.letters()));
        verifySearchFinds(log, log.number(), found -> found.number().equals(log.number()));
        verifySearchFinds(log, log.arabicLetters(), found -> found.arabicLetters().equals(log.arabicLetters()));

        clearSearch().verifyCompleteList(allLogs, allCounters);
        return this;
    }

    @Step("Verify searching {text} finds {log}")
    private void verifySearchFinds(VisitorLog log, String text, Predicate<VisitorLog> isMatch) {
        List<VisitorLog> found = searchLogs(text).getAllLogs();
        Assertions.myAssertTrue(found.contains(log) && found.stream().allMatch(isMatch),
                "Searching " + text + " should find " + log + " and only matching plates but found: " + found);
        verifyCountersAddUp(found.size());
    }

    @Step("Verify a search from the second page shows its first page")
    public VisitorsLogPage verifySearchFromLaterPage() {
        List<VisitorLog> visitorLogs = filterLogs(null, VISITOR).getAllLogs();
        requireLogs(visitorLogs, "a log with a visitor permit");
        resetFilters().setItemsPerPage(10).goToPage("Next page").searchLogs(visitorLogs.get(0).letters());
        Assertions.myAssertTrue(getFooterInfo().startsWith("1-"),
                "Search does not start on its first page: " + getFooterInfo());
        return this;
    }

    @Step("Verify every log is listed under one location at most")
    public VisitorsLogPage verifyLocations(List<VisitorLog> allLogs, Map<String, List<VisitorLog>> logsByLocation) {
        Set<String> allIds = ids(allLogs);
        Set<String> listedIds = new HashSet<>();
        logsByLocation.forEach((location, logs) -> logs.forEach(log -> {
            Assertions.myAssertTrue(allIds.contains(log.id()), location + " lists an unknown log: " + log);
            Assertions.myAssertTrue(listedIds.add(log.id()), "Log is listed under more than one location: " + log);
        }));
        Assertions.myAssertFalse(listedIds.isEmpty(), "No location lists any log");
        return this;
    }

    // Uses the days around an Exit log, so both entry statuses are checked against a limited range
    @Step("Verify date range with entry status")
    public VisitorsLogPage verifyDateAndStatusFilters(List<VisitorLog> allLogs) {
        Map<String, String> allCounters = getCounters();
        List<VisitorLog> pastExits = select(allLogs, log -> log.entryStatus().equals(EXIT)
                && log.dateTime().toLocalDate().isBefore(LocalDate.now()));
        requireLogs(pastExits, "an Exit log from before today");
        LocalDate day = pastExits.get(0).dateTime().toLocalDate();

        for (String status : List.of(EXIT, ENTRY)) {
            DateRange range = filterByDates(day.minusDays(1), day.plusDays(1), status);
            List<VisitorLog> expected =
                    select(allLogs, log -> log.entryStatus().equals(status) && range.contains(log));
            verifyLogs(expected, status + " logs of " + range);
            if (!expected.isEmpty()) {
                verifyCountersAddUp(expected.size());
            }
            resetFilters();
        }
        verifyCompleteList(allLogs, allCounters);
        return this;
    }

    // The filter is applied before the location, because applying it later drops the location
    @Step("Verify filter, location and search together, and clearing them one by one")
    public VisitorsLogPage verifyCombinedFilters(List<VisitorLog> allLogs,
                                                 Map<String, List<VisitorLog>> logsByLocation) {
        Map<String, String> allCounters = getCounters();
        List<VisitorLog> visitorLogs = filterLogs(null, VISITOR).getAllLogs();
        String location = logsByLocation.keySet().stream()
                .filter(name -> !common(visitorLogs, logsByLocation.get(name)).isEmpty())
                .findFirst().orElse(null);
        Assertions.myAssertNotNull(location, "Stage has no data for this check: a visitor log with a location");
        List<VisitorLog> locationLogs = common(visitorLogs, logsByLocation.get(location));

        selectLocation(location).verifyLogs(locationLogs, "Visitor logs of " + location);

        String letters = locationLogs.get(0).letters();
        Predicate<VisitorLog> hasLetters = log -> log.letters().equals(letters);
        searchLogs(letters).verifyLogs(select(locationLogs, hasLetters), letters + " visitor logs of " + location);
        refreshTable().verifyLogs(select(locationLogs, hasLetters), "Refresh changed the search and filters");

        clearLocation().verifyLogs(select(visitorLogs, hasLetters), letters + " visitor logs");
        resetFilters();
        Assertions.myAssertTrue(getSearchText().equals(letters), "Resetting the filters changed the search text");
        clearSearch().verifyCompleteList(allLogs, allCounters);
        return this;
    }

    // Assertions and Validations: Expected behavior that Stage did not have on 2026-12-18 (defects D1 to D5)

    @Step("Verify search finds every listed plate")
    public VisitorsLogPage verifySearchFindsEveryPlate(List<VisitorLog> allLogs) {
        List<String> missing = new ArrayList<>();
        for (String letters : allLogs.stream().map(VisitorLog::letters).distinct().limit(10).toList()) {
            Set<String> found = ids(searchLogs(letters).getAllLogs());
            select(allLogs, log -> log.letters().equals(letters) && !found.contains(log.id()))
                    .forEach(log -> missing.add(log.id() + " (" + log.plateEnglish() + ")"));
        }
        Assertions.myAssertTrue(missing.isEmpty(), "D1: Search does not find these listed logs: " + missing);
        return this;
    }

    // Accepts a kept location and a cleared one. The list only has to agree with the location that is shown
    private void verifyListMatchesShownLocation(String defect, List<VisitorLog> logs,
                                                Map<String, List<VisitorLog>> logsByLocation) {
        String shown = getSelectedLocation();
        verifyLogs(shown.isEmpty() ? logs : common(logs, logsByLocation.get(shown)),
                defect + ": The Location field shows '" + shown + "' but the list does not match it");
    }

    // A location that does not have all the Exit logs, so dropping it changes the list
    private String locationWithoutEveryExit(List<VisitorLog> exits, Map<String, List<VisitorLog>> logsByLocation) {
        requireLogs(exits, "an Exit log");
        return logsByLocation.keySet().stream()
                .filter(name -> common(exits, logsByLocation.get(name)).size() < exits.size())
                .findFirst().orElseThrow();
    }

    @Step("Verify applying a filter agrees with the selected location")
    public VisitorsLogPage verifyFilterKeepsLocation(List<VisitorLog> allLogs,
                                                     Map<String, List<VisitorLog>> logsByLocation) {
        List<VisitorLog> exits = select(allLogs, log -> log.entryStatus().equals(EXIT));
        selectLocation(locationWithoutEveryExit(exits, logsByLocation)).filterLogs(EXIT, null);
        verifyListMatchesShownLocation("D2 (apply filter)", exits, logsByLocation);
        return this;
    }

    @Step("Verify resetting the filters agrees with the selected location")
    public VisitorsLogPage verifyResetKeepsLocation(List<VisitorLog> allLogs,
                                                    Map<String, List<VisitorLog>> logsByLocation) {
        List<VisitorLog> exits = select(allLogs, log -> log.entryStatus().equals(EXIT));
        filterLogs(EXIT, null).selectLocation(locationWithoutEveryExit(exits, logsByLocation)).resetFilters();
        verifyListMatchesShownLocation("D2 (reset filters)", allLogs, logsByLocation);
        return this;
    }

    // Needs a newly opened page, because the dates are only pre-filled the first time the dialog opens
    @Step("Verify entry status can be used as the only filter")
    public VisitorsLogPage verifyEntryStatusAlone(List<VisitorLog> allLogs) {
        openFilterDialog();
        chooseFilterOption(entryStatusFilter, EXIT);
        clearRequests();
        clickInOverlay(submitFilterBtn);
        String result = wait.until(d -> (String) js.executeScript(
                "const dialog = [...document.querySelectorAll('.v-dialog .v-overlay__content')]"
                        + ".find(content => content.getClientRects().length);"
                        + "if (!dialog) return 'closed';"
                        + "const message = dialog.querySelector('.v-messages__message');"
                        + "return message && message.innerText.trim() ? message.innerText.trim() : null;"));
        Assertions.myAssertTrue(result.equals("closed"),
                "D3: Filtering by Entry Status alone is rejected with: " + result);
        waitForTable(url -> !queryParameter(url, "entry_status").isEmpty(), true);
        closeFilterMenu();
        verifyLogs(select(allLogs, log -> log.entryStatus().equals(EXIT)), "D3: Exit logs");
        return this;
    }

    @Step("Verify the Type filter agrees with the Employee and Visitor counters")
    public VisitorsLogPage verifyTypeFilterMatchesCounters() {
        Map<String, String> counters = getCounters();
        List<String> differences = new ArrayList<>();
        for (Map.Entry<String, String> type
                : Map.of(EMPLOYEE, EMPLOYEE_COUNTER, VISITOR, VISITOR_COUNTER).entrySet()) {
            List<VisitorLog> entries =
                    select(filterLogs(null, type.getKey()).getAllLogs(), log -> log.entryStatus().equals(ENTRY));
            if (!counters.get(type.getValue()).equals(String.valueOf(entries.size()))) {
                differences.add(type.getValue() + " is " + counters.get(type.getValue()) + " but the "
                        + type.getKey() + " filter lists " + entries.size() + " entries");
            }
            resetFilters();
        }
        Assertions.myAssertTrue(differences.isEmpty(), "D4: " + differences);
        return this;
    }

    @Step("Verify a search without results shows a message and zero in every counter")
    public VisitorsLogPage verifyEmptyResult() {
        searchLogs(UNKNOWN_PLATE);
        Assertions.myAssertTrue(getDisplayedLogs().isEmpty(), "Unexpected logs: " + getDisplayedLogs());
        String message = driver.findElement(By.cssSelector("tr.v-data-table-rows-no-data")).getText().trim();
        Map<String, String> counters = getCounters();
        Assertions.myAssertTrue(message.equals("No data available")
                        && counters.values().stream().allMatch("0"::equals),
                "D5: Expected 'No data available' and zero counters but found '" + message + "' and " + counters);
        return this;
    }

    // Assertions and Validations: Export

    // A finished month, so no new log can change the expected result. The one with most logs checks the most
    private static YearMonth exportMonth(List<VisitorLog> allLogs) {
        YearMonth currentMonth = YearMonth.now();
        return allLogs.stream().map(log -> YearMonth.from(log.dateTime()))
                .filter(month -> month.isBefore(currentMonth))
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                .entrySet().stream().max(Map.Entry.comparingByValue())
                .orElseThrow(() -> new AssertionError("Stage has no logs before " + currentMonth)).getKey();
    }

    private static List<VisitorLog> logsOf(YearMonth month, List<VisitorLog> logs) {
        return select(logs, log -> YearMonth.from(log.dateTime()).equals(month));
    }

    @Step("Verify the Export dialog starts with today, no filters and PDF")
    public VisitorsLogPage verifyExportDialog() {
        openExportDialog();
        String today = LocalDate.now().toString();
        Assertions.myAssertTrue(getFilterDate(START_DATE).equals(today) && getFilterDate(END_DATE).equals(today),
                "Export dates should start as " + today + " but are " + getFilterDate(START_DATE) + " and "
                        + getFilterDate(END_DATE));
        Assertions.myAssertTrue(driver.findElement(entryStatusFilter).getText().isBlank()
                && driver.findElement(typeFilter).getText().isBlank(), "Export dialog starts with a filter");
        Assertions.myAssertTrue("pdf".equals(driver.findElement(selectedFileType).getDomProperty("value")),
                "PDF is not the selected file type");
        return cancelExport();
    }

    @Step("Verify Excel export of a month")
    public VisitorsLogPage verifyExcelExport(List<VisitorLog> allLogs) {
        YearMonth month = exportMonth(allLogs);
        return verifyExcelExport(month, null, null, logsOf(month, allLogs));
    }

    @Step("Verify Excel export filtered by Exit")
    public VisitorsLogPage verifyExcelExportByEntryStatus(List<VisitorLog> allLogs) {
        YearMonth month = exportMonth(allLogs);
        return verifyExcelExport(month, EXIT, null,
                select(logsOf(month, allLogs), log -> log.entryStatus().equals(EXIT)));
    }

    // The table does not show the type, so the expected logs are the ones its own Type filter lists
    @Step("Verify Excel export filtered by Visitor")
    public VisitorsLogPage verifyExcelExportByType(List<VisitorLog> allLogs) {
        YearMonth month = exportMonth(allLogs);
        List<VisitorLog> visitorLogs = logsOf(month, filterLogs(null, VISITOR).getAllLogs());
        return open().verifyExcelExport(month, null, VISITOR, visitorLogs);
    }

    private VisitorsLogPage verifyExcelExport(YearMonth month, String entryStatus, String type,
                                              List<VisitorLog> expectedLogs) {
        requireLogs(expectedLogs, month + " logs with entry status " + entryStatus + " and type " + type);
        verifyExportedRows(ExcelReader.readRows(exportAndDownload(month, entryStatus, type, EXCEL)), expectedLogs,
                type);
        return this;
    }

    // The file separates the letters and digits of a plate and adds invisible direction marks to the Arabic one
    private static String plainPlate(String plate) {
        return plate.replaceAll("[\\s\\p{Cf}]", "");
    }

    // The table shows "HAH - 1515" and the file "1 5 1 5 H A H". The Arabic plate has the letters first in both
    private static String toExportedRow(VisitorLog log) {
        return String.join(" | ", plainPlate(log.plateArabic().replace(" - ", "")), log.number() + log.letters(),
                log.dateTime().format(EXPORT_DATE_FORMAT), log.entryStatus());
    }

    // The file has no log ID, so complete rows are compared as sorted lists, which also finds repeated or missing
    // rows among logs of the same vehicle and minute
    private void verifyExportedRows(List<List<String>> rows, List<VisitorLog> expectedLogs, String type) {
        Assertions.myAssertTrue(!rows.isEmpty() && rows.get(0).equals(EXPORT_COLUMNS),
                "Incorrect export columns: " + rows);
        List<List<String>> records = rows.subList(1, rows.size());
        List<String> exported = records.stream().map(row -> String.join(" | ", plainPlate(row.get(0)),
                plainPlate(row.get(1)), row.get(2), row.get(4))).sorted().toList();
        List<String> expected = expectedLogs.stream().map(VisitorsLogPage::toExportedRow).sorted().toList();
        Assertions.myAssertTrue(exported.equals(expected),
                "Exported logs don't match the table. Expected " + expected + " but exported " + exported);
        Assertions.myAssertTrue(type == null || records.stream().allMatch(row -> row.get(3).equalsIgnoreCase(type)),
                "Export of type " + type + " has other types: " + records);
    }

    // Only checks that the file is a complete PDF. Reading its text needs a PDF library
    @Step("Verify PDF export of a month")
    public VisitorsLogPage verifyPdfExport(List<VisitorLog> allLogs) {
        Path file = exportAndDownload(exportMonth(allLogs), null, null, PDF);
        try {
            String content = Files.readString(file, StandardCharsets.ISO_8859_1);
            Assertions.myAssertTrue(content.startsWith("%PDF-") && content.stripTrailing().endsWith("%%EOF"),
                    "The exported file is not a complete PDF: " + file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return this;
    }
}
