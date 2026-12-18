package tests;

import static dataReader.ReadDataFromJson.dataModel;

import api.LprApiClient;
import api.SaudiPlate;
import api.SaudiPlateGenerator;
import base.BaseTests;
import io.restassured.response.Response;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import pages.ComplaintsPage;
import pages.LocationsPage;
import pages.PermitsPage;
import pages.VisitorCarsPage;
import pages.VisitorsLogPage;
import pages.VisitorsLogPage.Snapshot;
import pages.VisitorsLogPage.VisitorLog;
import utilities.AuthHelper;
import utilities.ConfigReader;
import utils.Assertions;

// VL-08 and VL-11 only read the existing logs. VL-01, VL-04, VL-15 and VL-18 create their own permits and send passages
// to Stage, whose logs can't be deleted, so they must only run when that is intended. VL-20 adds exports to All Downloads
public class VisitorsLog extends BaseTests {

    // The direction of a passage comes from its location. The type has to match it because the log details use it
    private static final String ENTRY_TYPE = "1";
    private static final String EXIT_TYPE = "2";

    private final Path carImage = Path.of("src/test/resources/images/car.png");
    private final Path plateImage = Path.of("src/test/resources/images/plate.png");

    private final LprApiClient client = new LprApiClient();

    private VisitorsLogPage visitorsLogPage;
    private PermitsPage permitsPage;
    private VisitorCarsPage visitorCarsPage;
    private LocationsPage locationsPage;
    private ComplaintsPage complaintsPage;

    // Logs of a sent passage stay on Stage and need their permit to be found
    private final Set<Integer> sentPlateNumbers = new HashSet<>();

    // Every test opens its pages again and only changes its own records, so the browser can be shared
    @Override
    protected boolean reuseBrowser() {
        return true;
    }

    // Admin Login
    @BeforeMethod
    public void setupAdminSession() {
        if (newBrowser) {
            openSystem();
            AuthHelper.login(driver);
        }
        visitorsLogPage = new VisitorsLogPage(driver);
        permitsPage = new PermitsPage(driver);
        visitorCarsPage = new VisitorCarsPage(driver);
        locationsPage = new LocationsPage(driver);
        complaintsPage = new ComplaintsPage(driver);
        sentPlateNumbers.clear();
    }

    // Returns the date sent with the passage
    private String sendPassage(SaudiPlate plate, String locationId, String type) {
        sentPlateNumbers.add(plate.getPlateNumber());
        Response response = client.sendVehiclePassage(plate, locationId, type, carImage, plateImage,
                ConfigReader.get("X_TOKEN"), ConfigReader.get("gatesEndPoint"));
        System.out.println("Passage response: " + response.statusCode() + " " + response.asPrettyString());
        Assertions.myAssertTrue(response.statusCode() == 200,
                "Vehicle passage request failed: " + response.asPrettyString());
        return client.getGeneratedDate();
    }

    // Checked before any record is created, because the direction of a passage comes from its location
    private void verifyPassagesCanBeSent(String entryLocation, String exitLocation) {
        PermitsPage.verifyNewPermitIsValidNow();
        locationsPage.open().verifyEntryLocation(entryLocation).verifyExitLocation(exitLocation);
    }

    private SaudiPlate generateUnusedPlate() {
        SaudiPlate plate = SaudiPlateGenerator.generateRandomPlate();
        System.out.println("Generated Plate: " + plate);
        visitorCarsPage.open().verifyPlateIsUnused(plate);
        permitsPage.open().verifyPlateIsUnused(plate);
        return plate;
    }

    // The created permit stays displayed. Returns the plate as it was saved
    private SaudiPlate createPermit(SaudiPlate plate, String type) {
        permitsPage.open();
        if (type.equals(dataModel().Permits.employeeType)) {
            permitsPage.createEmployeePermit(plate, dataModel().Permits);
        } else {
            permitsPage.createVisitorPermit(plate, dataModel().Permits);
        }
        SaudiPlate savedPlate = permitsPage.verifyPermitCreated(plate, type, dataModel().Permits).getSavedPlate(plate);
        System.out.println("Created " + type + " permit ID: " + permitsPage.getPermitIdInTable(plate).trim()
                + ", saved plate: " + savedPlate);
        return savedPlate;
    }

