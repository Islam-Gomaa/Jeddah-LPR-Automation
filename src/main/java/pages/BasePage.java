package pages;

import io.qameta.allure.Step;
import org.openqa.selenium.*;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import utilities.ElementActions;
import utilities.FileDownloads;
import utilities.Waits;
import utils.Assertions;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

public class BasePage<T extends BasePage<T>> extends ElementActions {

    public BasePage(WebDriver driver){super(driver);}

    // Locators
    private final By changeLanguage = By.cssSelector(".navbar-actions-cont i[class*='v-icon notranslate v-theme--light v-icon--size-default']");
    private final By englishBtn = By.xpath("(//div[contains(@class,'language_wrapper')] //span[contains(@class,'language_option mx-2')])[2]");
    private final By submitBtn = By.cssSelector("button[form='myForm'][type='submit']");
    private final By searchInputs = By.cssSelector("[class*='searching'] input[placeholder='Search']");
    private final By saveButton = By.xpath("//button[.='Save']");
    private final By dataTableSearchResult = By.cssSelector("");
    private final By successMessage = By.xpath("//h2[@id='swal2-title']");
    private final By editBtn = By.cssSelector(".v-card-actions .flex button");
    private final By saveEditBtn = By.xpath("//button[.='Edit']");
    private final By deleteBtn = By.xpath("//button[.='Delete']");
    private final By noDataAvailableMessage = By.xpath("//td//div[normalize-space()='No data available']");
    private final By noDataRow = By.cssSelector("tr.v-data-table-rows-no-data");
    private final By confirmDeleteBtn = By.xpath("//button[.='confirm']");
    private final By popUpMessage = By.cssSelector(".swal2-title");
    private final By recoveryBtn = By.xpath("//button[.='recovery']");


    // Page's locators
    // Control Panel
    private final By dashboard  = By.xpath("//span[normalize-space()='Dashboard']");
    private final By gates = By.xpath("//span[normalize-space()='Gates']");
    private final By scale = By.xpath("//span[normalize-space()='Scale']");
    private final By incinerator = By.xpath("//span[normalize-space()='Incinerator']");
    private final By washStation = By.xpath("//span[normalize-space()='Wash Station']");
    private final By vehicles = By.xpath("//span[normalize-space()='Vehicles']");
    private final By vehiclesContracts = By.xpath("//span[normalize-space()='Vehicles Contracts']");
    private final By visitorCars = By.xpath("//span[normalize-space()='Visitor Cars']");
    private final By visits = By.xpath("//span[normalize-space()='Visits']");
    private final By permits = By.xpath("//span[normalize-space()='Permits']");
    private final By visitorsLog = By.xpath("//span[normalize-space()='Visitors Log']");
    private final By settings = By.xpath("//span[normalize-space()='Settings']");
    private final By locations = By.xpath("//span[normalize-space()='Locations']");
    private final By complaints = By.xpath("//span[normalize-space()='Complaints']");
    private final By vehicleTypes =  By.xpath("//span[normalize-space()='Vehicle Types']");
    private final By drivers =  By.xpath("//span[normalize-space()='D']");
    private final By contractors =  By.xpath("//span[normalize-space()='Contacts']");


    // Fluent setters

    @SuppressWarnings("unchecked")
    protected T self() {
        return (T) this;
    }

    @Step("Change Language")
    public T changeLanguage() {
        Waits.waitForClickable(driver, changeLanguage).click();
        Waits.waitForClickable(driver, englishBtn).click();
        return self();
    }

    @Step("Clear Search Inputs")
    public T clearSearchInputs() {
        WebElement element = Waits.waitForVisible(driver, searchInputs);

        element.click();
        element.sendKeys(Keys.CONTROL + "a");
        element.sendKeys(Keys.DELETE);

        return self();
    }

    @Step("Search Inputs")
    public T searchInputs(String searchText) {
        Waits.waitForVisible(driver, searchInputs);

        clearSearchInputs();
        sendKeys(searchInputs, searchText);

//        Waits.waitForTableResultOrNoData(driver, dataTableSearchResult, noDataRow);

        return self();
    }

    @Step("Enter Arabic display name")
    public T clickSaveButton() {
        click(saveButton);
        return self();
    }


