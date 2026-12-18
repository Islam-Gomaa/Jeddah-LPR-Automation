package pages;

import io.qameta.allure.Step;
import java.time.Duration;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.WebDriverWait;
import utilities.ConfigReader;
import utils.Assertions;

// Only reads the locations. They are shared by every module and user, so a test must never change them
public class LocationsPage extends BasePage<LocationsPage> {

    public record Location(String id, String name, String gateType, String status) {
    }

    private static final String ENTRY = "Entry";
    private static final String EXIT = "Exit";
    private static final String ACTIVE = "Active";

    // Positions of the table columns
    private static final int ID_COLUMN = 1;
    private static final int NAME_COLUMN = 3;
    private static final int GATE_TYPE_COLUMN = 5;
    private static final int STATUS_COLUMN = 7;

    public LocationsPage(WebDriver driver) {
        super(driver);
    }

    // Locators: Table

    private final By idHeader =
            By.xpath("//div[contains(@class,'v-data-table')]//thead//th[normalize-space()='ID']");

    // Navigation

    // Loads the system first because the Settings menu must be collapsed before opening a page from it.
    // Sorted by ID because the newest locations are listed first and could move the others to a later page
    @Step("Open Locations page")
    public LocationsPage open() {
        driver.get(ConfigReader.get("baseUrl"));
        openLocations();
        click(idHeader);
        return this;
    }

    // Table

    @Step("Get location: {id}")
    public Location getLocation(String id) {
        return new WebDriverWait(driver, Duration.ofSeconds(15))
                .withMessage("Location " + id + " is not listed in Settings > Locations")
                .until(d -> getDisplayedRows().stream()
                        .filter(row -> row.size() >= STATUS_COLUMN && row.get(ID_COLUMN - 1).equals("#" + id))
                        .map(LocationsPage::toLocation)
                        .findFirst().orElse(null));
    }

    private static Location toLocation(List<String> row) {
        return new Location(row.get(ID_COLUMN - 1).substring(1), row.get(NAME_COLUMN - 1),
                row.get(GATE_TYPE_COLUMN - 1), row.get(STATUS_COLUMN - 1));
    }

    // Assertions and Validations

    @Step("Verify location {id} is an active Entry location")
    public LocationsPage verifyEntryLocation(String id) {
        return verifyLocation(id, ENTRY);
    }

    @Step("Verify location {id} is an active Exit location")
    public LocationsPage verifyExitLocation(String id) {
        return verifyLocation(id, EXIT);
    }

    private LocationsPage verifyLocation(String id, String expectedGateType) {
        Location location = getLocation(id);
        Assertions.myAssertTrue(location.gateType().equals(expectedGateType) && location.status().equals(ACTIVE),
                "Location " + id + " should be an active " + expectedGateType
                        + " location in Settings > Locations but found: " + location);
        return this;
    }
}