    // Creates a visitor vehicle and its first entry. The log stays displayed
    private VisitorLog createEntryLog(SaudiPlate plate, String entryLocation) {
        SaudiPlate savedPlate = createPermit(plate, dataModel().Permits.visitorType);
        visitorsLogPage.open().searchVehicle(savedPlate).verifyVehicleLogs(savedPlate, List.of());
        sendPassage(savedPlate, entryLocation, ENTRY_TYPE);
        VisitorLog log = visitorsLogPage.waitForNewLog(savedPlate, List.of());
        System.out.println("Entry log: " + log);
        return log;
    }

    // The cleanup only runs for a failed test
    private void runWithCleanup(Runnable test, Runnable cleanup) {
        try {
            test.run();
        } catch (RuntimeException | Error e) {
            try {
                cleanup.run();
            } catch (RuntimeException | Error cleanupFailure) {
                System.out.println("Cleanup failed: " + cleanupFailure.getMessage());
                e.addSuppressed(cleanupFailure);
            }
            throw e;
        }
    }

    // A vehicle whose passage was sent is kept, because its logs need the permit to be found
    private void runWithVehicles(List<SaudiPlate> plates, Runnable test) {
        Runnable testWithCleanup = test;
        for (SaudiPlate plate : plates) {
            Runnable inner = testWithCleanup;
            testWithCleanup = () -> runWithCleanup(inner, () -> {
                if (!sentPlateNumbers.contains(plate.getPlateNumber())) {
                    deleteUnusedVehicle(plate);
                }
            });
        }
        testWithCleanup.run();
    }

    // The permit goes first because deleting the car clears the plate of the permit
    private void deleteUnusedVehicle(SaudiPlate plate) {
        if (permitsPage.open().isPermitListed(plate)) {
            permitsPage.deletePermit(plate);
        }
        visitorCarsPage.openAndDeleteCarIfListed(plate);
        System.out.println("Cleanup deleted the unused permit and car: " + plate);
    }

    // Runs every check even if others fail, so a known defect never hides another one
    private void runAllChecks(List<Runnable> checks) {
        List<Throwable> failures = new ArrayList<>();
        for (Runnable check : checks) {
            try {
                check.run();
            } catch (RuntimeException | AssertionError e) {
                System.out.println("Check failed: " + e.getMessage());
                failures.add(e);
            }
        }
        if (!failures.isEmpty()) {
            StringBuilder message = new StringBuilder(failures.size() + " of " + checks.size() + " checks failed:");
            failures.forEach(failure -> message.append("\n- ").append(failure.getMessage()));
            AssertionError error = new AssertionError(message.toString());
            failures.forEach(error::addSuppressed);
            throw error;
        }
    }

    @Test(priority = 1 , description = "VL-11: Verify pagination, items per page, sorting by ID and Date, Refresh and "
            + "Table Settings in Visitors Log")
    public void verifyVisitorsLogTableControls() {
        visitorsLogPage.open()
                .verifyPagination()
                .verifyItemsPerPage()
                .verifySorting();
        visitorsLogPage.open()
                .verifySortingAcrossPages()
                .verifyTableSettings();
    }