    //
//    @Step("Close PopUp")
//    public T closePopUpIcon() {
//        Waits.waitForClickable(driver, closePopUp).click();
//        return self();
//    }
//
//    @Step("Click on search result")
//    public T clickSearchResult() {
//        Waits.waitForVisible(driver, dataTableSearchResult);
//        Waits.waitForClickable(driver, dataTableSearchResult).click();
//        return self();
//    }
//
//    @Step("Click Add Button")
//    public T clickAddButton() {
//        Waits.waitForClickable(driver, addBtn).click();
//        return self();
//    }
//
//    @Step("Click Add In Pup Up")
//    public T clickAddPopUp() {
//        click(addButtonInPopUp);
//        return self();
//    }
//
//    @SuppressWarnings("UnusedReturnValue")
//    @Step("Click Submit Btn")
//    public T clickSubmit() {
//        Waits.waitForClickable(driver, submitBtn).click();
//        return self();
//    }
//
//    @SuppressWarnings("UnusedReturnValue")
//    @Step("Click Edit Btn")
//    public T clickEdit() {
//        Waits.waitForClickable(driver, editBtn).click();
//        return self();
//    }
//
//    @Step("Click Edit Btn and Save")
//    public T clickEditAndSave() {
//        Waits.waitForClickable(driver, saveEditBtn).click();
//        return self();
//    }
//
//    @Step("Get Item update")
//    public String getTableSearchResult() {
//        return getText(dataTableSearchResult);
//    }
//
//
//    @Step("Click Delete Button")
//    public T clickDelete() {
//        click(deleteBtn);
//        return self();
//    }
//
//
//    @Step("Click Confirm Delete Button")
//    public T clickConfirmDelete() {
//        click(confirmDeleteBtn);
//        return self();
//    }
//
//    @Step("Verify success icon appeared")
//    public boolean isSuccessIconDisplayed() {
//        return getElement(successIcon).isDisplayed();
//    }
//
//    @Step("Verify success message appeared")
//    public boolean isSuccessMessageDisplayed() {
//        return getElement(successIcon).isDisplayed();
//    }
//
    @Step("Get success message")
    public WebElement getSuccessMessage() {
    return driver.findElement(successMessage);
    }

    @Step("Get success message")
    public String getSuccessMessageText() {
        return getText(successMessage);
    }

    @Step("Wait for success popup: {0}")
    @SuppressWarnings("unchecked")
    public T waitForSuccessMessage(String expectedMessage) {
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        wait.until(ExpectedConditions.textToBePresentInElementLocated(successMessage, expectedMessage));
        return (T) this;
    }

    @Step("Wait for vehicle to be ready: {0}")
    public T waitForVehicleAppear() {

        try {
            Thread.sleep(300);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while waiting for vehicle", e);
        }

        return (T) this;
    }
//
//    @Step("Get no data available message")
//    public boolean isNoDataMessageCorrect() {
//        return Waits.waitForTextToBe(driver, noDataAvailableMessage, "No data available");
//    }
//
//    @Step("Verify main Element appeared")
//    public boolean isElementDisplayed(Function<String, By> locatorFunction, String name) {
//
//        int maxScrolls = 10;
//
//        for (int i = 0; i < maxScrolls; i++) {
//
//            By locator = locatorFunction.apply(name);
//
//            if (isElementPresent(locator)) {
//
//                WebElement element = getElement(locator);
//
//                scrollToElement(locator);
//
//                highlightElement(element);
//
//                return true;
//            }
//
//            scrollBy(0, 500);
//        }
//
//        return false;
//    }
//
//    @Step("Open Dashboard Page")
//    public DashboardPage openDashboard() {
//        click(dashboard);
//        return new DashboardPage(driver);
//    }
//
    @Step("Open Gates Page")
    public GatesPage openGates() {
        click(gates);
        return new GatesPage(driver);
    }

    @Step("Open Scale Page")
    public ScalePage openScale() {
        click(scale);
        return new ScalePage(driver);
    }

    @Step("Open Scale Page")
    public VehiclesPage openVehicles() {
        click(vehicles);
        return new VehiclesPage(driver);
    }

    @Step("Open Visitors Log Page")
    public VisitorsLogPage openVisitorsLog() {
        click(visits);
        click(visitorsLog);
        return new VisitorsLogPage(driver);
    }

