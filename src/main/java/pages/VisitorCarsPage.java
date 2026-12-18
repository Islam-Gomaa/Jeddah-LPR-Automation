package pages;

import api.SaudiPlate;
import api.SaudiPlateGenerator;
import io.qameta.allure.Step;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.openqa.selenium.*;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import utilities.ConfigReader;
import utilities.ExcelReader;
import utilities.FileDownloads;
import utils.Assertions;

public class VisitorCarsPage extends BasePage<VisitorCarsPage> {

    public record VisitorCar(String id, String plate, String creationDate, String status) {
    }

    public record Counters(int total, int blocked, int active) {
    }

    public record Export(int id, String status) {
    }

    private static final int MAX_ITEMS_PER_PAGE = 100;

    private static final DateTimeFormatter DAY_ARIA_LABEL_FORMAT =
            DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);

    private static final DateTimeFormatter TABLE_DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter EXPORT_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final ZoneId EXPORT_ZONE = ZoneId.of("Asia/Riyadh");

    private static final String CREATION_DATE_COLUMN = "Creation Date";
    private static final List<String> TABLE_COLUMNS =
            List.of("ID", "Plate Number (English)", CREATION_DATE_COLUMN, "Car Status", "Management");
    private static final List<String> EXPORT_COLUMNS = List.of("ID", "Plate", "Created at", "Status");

    private final WebDriverWait wait;
    private final JavascriptExecutor js;

    public VisitorCarsPage(WebDriver driver) {
        super(driver);
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        this.js = (JavascriptExecutor) driver;
    }

    // Menus and dialogs are covered by their backdrop while they open, so a covered click is tried again
    private void clickInOverlay(By locator) {
        new WebDriverWait(driver, Duration.ofSeconds(10))
                .ignoring(ElementClickInterceptedException.class)
                .until(d -> {
                    d.findElement(locator).click();
                    return true;
                });
    }

    // The transparent backdrop of a menu or date picker blocks the page until its closing animation ends
    private void waitForMenuToClose() {
        wait.until(d -> Boolean.TRUE.equals(js.executeScript(
                "return !document.querySelector('.v-overlay__scrim.bg-transparent');")));
    }

    // A closing dialog also stays above the page until its animation ends
    private void waitForDialogToClose() {
        wait.until(d -> Boolean.TRUE.equals(js.executeScript(
                "return !document.querySelector('.v-overlay__scrim')"
                        + " && ![...document.querySelectorAll('.v-dialog .v-overlay__content')]"
                        + ".some(dialog => dialog.getClientRects().length);")));
    }

    // Locators: Pop-ups

    private final By popupConfirmBtn = By.cssSelector(".swal2-confirm");

    private final By popupTitle = By.cssSelector(".swal2-title");

    private final By popupText = By.cssSelector(".swal2-html-container");

    // Locators: Search, Filter and Toolbar

    // The Status placeholder disappears once a value is selected, so it can't be used as a locator
    private static final String STATUS_FILTER =
            "//div[contains(@class,'v-field') and @role='combobox']"
                    + "[not(ancestor::div[contains(@class,'v-data-table-footer')])]"
                    + "[not(ancestor::div[contains(@class,'v-dialog')])]";

    private final By statusFilter = By.xpath(STATUS_FILTER);

    private final By clearStatusIcon =
            By.xpath(STATUS_FILTER + "//div[contains(@class,'v-field__clearable')]/i");

    private final By searchField = By.cssSelector("[class*='searching'] .v-field");

    private final By searchInput = By.cssSelector("[class*='searching'] input[placeholder='Search']");

    private final By clearSearchIcon = By.cssSelector("[class*='searching'] .v-field__clearable i");

    private final By itemsPerPage =
            By.xpath("//div[contains(@class,'v-data-table-footer')]//div[@role='combobox']");

    private final By footerInfo = By.cssSelector(".v-data-table-footer__info");

    private final By applyColumnsBtn =
            By.xpath("//div[contains(@class,'v-overlay--active')]//button[normalize-space()='Apply']");

    // The toolbar buttons only have an icon, so they are located by their order
    private By toolbarBtn(int position) {
        return By.xpath("(//button[contains(@class,'bg-filter-btn')])[" + position + "]");
    }

    private final By allDownloadsBtn = toolbarBtn(1);
    private final By tableSettingsBtn = toolbarBtn(2);
    private final By showDeletedBtn = toolbarBtn(3);
    private final By exportBtn = toolbarBtn(4);
    private final By refreshBtn = toolbarBtn(5);

    private By dropdownOption(String optionText) {
        return By.xpath("//div[contains(@class,'v-menu') and contains(@class,'v-overlay--active')]"
                + "//div[@role='option'][normalize-space()='" + optionText + "']");
    }

    private By columnCheckbox(String column) {
        return By.xpath("//div[contains(@class,'v-overlay--active')]//label[normalize-space()='" + column + "']");
    }

    private By paginationBtn(String label) {
        return By.xpath("//div[contains(@class,'v-data-table-footer')]//button[@aria-label='" + label + "']");
    }

    private By counter(String title) {
        return By.xpath("//div[contains(@class,'card')][.//h3[normalize-space()='" + title + "']]//p");
    }

    // Locators: Export

    private static final String DIALOG = "//div[contains(@class,'v-dialog')]";

    private final By exportStartDate = By.xpath(DIALOG + "//input[@placeholder='Start Date']");

    private final By exportStatus = By.xpath(DIALOG + "//form//div[@role='combobox']");

    private final By excelOption = By.xpath(DIALOG + "//label[normalize-space()='Excel']");

    private final By submitExportBtn = By.xpath(DIALOG + "//button[@type='submit']");

    private final By previousYearBtn =
            By.cssSelector(".picker-container button[aria-label='Previous year']");

    private final By confirmDateBtn = By.xpath(
            "//div[contains(@class,'picker-actions')]//button[normalize-space()='Confirm']");

    private final By latestExportRow = By.xpath("(" + DIALOG + "//tbody/tr[td[2]])[1]");

    private final By closeDownloadsBtn = By.xpath(DIALOG + "//button[normalize-space()='Close']");

    private By calendarDay(LocalDate date) {
        return By.xpath("//div[contains(@class,'picker-container')]"
                + "//button[contains(@class,'v-date-picker-month__day-btn')"
                + " and contains(@aria-label, ', " + date.format(DAY_ARIA_LABEL_FORMAT) + "')]");
    }

    private By exportDownloadBtn(int exportId) {
        return By.xpath(DIALOG + "//tbody/tr[td[2][normalize-space()='" + exportId + "']]/td[last()]//button");
    }

    // Locators: Table

    private String carRow(SaudiPlate plate) {
        return "//tbody//tr[td[2]"
                + "[.//span[normalize-space()='" + plate.getPlateEn().split(" ")[1] + "']]"
                + "[.//span[normalize-space()='" + plate.getPlateNumber() + "']]]";
    }

    private By carChangeStatusBtn(SaudiPlate plate) {
        return By.xpath(carRow(plate) + "//button[contains(@class,'edit')]");
    }

    private By carDeleteBtn(SaudiPlate plate) {
        return By.xpath(carRow(plate) + "//button[contains(@class,'delete')]");
    }

    // Table loading
    // A failed request leaves the same empty table as a search without results, so loading is confirmed
    // by the responses of the list and counters requests and not only by what the table shows

    private static final String CLEAR_REQUESTS_SCRIPT = "performance.clearResourceTimings();";

    private static final String TABLE_STATE_SCRIPT =
            "const last = path => performance.getEntriesByType('resource')"
                    + ".filter(e => e.name.includes(path)).map(e => [e.name, e.responseStatus]).pop();"
                    + "const footer = document.querySelector('.v-data-table-footer__info');"
                    + "const range = footer && footer.innerText.match(/(\\d+)-(\\d+) of (\\d+)/);"
                    + "const rows = document.querySelectorAll('.v-data-table tbody tr.v-data-table__tr').length;"
                    + "return {list: last('/visitor-cars?'), counters: last('/visitor-cars/cards?'),"
                    + " rendered: !!range && !document.querySelector('.v-data-table-rows-loading')"
                    + " && rows === (range[3] === '0' ? 0 : range[2] - range[1] + 1)};";

    private static String queryParameter(String url, String name) {
        for (String parameter : url.substring(url.indexOf('?') + 1).split("&")) {
            if (parameter.startsWith(name + "=")) {
                return URLDecoder.decode(parameter.substring(name.length() + 1), StandardCharsets.UTF_8);
            }
        }
        return "";
    }

    private static boolean isSuccessful(Object response, Predicate<String> expectedRequest) {
        if (response == null) {
            return false;
        }
        String url = (String) ((List<?>) response).get(0);
        long status = ((Number) ((List<?>) response).get(1)).longValue();
        if (!expectedRequest.test(url)) {
            return false;
        }
        if (status != 200) {
            throw new IllegalStateException("Visitor Cars request failed with status " + status + ": " + url);
        }
        return true;
    }

    private VisitorCarsPage waitForTable(Predicate<String> expectedRequest) {
        return waitForTable(expectedRequest, true);
    }

    private VisitorCarsPage waitForTable(Predicate<String> expectedRequest, boolean listIsReloaded) {
        new WebDriverWait(driver, Duration.ofSeconds(20))
                .withMessage(() -> "Visitor Cars table did not load: " + js.executeScript(TABLE_STATE_SCRIPT))
                .until(d -> {
                    Map<?, ?> state = (Map<?, ?>) js.executeScript(TABLE_STATE_SCRIPT);
                    return (!listIsReloaded || isSuccessful(state.get("list"), expectedRequest))
                            && isSuccessful(state.get("counters"), expectedRequest)
                            && Boolean.TRUE.equals(state.get("rendered"));
                });
        return this;
    }

    private VisitorCarsPage loadTable(Runnable action, Predicate<String> expectedRequest) {
        js.executeScript(CLEAR_REQUESTS_SCRIPT);
        action.run();
        return waitForTable(expectedRequest);
    }

    @Step("Wait for Visitor Cars table to load")
    public VisitorCarsPage waitForTableToLoad() {
        return waitForTable(url -> true);
    }

    // Search and Filter

    @Step("Search cars: {text}")
    public VisitorCarsPage searchCars(String text) {
        return loadTable(() -> searchInputs(text), url -> queryParameter(url, "search").equals(text));
    }

    // The clear icons are only shown while the field is hovered
    private void clickClearIcon(By field, By icon) {
        new Actions(driver).moveToElement(driver.findElement(field)).perform();
        wait.until(ExpectedConditions.elementToBeClickable(icon)).click();
    }

    @Step("Clear search")
    public VisitorCarsPage clearSearch() {
        return loadTable(() -> clickClearIcon(searchField, clearSearchIcon),
                url -> queryParameter(url, "search").isEmpty());
    }

    @Step("Get search text")
    public String getSearchText() {
        return driver.findElement(searchInput).getDomProperty("value");
    }

    @Step("Filter by status: {status}")
    public VisitorCarsPage filterByStatus(String status) {
        return loadTable(() -> {
            click(statusFilter);
            clickInOverlay(dropdownOption(status));
            waitForMenuToClose();
        }, url -> !queryParameter(url, "status").isEmpty());
    }

    @Step("Clear status filter")
    public VisitorCarsPage clearStatusFilter() {
        return loadTable(() -> clickClearIcon(statusFilter, clearStatusIcon),
                url -> queryParameter(url, "status").isEmpty());
    }

    @Step("Get selected status filter")
    public String getSelectedStatusFilter() {
        return driver.findElement(statusFilter).getText().trim();
    }

    // Table

    @Step("Get displayed cars")
    public List<VisitorCar> getDisplayedCars() {
        List<?> rows = (List<?>) js.executeScript(
                "return [...document.querySelectorAll('.v-data-table tbody tr.v-data-table__tr')]"
                        + ".map(r => [...r.children].map(c => c.innerText.replace(/\\s+/g, ' ').trim()));");
        List<VisitorCar> cars = new ArrayList<>();
        for (Object row : rows) {
            List<?> cells = (List<?>) row;
            cars.add(new VisitorCar((String) cells.get(0), (String) cells.get(1),
                    (String) cells.get(2), (String) cells.get(3)));
        }
        return cars;
    }

    @Step("Get cars of all pages")
    public List<VisitorCar> getAllCars() {
        if (!getItemsPerPage().equals(String.valueOf(MAX_ITEMS_PER_PAGE))) {
            setItemsPerPage(MAX_ITEMS_PER_PAGE);
        }
        List<VisitorCar> cars = new ArrayList<>(getDisplayedCars());
        while (isPaginationEnabled("Next page")) {
            goToPage("Next page");
            cars.addAll(getDisplayedCars());
        }
        if (isPaginationEnabled("First page")) {
            goToPage("First page");
        }
        return cars;
    }

    // Plate as the table shows it, e.g. "SEJ - 6423"
    public static String tablePlate(SaudiPlate plate) {
        return plate.getPlateEn().split(" ")[1] + " - " + plate.getPlateNumber();
    }

    @Step("Get car row: {plate}")
    public WebElement getCarRow(SaudiPlate plate) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(By.xpath(carRow(plate))));
    }

    @Step("Get table columns")
    public List<String> getColumns() {
        return driver.findElements(By.cssSelector(".v-data-table thead th")).stream()
                .map(header -> header.getText().trim()).toList();
    }

    @Step("Get counters")
    public Counters getCounters() {
        return new Counters(Integer.parseInt(getText(counter("Total vehicles")).trim()),
                Integer.parseInt(getText(counter("Blocked vehicles")).trim()),
                Integer.parseInt(getText(counter("Active vehicles")).trim()));
    }

    // Pagination and Toolbar

    // Range and total under the table, e.g. "1-10 of 64"
    @Step("Get footer info")
    public String getFooterInfo() {
        return driver.findElement(footerInfo).getText().trim();
    }

    @Step("Get items per page")
    public String getItemsPerPage() {
        return driver.findElement(itemsPerPage).getText().trim();
    }

    @Step("Set items per page: {count}")
    public VisitorCarsPage setItemsPerPage(int count) {
        return loadTable(() -> {
            click(itemsPerPage);
            clickInOverlay(dropdownOption(String.valueOf(count)));
            waitForMenuToClose();
        }, url -> queryParameter(url, "pageSize").equals(String.valueOf(count)));
    }

    @Step("Check pagination button is enabled: {label}")
    public boolean isPaginationEnabled(String label) {
        return driver.findElement(paginationBtn(label)).isEnabled();
    }

    @Step("Go to page: {label}")
    public VisitorCarsPage goToPage(String label) {
        return loadTable(() -> click(paginationBtn(label)), url -> true);
    }

    @Step("Refresh table")
    public VisitorCarsPage refreshTable() {
        return loadTable(() -> click(refreshBtn), url -> true);
    }

    @Step("Show deleted cars: {show}")
    public VisitorCarsPage showDeleted(boolean show) {
        return loadTable(() -> click(showDeletedBtn),
                url -> queryParameter(url, "trashed").equals(show ? "1" : "0"));
    }

    @Step("Toggle column in table settings: {column}")
    public VisitorCarsPage toggleColumn(String column) {
        click(tableSettingsBtn);
        clickInOverlay(columnCheckbox(column));
        WebElement apply = wait.until(ExpectedConditions.elementToBeClickable(applyColumnsBtn));
        apply.click();
        waitForMenuToClose();
        return this;
    }

    // Change Status and Delete

    @Step("Click change status button: {plate}")
    public VisitorCarsPage clickChangeStatusBtn(SaudiPlate plate) {
        getCarRow(plate);
        click(carChangeStatusBtn(plate));
        return this;
    }

    @Step("Click delete button: {plate}")
    public VisitorCarsPage clickDeleteBtn(SaudiPlate plate) {
        getCarRow(plate);
        click(carDeleteBtn(plate));
        return this;
    }

    private void confirmPopup(String successMessage) {
        wait.until(ExpectedConditions.elementToBeClickable(popupConfirmBtn)).click();
        waitForSuccessMessage(successMessage);
    }

    // The page updates the row itself and only requests the counters again
    private VisitorCarsPage confirmStatusChange(String successMessage) {
        js.executeScript(CLEAR_REQUESTS_SCRIPT);
        confirmPopup(successMessage);
        return waitForTable(url -> true, false);
    }

    private VisitorCarsPage confirmDelete(String successMessage) {
        return loadTable(() -> confirmPopup(successMessage), url -> true);
    }

    // Export

    // A click is lost while the picker is still opening, so it is repeated only if the year did not change
    private void goToPreviousYear(int expectedYear) {
        new WebDriverWait(driver, Duration.ofSeconds(15))
                .withMessage("Date picker did not go to " + expectedYear)
                .until(d -> {
                    clickInOverlay(previousYearBtn);
                    try {
                        return new WebDriverWait(driver, Duration.ofSeconds(2)).until(x -> isYearDisplayed(expectedYear));
                    } catch (TimeoutException e) {
                        if (isYearDisplayed(expectedYear + 1)) {
                            return false;
                        }
                        throw e;
                    }
                });
    }

    private boolean isYearDisplayed(int year) {
        return Boolean.TRUE.equals(js.executeScript(
                "const day = document.querySelector('.picker-container .v-date-picker-month__day-btn[aria-label]');"
                        + "return !!day && day.ariaLabel.endsWith(', ' + arguments[0]);", year));
    }

    // The dialog starts with today as the start and end date. Going back whole years keeps the same day
    @Step("Export to Excel from {yearsBack} years ago until today with status: {status}")
    public VisitorCarsPage exportToExcel(int yearsBack, String status) {
        click(exportBtn);
        WebElement startDate = wait.until(ExpectedConditions.elementToBeClickable(exportStartDate));
        LocalDate from = LocalDate.parse(startDate.getDomProperty("value")).minusYears(yearsBack);
        clickInOverlay(exportStartDate);
        for (int i = 1; i <= yearsBack; i++) {
            goToPreviousYear(from.getYear() + yearsBack - i);
        }
        WebElement day = wait.until(ExpectedConditions.presenceOfElementLocated(calendarDay(from)));
        js.executeScript("arguments[0].click();", day);
        clickInOverlay(confirmDateBtn);
        wait.until(ExpectedConditions.domPropertyToBe(startDate, "value", from.toString()));
        waitForMenuToClose();

        if (status != null) {
            click(exportStatus);
            clickInOverlay(dropdownOption(status));
            waitForMenuToClose();
        }
        click(excelOption);
        click(submitExportBtn);
        waitForSuccessMessage("your exports request is processing");
        waitForDialogToClose();
        return this;
    }

    // Reads the newest entry of the All Downloads dialog and closes the dialog
    @Step("Get latest export")
    public Export getLatestExport() {
        click(allDownloadsBtn);
        List<WebElement> cells = wait.until(ExpectedConditions.visibilityOfElementLocated(latestExportRow))
                .findElements(By.tagName("td"));
        Export export = new Export(Integer.parseInt(cells.get(1).getText().trim()), cells.get(5).getText().trim());
        clickInOverlay(closeDownloadsBtn);
        waitForDialogToClose();
        return export;
    }

    @Step("Wait for an export newer than {previousId} to be ready")
    public Export waitForNewExport(int previousId) {
        return new WebDriverWait(driver, Duration.ofSeconds(60))
                .withMessage("The requested export did not become ready")
                .until(d -> {
                    Export export = getLatestExport();
                    return export.id() > previousId && export.status().equals("Ready") ? export : null;
                });
    }

    @Step("Download export: {exportId}")
    public VisitorCarsPage downloadExport(int exportId) {
        click(allDownloadsBtn);
        clickInOverlay(exportDownloadBtn(exportId));
        clickInOverlay(closeDownloadsBtn);
        waitForDialogToClose();
        return this;
    }

    // Helpers: Car records

    // Loads the system first because the Visits menu must be collapsed before opening a page from it
    @Step("Open Visitor Cars page")
    public VisitorCarsPage open() {
        driver.get(ConfigReader.get("baseUrl"));
        openVisitorCars();
        return waitForTableToLoad();
    }

    @Step("Search car: {plate}")
    public VisitorCarsPage searchCar(SaudiPlate plate) {
        return searchCars(plate.getPlateEn());
    }

    @Step("Search car and check it is listed: {plate}")
    public boolean isCarListed(SaudiPlate plate) {
        return !searchCar(plate).getDisplayedCars().isEmpty();
    }

    @Step("Get displayed car: {plate}")
    public VisitorCar getDisplayedCar(SaudiPlate plate) {
        return getDisplayedCars().stream()
                .filter(car -> car.plate().equals(tablePlate(plate)))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("Car is not displayed: " + plate));
    }

    public static int countByStatus(List<VisitorCar> cars, String status) {
        return (int) cars.stream().filter(car -> car.status().equals(status)).count();
    }

    // The actions below verify the confirmation before accepting it, so a wrong popup is never confirmed

    @Step("Block car: {plate}")
    public VisitorCarsPage blockCar(SaudiPlate plate) {
        return clickChangeStatusBtn(plate)
                .verifyConfirmation("Change Status", "Are you sure you want to change the car status to Inactive?")
                .confirmStatusChange("The car has been blocked successfully");
    }

    @Step("Activate car: {plate}")
    public VisitorCarsPage activateCar(SaudiPlate plate) {
        return clickChangeStatusBtn(plate)
                .verifyConfirmation("Change Status", "Are you sure you want to change the car status to Active?")
                .confirmStatusChange("The car has been unblocked successfully");
    }

    @Step("Delete car: {plate}")
    public VisitorCarsPage deleteCar(SaudiPlate plate) {
        return clickDeleteBtn(plate)
                .verifyConfirmation("Delete", "Are you sure you want to delete " + plate.getPlateEn() + "?")
                .confirmDelete("Deleted successfully");
    }

    // Returns false when no car has the plate
    @Step("Open Visitor Cars page and delete car if listed: {plate}")
    public boolean openAndDeleteCarIfListed(SaudiPlate plate) {
        if (!open().isCarListed(plate)) {
            return false;
        }
        deleteCar(plate);
        return true;
    }

    // Requests an Excel export, downloads it and returns its rows, starting with the column names
    @Step("Export cars to Excel and read the file, status: {status}")
    public List<List<String>> exportAndReadCars(int yearsBack, String status) {
        int previousExportId = getLatestExport().id();
        int exportId = exportToExcel(yearsBack, status).waitForNewExport(previousExportId).id();

        Path folder = FileDownloads.useNewFolder(driver);
        downloadExport(exportId);
        return ExcelReader.readRows(FileDownloads.waitForFile(driver, folder, ".xlsx"));
    }

    // Assertions and Validations

    @Step("Verify confirmation: {expectedText}")
    public VisitorCarsPage verifyConfirmation(String expectedTitle, String expectedText) {
        WebElement title = wait.until(ExpectedConditions.visibilityOfElementLocated(popupTitle));
        Assertions.myAssertEquals(title, title.getText(), expectedTitle, "Incorrect confirmation title");
        WebElement text = wait.until(ExpectedConditions.visibilityOfElementLocated(popupText));
        Assertions.myAssertEquals(text, text.getText(), expectedText, "Incorrect confirmation message");
        return this;
    }

    @Step("Verify no car uses the plate: {plate}")
    public VisitorCarsPage verifyPlateIsUnused(SaudiPlate plate) {
        Assertions.myAssertFalse(isCarListed(plate), "A car already exists for the generated plate: " + plate);
        return this;
    }

    @Step("Verify only this car is displayed: {plate}")
    public VisitorCarsPage verifyOnlyCarDisplayed(SaudiPlate plate) {
        List<VisitorCar> cars = getDisplayedCars();
        Assertions.myAssertTrue(cars.size() == 1 && cars.get(0).plate().equals(tablePlate(plate)),
                "Expected only the car " + plate.getPlateEn() + " but found: " + cars);
        return this;
    }

    @Step("Verify no cars are displayed")
    public VisitorCarsPage verifyNoCarsDisplayed() {
        List<VisitorCar> cars = getDisplayedCars();
        Assertions.myAssertTrue(cars.isEmpty(), "Expected no cars but found: " + cars);
        return this;
    }

    @Step("Verify car status is {expectedStatus}: {plate}")
    public VisitorCarsPage verifyCarStatus(SaudiPlate plate, String expectedStatus) {
        verifyOnlyCarDisplayed(plate);
        Assertions.myAssertEquals(getCarRow(plate), getDisplayedCar(plate).status(), expectedStatus,
                "Incorrect car status in Visitor Cars");
        return this;
    }

    @Step("Verify car is a new record: {plate}")
    public VisitorCarsPage verifyCarIsNew(SaudiPlate plate, List<VisitorCar> previousCars) {
        VisitorCar car = getDisplayedCar(plate);
        Assertions.myAssertTrue(previousCars.stream().noneMatch(previous -> previous.id().equals(car.id())),
                "Car existed before the permit was created: " + car);
        return this;
    }

    @Step("Verify creation date is {expectedDate}: {plate}")
    public VisitorCarsPage verifyCreationDate(SaudiPlate plate, String expectedDate) {
        Assertions.myAssertEquals(getCarRow(plate), getDisplayedCar(plate).creationDate(), expectedDate,
                "Incorrect creation date in Visitor Cars");
        return this;
    }

    @Step("Verify car is in the complete list: {plate}")
    public VisitorCarsPage verifyCarInCompleteList(SaudiPlate plate) {
        Assertions.myAssertTrue(getAllCars().stream().anyMatch(car -> car.plate().equals(tablePlate(plate))),
                "Car is not in the complete list: " + plate);
        return this;
    }

    @Step("Verify car is not in the complete list: {deletedCar}")
    public VisitorCarsPage verifyCarNotInCompleteList(VisitorCar deletedCar) {
        List<VisitorCar> cars = getAllCars();
        Assertions.myAssertFalse(cars.isEmpty(), "The complete list is empty after the delete");
        Assertions.myAssertTrue(cars.stream().noneMatch(car -> car.id().equals(deletedCar.id())
                        || car.plate().equals(deletedCar.plate())),
                "Deleted car is still in the complete list: " + deletedCar);
        return this;
    }

    @Step("Verify the complete list is restored")
    public VisitorCarsPage verifyCompleteList(List<VisitorCar> expectedCars) {
        Assertions.myAssertTrue(new HashSet<>(getAllCars()).equals(new HashSet<>(expectedCars)),
                "Complete list is not restored after clearing the search and the filter");
        return this;
    }

    private void verifyAllHaveStatus(List<VisitorCar> cars, String status) {
        Assertions.myAssertTrue(!cars.isEmpty() && cars.stream().allMatch(car -> car.status().equals(status)),
                "Expected only " + status + " cars but found: " + cars);
    }

    // Leaves the table filtered by the second status
    @Step("Filter by {firstStatus} then {secondStatus} and verify both lists")
    public VisitorCarsPage verifyStatusFilters(String firstStatus, String secondStatus, List<VisitorCar> allCars) {
        List<VisitorCar> firstCars = filterByStatus(firstStatus).getAllCars();
        verifyAllHaveStatus(firstCars, firstStatus);
        List<VisitorCar> secondCars = filterByStatus(secondStatus).getAllCars();
        verifyAllHaveStatus(secondCars, secondStatus);
        Assertions.myAssertTrue(firstCars.size() + secondCars.size() == new HashSet<>(allCars).size(),
                firstStatus + " and " + secondStatus + " cars don't add up to the complete list");
        return this;
    }

    @Step("Verify counters: total {total}, blocked {blocked}, active {active}")
    public VisitorCarsPage verifyCounters(int total, int blocked, int active) {
        Counters counters = getCounters();
        Assertions.myAssertTrue(counters.equals(new Counters(total, blocked, active)),
                "Expected total " + total + ", blocked " + blocked + ", active " + active
                        + " but found: " + counters);
        return this;
    }

    // Compares the counters with the complete list, so cars changed by other Stage users don't affect the result
    @Step("Verify counters match the complete list")
    public VisitorCarsPage verifyCountersMatchList(String blockedStatus) {
        List<VisitorCar> cars = getAllCars();
        Counters counters = getCounters();
        int blocked = countByStatus(cars, blockedStatus);

        Assertions.myAssertTrue(counters.total() == counters.active() + counters.blocked(),
                "Total is not the sum of Active and Blocked: " + counters);
        return verifyCounters(cars.size(), blocked, cars.size() - blocked);
    }

    // A null status exports every car. Exports of the same dates replace each other, so each one is read
    // before the next one is requested
    @Step("Export cars and verify the file matches the table, status: {status}")
    public VisitorCarsPage verifyExport(List<VisitorCar> allCars, String status) {
        LocalDate oldest = allCars.stream()
                .map(car -> LocalDate.parse(car.creationDate(), TABLE_DATE_FORMAT))
                .min(LocalDate::compareTo).orElseThrow();
        int yearsBack = LocalDate.now().getYear() - oldest.getYear() + 1;

        verifyExportedRows(exportAndReadCars(yearsBack, status), allCars.stream()
                .filter(car -> status == null || car.status().equals(status)).toList());
        return this;
    }

    private void verifyExportedRows(List<List<String>> rows, List<VisitorCar> displayedCars) {
        Assertions.myAssertTrue(!rows.isEmpty() && rows.get(0).equals(EXPORT_COLUMNS),
                "Incorrect export columns: " + rows);
        List<List<String>> records = rows.subList(1, rows.size());
        Assertions.myAssertTrue(records.stream().map(record -> record.get(0)).distinct().count() == records.size(),
                "Export contains duplicated records");
        Map<String, List<String>> exported = records.stream()
                .collect(Collectors.toMap(record -> record.get(0), Function.identity()));

        Assertions.myAssertTrue(exported.keySet().equals(
                        displayedCars.stream().map(VisitorCar::id).collect(Collectors.toSet())),
                "Exported IDs " + exported.keySet() + " don't match the displayed cars: " + displayedCars);

        for (VisitorCar car : displayedCars) {
            List<String> record = exported.get(car.id());
            // The table shows "SEJ - 6423" and the file "6423 S E J"
            String[] plateParts = car.plate().split(" - ");
            Assertions.myAssertTrue(record.get(1).replace(" ", "").equals(plateParts[1] + plateParts[0]),
                    "Exported plate " + record + " does not match " + car);
            Assertions.myAssertTrue(record.get(3).equals(car.status()),
                    "Exported status " + record + " does not match " + car);

            // The file uses Saudi time and the table UTC, so cars created before 03:00 show the previous day
            LocalDateTime createdAt = LocalDateTime.parse(record.get(2), EXPORT_DATE_FORMAT);
            LocalDateTime createdAtUtc = createdAt.atZone(EXPORT_ZONE)
                    .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
            Assertions.myAssertTrue(car.creationDate().equals(createdAt.format(TABLE_DATE_FORMAT))
                            || car.creationDate().equals(createdAtUtc.format(TABLE_DATE_FORMAT)),
                    "Exported creation date " + record + " does not match " + car);
        }
    }

    @Step("Verify footer shows {first}-{last} of {total}")
    public VisitorCarsPage verifyFooter(int first, int last, int total) {
        String footer = getFooterInfo();
        Assertions.myAssertTrue(footer.equals(first + "-" + last + " of " + total),
                "Expected " + first + "-" + last + " of " + total + " but found: " + footer);
        return this;
    }

    private void verifyDisplayedCars(List<VisitorCar> expectedCars, String message) {
        Assertions.myAssertTrue(getDisplayedCars().equals(expectedCars), message);
    }

    // Needs the first page without a search or filter, and returns to it
    @Step("Verify pagination")
    public VisitorCarsPage verifyPagination() {
        int total = getCounters().total();
        int lastPageStart = (total - 1) / 10 * 10 + 1;
        Assertions.myAssertTrue(total > 20, "Pagination needs at least 3 pages of cars, found: " + total);

        List<VisitorCar> firstPage = getDisplayedCars();
        verifyFooter(1, 10, total);
        Assertions.myAssertFalse(isPaginationEnabled("Previous page") || isPaginationEnabled("First page"),
                "Back buttons are enabled on the first page");
        goToPage("Next page").verifyFooter(11, 20, total);
        Assertions.myAssertTrue(getDisplayedCars().stream().noneMatch(firstPage::contains),
                "Second page repeats cars of the first page");
        goToPage("Previous page").verifyDisplayedCars(firstPage, "Previous page does not return to the first page");
        goToPage("Last page").verifyFooter(lastPageStart, total, total);
        Assertions.myAssertFalse(isPaginationEnabled("Next page") || isPaginationEnabled("Last page"),
                "Forward buttons are enabled on the last page");
        goToPage("First page").verifyDisplayedCars(firstPage, "First page button does not return to the first page");
        return this;
    }

    @Step("Verify items per page")
    public VisitorCarsPage verifyItemsPerPage() {
        setItemsPerPage(20).verifyFooter(1, 20, getCounters().total());
        Assertions.myAssertTrue(getDisplayedCars().size() == 20, "Table does not show 20 cars");
        return setItemsPerPage(10);
    }

    @Step("Verify Refresh keeps the status filter and the page")
    public VisitorCarsPage verifyRefreshKeepsFilterAndPage(String status) {
        List<VisitorCar> secondPage = filterByStatus(status).goToPage("Next page").getDisplayedCars();
        verifyAllHaveStatus(secondPage, status);
        refreshTable().verifyDisplayedCars(secondPage, "Refresh changed the filtered page");
        Assertions.myAssertTrue(getSelectedStatusFilter().equals(status), "Refresh cleared the status filter");
        return goToPage("First page").clearStatusFilter();
    }

    private void verifyColumns(List<String> expectedColumns) {
        List<String> columns = getColumns();
        Assertions.myAssertTrue(columns.equals(expectedColumns),
                "Expected table columns " + expectedColumns + " but found: " + columns);
    }

    @Step("Verify Table Settings hide and show a column")
    public VisitorCarsPage verifyTableSettings() {
        verifyColumns(TABLE_COLUMNS);
        toggleColumn(CREATION_DATE_COLUMN).refreshTable()
                .verifyColumns(TABLE_COLUMNS.stream().filter(column -> !column.equals(CREATION_DATE_COLUMN)).toList());
        toggleColumn(CREATION_DATE_COLUMN).verifyColumns(TABLE_COLUMNS);
        return this;
    }

    @Step("Verify Show deleted lists only deleted cars")
    public VisitorCarsPage verifyShowDeleted() {
        Set<String> listedIds = getAllCars().stream().map(VisitorCar::id).collect(Collectors.toSet());
        List<VisitorCar> deletedCars = showDeleted(true).getAllCars();
        Assertions.myAssertTrue(getCounters().total() == deletedCars.size(),
                "Counters don't match the deleted cars");
        Assertions.myAssertTrue(deletedCars.stream().noneMatch(car -> listedIds.contains(car.id())),
                "Show deleted lists cars that are not deleted: " + deletedCars);
        return showDeleted(false);
    }

    @Step("Verify Show deleted keeps the search")
    public VisitorCarsPage verifyShowDeletedKeepsSearch() {
        VisitorCar car = getDisplayedCars().get(0);
        String searchText = car.plate().split(" - ")[0];
        List<VisitorCar> foundCars = searchCars(searchText).getDisplayedCars();
        Assertions.myAssertTrue(foundCars.contains(car), "Search did not find " + car);
        showDeleted(true).showDeleted(false);
        Assertions.myAssertTrue(getSearchText().equals(searchText) && getDisplayedCars().equals(foundCars),
                "Show deleted changed the search");
        return this;
    }


}