    @Test(priority = 2 , description = "VL-08: Search visitor logs, filter them by location, dates, entry status and "
            + "type, combine and clear the filters, and verify the list and the counters after each step")
    public void searchAndFilterVisitorsLog() {
        List<VisitorLog> allLogs = visitorsLogPage.open().getAllLogs();
        Map<String, List<VisitorLog>> logsByLocation = visitorsLogPage.getLogsByLocation();

        runAllChecks(List.of(
                () -> visitorsLogPage.open().verifySearch(allLogs),
                () -> visitorsLogPage.open().verifySearchFromLaterPage(),
                () -> visitorsLogPage.open().verifyLocations(allLogs, logsByLocation),
                () -> visitorsLogPage.open().verifyDateAndStatusFilters(allLogs),
                () -> visitorsLogPage.open().verifyCombinedFilters(allLogs, logsByLocation),
                // Expected to fail until defects D1 to D5 are fixed
                () -> visitorsLogPage.open().verifySearchFindsEveryPlate(allLogs),
                () -> visitorsLogPage.open().verifyFilterKeepsLocation(allLogs, logsByLocation),
                () -> visitorsLogPage.open().verifyResetKeepsLocation(allLogs, logsByLocation),
                () -> visitorsLogPage.open().verifyEntryStatusAlone(allLogs),
                () -> visitorsLogPage.open().verifyTypeFilterMatchesCounters(),
                () -> visitorsLogPage.open().verifyEmptyResult()));
    }

    @Test(priority = 3 , description = "VL-01: Create a visitor permit, send an entry and then an exit passage of its "
            + "vehicle, and verify each one adds a log with the correct status, plate, date, location and permit")
    public void logEntryAndExitOfPermittedVehicle() {
        String entryLocation = ConfigReader.get("visitorEntryLocationId");
        String exitLocation = ConfigReader.get("visitorExitLocationId");
        verifyPassagesCanBeSent(entryLocation, exitLocation);

        SaudiPlate plate = generateUnusedPlate();
        runWithVehicles(List.of(plate), () -> verifyEntryAndExit(plate, entryLocation, exitLocation));
    }

    private void verifyEntryAndExit(SaudiPlate plate, String entryLocation, String exitLocation) {
        SaudiPlate savedPlate = createPermit(plate, dataModel().Permits.visitorType);
        String permitId = permitsPage.getPermitIdInTable(plate).trim();

        visitorCarsPage.open().searchCar(savedPlate).verifyOnlyCarDisplayed(savedPlate);
        visitorsLogPage.open().searchVehicle(savedPlate).verifyVehicleLogs(savedPlate, List.of());

        String entryDate = sendPassage(savedPlate, entryLocation, ENTRY_TYPE);
        VisitorLog entryLog = visitorsLogPage.waitForNewLog(savedPlate, List.of());
        System.out.println("Entry log: " + entryLog);
        visitorsLogPage.verifyEntryLog(entryLog, savedPlate, permitId, entryLocation, entryDate);

        String exitDate = sendPassage(savedPlate, exitLocation, EXIT_TYPE);
        VisitorLog exitLog = visitorsLogPage.waitForNewLog(savedPlate, List.of(entryLog));
        System.out.println("Exit log: " + exitLog);
        visitorsLogPage.verifyExitLog(exitLog, savedPlate, permitId, exitLocation, exitDate)
                .verifyVehicleLogs(savedPlate, List.of(entryLog, exitLog));

        visitorsLogPage.open().searchVehicle(savedPlate)
                .verifyVehicleLogs(savedPlate, List.of(entryLog, exitLog));
    }

    @Test(priority = 4 , description = "VL-20: Export the logs of a month to Excel and PDF, with and without filters, "
            + "follow the exports in All Downloads, and verify the downloaded files match the table")
    public void exportVisitorsLog() {
        List<VisitorLog> allLogs = visitorsLogPage.open().getAllLogs();

        runAllChecks(List.of(
                () -> visitorsLogPage.open().verifyExportDialog(),
                () -> visitorsLogPage.open().verifyExcelExport(allLogs),
                () -> visitorsLogPage.open().verifyExcelExportByEntryStatus(allLogs),
                () -> visitorsLogPage.open().verifyExcelExportByType(allLogs),
                () -> visitorsLogPage.open().verifyPdfExport(allLogs)));
    }