    @Step("Open Visitor Cars Page")
    public VisitorCarsPage openVisitorCars() {
        click(visits);
        click(visitorCars);
        return new VisitorCarsPage(driver);
    }

    @Step("Open Complaints Page")
    public ComplaintsPage openComplaints() {
        click(complaints);
        return new ComplaintsPage(driver);
    }

    @Step("Open Locations Page")
    public LocationsPage openLocations() {
        click(settings);
        click(locations);
        return new LocationsPage(driver);
    }

    @Step("Open Permits Page")
    public PermitsPage openPermits(){
        click(visits);
        click(permits);
        return new PermitsPage(driver);
    }



//    @Step("Open UseCases Page")
//    public UseCasesPage openUseCases() {
//        click(dataEntry);
//        click(useCases);
//        return new UseCasesPage(driver);
//    }
//
//    @Step("Open Category Page")
//    public CategoryPage openCategory() {
//        click(dataEntry);
//        click(category);
//        return new CategoryPage(driver);
//    }
//
//    @Step("Open Clients Page")
//    public ClientsPage openClients() {
//        click(dataEntry);
//        click(clients);
//        return new ClientsPage(driver);
//    }
//
//    @Step("Open Partners Page")
//    public PartnersPage openPartners() {
//        click(dataEntry);
//        click(partners);
//        return new PartnersPage(driver);
//    }
//
//    @Step("Open Blogs Page")
//    public BlogsPage openBlogs() {
//        click(blogs);
//        click(subBlogs);
//        return new BlogsPage(driver);
//    }
//
//    @Step("Open Blog Categories Page")
//    public BlogCategoriesPage openBlogCategories() {
//        click(blogs);
//        click(blogCategories);
//        return new BlogCategoriesPage(driver);
//    }
//
//    @Step("Open Products Page")
//    public ProductsPage openProducts() {
//        click(products);
//        return new ProductsPage(driver);
//    }
//
//    @Step("Open Advertisements Page")
//    public AdvertisementsPage openAdvertisements() {
//        click(advertisements);
//        return new AdvertisementsPage(driver);
//    }
//
//    @Step("Open Users Page")
//    public UsersPage openUsers() {
//        click(users);
//        return new UsersPage(driver);
//    }
//
//    @Step("Open Roles Page")
//    public RolesPage openRoles() {
//        click(roles);
//        return new RolesPage(driver);
//    }
//
//    @Step("Open Subscribers Page")
//    public SubscribesPage openSubscribers() {
//        click(subscribers);
//        return new SubscribesPage(driver);
//    }
//
//    @Step("Open Contacts Page")
//    public ContactUsPage openContacts() {
//        click(contacts);
//        return new ContactUsPage(driver);
//    }
//
//    // Website pages
//
//    @Step("Open Services And Solutions Page")
//    public ServicesAndSolutionsPage openServicesAndSolutions() {
//        click(solutionsAndServices);
//        return new ServicesAndSolutionsPage(driver);
//    }
//
//    @Step("Open Blogs Page")
//    public BlogsWebPage openBlogsWebsite() {
//        click(blogsTab);
//        return new BlogsWebPage(driver);
//    }

    public void scrollToFooter() {

        JavascriptExecutor js = (JavascriptExecutor) driver;

        long lastHeight = (Long) js.executeScript("return document.body.scrollHeight");

        while (true) {
            js.executeScript("window.scrollTo(0, document.body.scrollHeight);");

            try {
                Thread.sleep(500);
            } catch (InterruptedException ignored) {}

            long newHeight = (Long) js.executeScript("return document.body.scrollHeight");

            if (newHeight == lastHeight)
                break;

            lastHeight = newHeight;
        }
    }

    // Shared list pages: Locators

    private static final int MAX_ITEMS_PER_PAGE = 100;