    @Test(priority = 5 , description = "VL-04: Send an entry and an exit of a visitor vehicle and an entry of an "
            + "employee vehicle, and verify each passage only changes its own counters")
    public void verifyVisitorsLogCounters() {
        String entryLocation = ConfigReader.get("visitorEntryLocationId");
        String exitLocation = ConfigReader.get("visitorExitLocationId");
        String visitor = dataModel().Permits.visitorType;
        String employee = dataModel().Permits.employeeType;
        verifyPassagesCanBeSent(entryLocation, exitLocation);

        SaudiPlate visitorPlate = generateUnusedPlate();
        SaudiPlate employeePlate = generateUnusedPlate();
        runWithVehicles(List.of(visitorPlate, employeePlate), () -> {
            SaudiPlate visitorCar = createPermit(visitorPlate, visitor);
            SaudiPlate employeeCar = createPermit(employeePlate, employee);
            Snapshot start = visitorsLogPage.openAndReadSnapshot();

            sendPassage(visitorCar, entryLocation, ENTRY_TYPE);
            Snapshot afterVisitorEntry = visitorsLogPage.verifyEntryCounted(start, visitorCar, visitor);

            sendPassage(employeeCar, entryLocation, ENTRY_TYPE);
            Snapshot afterEmployeeEntry = visitorsLogPage.verifyEntryCounted(afterVisitorEntry, employeeCar, employee);

            sendPassage(visitorCar, exitLocation, EXIT_TYPE);
            visitorsLogPage.verifyExitCounted(afterEmployeeEntry, visitorCar, visitor);
        });
    }

    @Test(priority = 6 , description = "VL-15: Change the Detection Status of a new visitor log, verifying the required "
            + "fields, the success message, and that only the Detection Status changes after the page is reloaded")
    public void changeDetectionStatusOfLog() {
        String entryLocation = ConfigReader.get("visitorEntryLocationId");
        String status = dataModel().VisitorsLog.DETECTION_STATUS;
        verifyPassagesCanBeSent(entryLocation, ConfigReader.get("visitorExitLocationId"));

        SaudiPlate plate = generateUnusedPlate();
        runWithVehicles(List.of(plate), () -> {
            VisitorLog log = createEntryLog(plate, entryLocation);

            visitorsLogPage.verifyStatusFormValidation(log.id(), status)
                    .verifyVehicleLogs(plate, List.of(log))
                    .verifyDetectionStatusChange(log, plate, status, dataModel().VisitorsLog.STATUS_NOTES);
        });
    }

    @Test(priority = 7 , description = "VL-18: Add a complaint to a new visitor log, verifying the required fields, and "
            + "that Complaints lists it once with the entered data and linked to that log, then delete it")
    public void addComplaintToLog() {
        String entryLocation = ConfigReader.get("visitorEntryLocationId");
        verifyPassagesCanBeSent(entryLocation, ConfigReader.get("visitorExitLocationId"));

        SaudiPlate plate = generateUnusedPlate();
        String complaint = ComplaintsPage.name(dataModel().Complaints, plate.getPlateEn());
        complaintsPage.open().verifyNotListed(complaint);

        runWithVehicles(List.of(plate), () -> {
            VisitorLog log = createEntryLog(plate, entryLocation);

            runWithCleanup(() -> {
                visitorsLogPage.clickAddComplaintBtn(log.id());
                complaintsPage.verifyFormValidation(dataModel().Complaints);
                visitorsLogPage.clickAddComplaintBtn(log.id());
                complaintsPage.fillForm(dataModel().Complaints, plate.getPlateEn()).saveForm();

                String id = complaintsPage.open().verifyListedOnce(complaint, dataModel().Complaints.STAGE,
                        dataModel().Complaints.PRIORITY);
                System.out.println("Created complaint ID: " + id);
                complaintsPage.verifySavedComplaint(id, log.id(), dataModel().Complaints);

                complaintsPage.open().deleteComplaint(id, complaint).open().verifyNotListed(complaint);
            }, () -> complaintsPage.openAndDeleteComplaints(complaint));
        });
    }
}