    private static final DateTimeFormatter DAY_ARIA_LABEL_FORMAT =
            DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);

    protected final By searchField = By.cssSelector("[class*='searching'] .v-field");
    protected final By clearSearchIcon = By.cssSelector("[class*='searching'] .v-field__clearable i");

    // The dropdown beside the search. Its placeholder disappears once a value is selected, so it can't be used
    private static final String DROPDOWN_FILTER =
            "//div[contains(@class,'v-field') and @role='combobox']"
                    + "[not(ancestor::div[contains(@class,'v-data-table-footer')])]"
                    + "[not(ancestor::div[contains(@class,'v-dialog')])]";

    protected final By dropdownFilter = By.xpath(DROPDOWN_FILTER);
    protected final By clearDropdownFilterIcon =
            By.xpath(DROPDOWN_FILTER + "//div[contains(@class,'v-field__clearable')]/i");

    protected final By itemsPerPage =
            By.xpath("//div[contains(@class,'v-data-table-footer')]//div[@role='combobox']");
    private final By footerInfo = By.cssSelector(".v-data-table-footer__info");
    protected final By applyColumnsBtn =
            By.xpath("//div[contains(@class,'v-overlay--active')]//button[normalize-space()='Apply']");

    protected By menuOption(String optionText) {
        return By.xpath("//div[contains(@class,'v-menu') and contains(@class,'v-overlay--active')]"
                + "//div[@role='option'][normalize-space()='" + optionText + "']");
    }

    protected By columnCheckbox(String column) {
        return By.xpath("//div[contains(@class,'v-overlay--active')]//label[normalize-space()='" + column + "']");
    }

    protected By paginationBtn(String label) {
        return By.xpath("//div[contains(@class,'v-data-table-footer')]//button[@aria-label='" + label + "']");
    }

    protected By counter(String title) {
        return By.xpath("//div[contains(@class,'card')][.//h3[normalize-space()='" + title + "']]//p");
    }

    protected final By confirmDateBtn = By.xpath(
            "//div[contains(@class,'picker-actions')]//button[normalize-space()='Confirm']");

    protected By pickerDay(LocalDate date) {
        return By.xpath("//div[contains(@class,'picker-container')]"
                + "//button[contains(@class,'v-date-picker-month__day-btn')"
                + " and contains(@aria-label, ', " + date.format(DAY_ARIA_LABEL_FORMAT) + "')]");
    }

    // Shared list pages: Menus

    // Menus and dialogs are covered by their backdrop while they open, so a covered click is tried again
    protected void clickInOverlay(By locator) {
        new WebDriverWait(driver, Duration.ofSeconds(10))
                .ignoring(ElementClickInterceptedException.class)
                .until(d -> {
                    d.findElement(locator).click();
                    return true;
                });
    }

    // The transparent backdrop of a menu or date picker blocks the page until its closing animation ends
    protected void waitForMenuToClose() {
        new WebDriverWait(driver, Duration.ofSeconds(10)).until(d -> Boolean.TRUE.equals(js.executeScript(
                "return !document.querySelector('.v-overlay__scrim.bg-transparent');")));
    }

    // A closing dialog also stays above the page until its animation ends
    protected void waitForDialogToClose() {
        new WebDriverWait(driver, Duration.ofSeconds(10)).until(d -> Boolean.TRUE.equals(js.executeScript(
                "return !document.querySelector('.v-overlay__scrim')"
                        + " && ![...document.querySelectorAll('.v-dialog .v-overlay__content')]"
                        + ".some(dialog => dialog.getClientRects().length);")));
    }

    // The clear icons are only shown while the field is hovered. The field forgets the hover if it is drawn again, so
    // the mouse moves over it until the icon is shown
    protected void clickClearIcon(By field, By icon) {
        new WebDriverWait(driver, Duration.ofSeconds(10)).ignoring(StaleElementReferenceException.class)
                .withMessage("The clear icon is not shown: " + icon).until(d -> {
                    new Actions(d).moveToElement(d.findElement(field), 2, 0).moveToElement(d.findElement(field))
                            .perform();
                    return ExpectedConditions.elementToBeClickable(icon).apply(d);
                }).click();
    }

    // Shared forms

    private final By closeDialogBtn = By.xpath(EXPORT_DIALOG + "//button[normalize-space()='Close']");

    @Step("Close dialog")
    protected void closeDialog() {
        clickInOverlay(closeDialogBtn);
        waitForDialogToClose();
    }

    // Column that wraps a form field (label, input and validation message)
    protected static String fieldColumn(String fieldLabel) {
        return "//div[contains(@class,'v-dialog')]"
                + "//div[contains(@class,'field-label') and normalize-space()='" + fieldLabel + "']"
                + "/ancestor::div[contains(@class,'v-col')][1]";
    }

    protected By textField(String fieldLabel) {
        return By.xpath("(" + fieldColumn(fieldLabel) + "//*[self::input or self::textarea])[1]");
    }

    protected By selectField(String fieldLabel) {
        return By.xpath(fieldColumn(fieldLabel) + "//div[@role='combobox']");
    }

    protected By selectedValue(String fieldLabel) {
        return By.xpath(fieldColumn(fieldLabel) + "//*[contains(@class,'v-select__selection-text')]");
    }

    protected By validationMessage(String fieldLabel) {
        return By.xpath(fieldColumn(fieldLabel) + "//div[contains(@class,'v-messages__message')]");
    }

    protected By dropdownOption(String optionText) {
        return By.xpath(
                "//div[contains(@class,'v-overlay--active')]"
                        + "//div[@role='option'][normalize-space()='" + optionText + "']");
    }

    protected T selectFromDropdown(String fieldLabel, String option) {
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        click(selectField(fieldLabel));
        wait.until(ExpectedConditions.elementToBeClickable(dropdownOption(option))).click();
        wait.until(ExpectedConditions.textToBe(selectedValue(fieldLabel), option));
        return self();
    }

    protected void typeText(By locator, String text) {
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(10));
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

    @Step("Verify validation message of {fieldLabel}: {expectedMessage}")
    protected T verifyValidationMessage(String fieldLabel, String expectedMessage) {
        new WebDriverWait(driver, Duration.ofSeconds(10))
                .withMessage(fieldLabel + " does not show: " + expectedMessage)
                .until(ExpectedConditions.textToBe(validationMessage(fieldLabel), expectedMessage));
        return self();
    }

    protected T verifyFieldIsRequired(String fieldLabel) {
        return verifyValidationMessage(fieldLabel, "This field is required");
    }

    // Shared pages: Saved data that is not displayed
    // It is read from the response that the page itself loads, so no request is added

    private static final String WATCH_RESPONSES_SCRIPT =
            "if (!window.watchedResponses) {"
                    + " const open = XMLHttpRequest.prototype.open;"
                    + " XMLHttpRequest.prototype.open = function (method, url) {"
                    + "  const path = String(url).split('?')[0];"
                    + "  this.addEventListener('load', () => {"
                    + "   if (!/\\/\\d+$/.test(path)) return;"
                    + "   const body = typeof this.response === 'string' ? JSON.parse(this.response) : this.response;"
                    + "   window.watchedResponses[path.split('/api')[1]] = body.data;"
                    + "  });"
                    + "  return open.apply(this, arguments);"
                    + " };"
                    + "}"
                    + "window.watchedResponses = {};";

    protected Map<?, ?> readResponse(String path, Runnable action) {
        js.executeScript(WATCH_RESPONSES_SCRIPT);
        action.run();
        return new WebDriverWait(driver, Duration.ofSeconds(10)).withMessage("The page did not load " + path)
                .until(d -> (Map<?, ?>) js.executeScript("return window.watchedResponses[arguments[0]];", path));
    }

    // Returns an empty text if any part of the path is missing
    protected static String readValue(Map<?, ?> data, String... path) {
        Object value = data;
        for (String key : path) {
            value = value instanceof Map<?, ?> map ? map.get(key) : null;
        }
        return value == null ? "" : String.valueOf(value);
    }

    // Shared list pages: Export

    // A row of the All Downloads dialog. The dates are the exported range
    public record Export(int id, String startDate, String endDate, String status) {
    }

    protected static final String EXCEL = "Excel";
    protected static final String PDF = "Pdf";

    private static final String EXPORT_DIALOG = "//div[contains(@class,'v-dialog')]";

    private final By submitExportBtn = By.xpath(EXPORT_DIALOG + "//button[@type='submit']");

    private final By latestExportRow = By.xpath("(" + EXPORT_DIALOG + "//tbody/tr[td[2]])[1]");

    private By exportFileType(String fileType) {
        return By.xpath(EXPORT_DIALOG + "//label[normalize-space()='" + fileType + "']");
    }

    private By exportDownloadBtn(int exportId) {
        return By.xpath(EXPORT_DIALOG + "//tbody/tr[td[2][normalize-space()='" + exportId + "']]/td[last()]//button");
    }

    // Every page opens the dialog from a different button, so the pages that export override it
    protected void openAllDownloads() {
        throw new UnsupportedOperationException(getClass().getSimpleName() + " has no All Downloads");
    }

    protected void closeAllDownloads() {
        closeDialog();
    }

    // Needs the Export dialog to be open and filled
    @Step("Submit the export as {fileType}")
    protected T submitExport(String fileType) {
        click(exportFileType(fileType));
        click(submitExportBtn);
        waitForSuccessMessage("your exports request is processing");
        waitForDialogToClose();
        return self();
    }

    // Reads the newest entry of the All Downloads dialog and closes the dialog
    @Step("Get latest export")
    public Export getLatestExport() {
        openAllDownloads();
        List<String> cells = new WebDriverWait(driver, Duration.ofSeconds(10))
                .until(ExpectedConditions.visibilityOfElementLocated(latestExportRow))
                .findElements(By.tagName("td")).stream().map(cell -> cell.getText().trim()).toList();
        closeAllDownloads();
        return new Export(Integer.parseInt(cells.get(1)), cells.get(2), cells.get(3), cells.get(5));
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
    public Path downloadExport(int exportId, String extension) {
        Path folder = FileDownloads.useNewFolder(driver);
        openAllDownloads();
        clickInOverlay(exportDownloadBtn(exportId));
        closeAllDownloads();
        return FileDownloads.waitForFile(driver, folder, extension);
    }

    // Shared list pages: Table loading
    // A failed request leaves the same empty table as a search without results, so loading is confirmed
    // by the responses of the list and counters requests and not only by what the table shows

    private static final String CLEAR_REQUESTS_SCRIPT = "performance.clearResourceTimings();";

    private static final String TABLE_STATE_SCRIPT =
            "const last = path => performance.getEntriesByType('resource')"
                    + ".filter(e => e.name.includes(path)).map(e => [e.name, e.responseStatus]).pop();"
                    + "const footer = document.querySelector('.v-data-table-footer__info');"
                    + "const range = footer && footer.innerText.match(/(\\d+)-(\\d+) of (\\d+)/);"
                    + "const rows = document.querySelectorAll('.v-data-table tbody tr.v-data-table__tr').length;"
                    + "return {list: last(arguments[0] + '?'), counters: last(arguments[0] + '/cards?'),"
                    + " rendered: !!range && !document.querySelector('.v-data-table-rows-loading')"
                    + " && rows === (range[3] === '0' ? 0 : range[2] - range[1] + 1)};";

    // Path of the requests that load the list, e.g. "/visitor-cars". Needed by the methods that load the table
    protected String tableApi() {
        throw new UnsupportedOperationException(getClass().getSimpleName() + " does not define its table requests");
    }

    protected static String queryParameter(String url, String name) {
        for (String parameter : url.substring(url.indexOf('?') + 1).split("&")) {
            if (parameter.startsWith(name + "=")) {
                return URLDecoder.decode(parameter.substring(name.length() + 1), StandardCharsets.UTF_8);
            }
        }
        return "";
    }

    private boolean isSuccessful(Object response, Predicate<String> expectedRequest) {
        if (response == null) {
            return false;
        }
        String url = (String) ((List<?>) response).get(0);
        long status = ((Number) ((List<?>) response).get(1)).longValue();
        if (!expectedRequest.test(url)) {
            return false;
        }
        if (status != 200) {
            throw new IllegalStateException(tableApi() + " request failed with status " + status + ": " + url);
        }
        return true;
    }

    protected void clearRequests() {
        js.executeScript(CLEAR_REQUESTS_SCRIPT);
    }

    protected T waitForTable(Predicate<String> expectedRequest, boolean listIsReloaded) {
        new WebDriverWait(driver, Duration.ofSeconds(20))
                .withMessage(() -> tableApi() + " table did not load: "
                        + js.executeScript(TABLE_STATE_SCRIPT, tableApi()))
                .until(d -> {
                    Map<?, ?> state = (Map<?, ?>) js.executeScript(TABLE_STATE_SCRIPT, tableApi());
                    return (!listIsReloaded || isSuccessful(state.get("list"), expectedRequest))
                            && isSuccessful(state.get("counters"), expectedRequest)
                            && Boolean.TRUE.equals(state.get("rendered"));
                });
        return self();
    }

    protected T loadTable(Runnable action, Predicate<String> expectedRequest) {
        clearRequests();
        action.run();
        return waitForTable(expectedRequest, true);
    }

    @Step("Wait for table to load")
    public T waitForTableToLoad() {
        return waitForTable(url -> true, true);
    }

    // Shared list pages: Table

    @Step("Clear search")
    public T clearSearch() {
        return loadTable(() -> clickClearIcon(searchField, clearSearchIcon),
                url -> queryParameter(url, "search").isEmpty());
    }

    @Step("Get search text")
    public String getSearchText() {
        return driver.findElement(searchInputs).getDomProperty("value");
    }

    @SuppressWarnings("unchecked")
    @Step("Get displayed rows")
    public List<List<String>> getDisplayedRows() {
        return (List<List<String>>) js.executeScript(
                "return [...document.querySelectorAll('.v-data-table tbody tr.v-data-table__tr')]"
                        + ".map(r => [...r.children].map(c => c.innerText.replace(/\\s+/g, ' ').trim()));");
    }

    @Step("Get rows of all pages")
    public List<List<String>> getAllRows() {
        if (!getItemsPerPage().equals(String.valueOf(MAX_ITEMS_PER_PAGE))) {
            setItemsPerPage(MAX_ITEMS_PER_PAGE);
        }
        List<List<String>> rows = new ArrayList<>(getDisplayedRows());
        while (isPaginationEnabled("Next page")) {
            goToPage("Next page");
            rows.addAll(getDisplayedRows());
        }
        if (isPaginationEnabled("First page")) {
            goToPage("First page");
        }
        return rows;
    }

    @Step("Get table columns")
    public List<String> getColumns() {
        return driver.findElements(By.cssSelector(".v-data-table thead th")).stream()
                .map(header -> header.getText().trim()).toList();
    }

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
    public T setItemsPerPage(int count) {
        return loadTable(() -> {
            click(itemsPerPage);
            clickInOverlay(menuOption(String.valueOf(count)));
            waitForMenuToClose();
        }, url -> queryParameter(url, "pageSize").equals(String.valueOf(count)));
    }

    @Step("Check pagination button is enabled: {label}")
    public boolean isPaginationEnabled(String label) {
        return driver.findElement(paginationBtn(label)).isEnabled();
    }

    @Step("Go to page: {label}")
    public T goToPage(String label) {
        return loadTable(() -> click(paginationBtn(label)), url -> true);
    }

    // Shared list pages: Assertions and Validations

    @Step("Verify footer shows {first}-{last} of {total}")
    public T verifyFooter(int first, int last, int total) {
        String footer = getFooterInfo();
        Assertions.myAssertTrue(footer.equals(first + "-" + last + " of " + total),
                "Expected " + first + "-" + last + " of " + total + " but found: " + footer);
        return self();
    }

    // Needs the first page with 10 items per page and without a search or filter, and returns to it
    @Step("Verify pagination of {total} records")
    public T verifyPagination(int total) {
        int lastPageStart = (total - 1) / 10 * 10 + 1;
        Assertions.myAssertTrue(total > 20, "Pagination needs at least 3 pages of records, found: " + total);

        List<List<String>> firstPage = getDisplayedRows();
        verifyFooter(1, 10, total);
        Assertions.myAssertFalse(isPaginationEnabled("Previous page") || isPaginationEnabled("First page"),
                "Back buttons are enabled on the first page");
        goToPage("Next page");
        verifyFooter(11, 20, total);
        Assertions.myAssertTrue(getDisplayedRows().stream().noneMatch(firstPage::contains),
                "Second page repeats records of the first page");
        goToPage("Previous page");
        Assertions.myAssertTrue(getDisplayedRows().equals(firstPage), "Previous page does not return to the first page");
        goToPage("Last page");
        verifyFooter(lastPageStart, total, total);
        Assertions.myAssertFalse(isPaginationEnabled("Next page") || isPaginationEnabled("Last page"),
                "Forward buttons are enabled on the last page");
        goToPage("First page");
        Assertions.myAssertTrue(getDisplayedRows().equals(firstPage),
                "First page button does not return to the first page");
        return self();
    }
}
