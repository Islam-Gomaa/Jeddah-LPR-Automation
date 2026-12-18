package tests;

import static dataReader.ReadDataFromJson.dataModel;

import api.SaudiPlate;
import api.SaudiPlateGenerator;
import base.BaseTests;
import java.util.List;
import org.testng.annotations.*;
import pages.PermitsPage;
import pages.VisitorCarsPage;
import pages.VisitorCarsPage.VisitorCar;
import utilities.AuthHelper;

// Cars can't be added from the Visitor Cars page, so a test that needs its own car creates it through a permit
public class VisitorCars extends BaseTests {

    private PermitsPage permitsPage;
    private VisitorCarsPage visitorCarsPage;

    // Permit of the running test, kept until it is deleted
    private String createdPermitId;

    // Every test opens its pages again and only uses its own records, so the browser can be shared
    @Override
    protected boolean reuseBrowser() {
        return true;
    }

    // Admin Login
    @BeforeMethod
    public void setupAdminSession() {
        createdPermitId = null;
        if (newBrowser) {
            openSystem();
            AuthHelper.login(driver);
        }
        permitsPage = new PermitsPage(driver);
        visitorCarsPage = new VisitorCarsPage(driver);
    }

    // Ownership and cleanup of the records created by the running test

    // Confirms neither module uses the plate, so the test can only ever change its own records
    private SaudiPlate generateOwnPlate() {
        SaudiPlate plate = SaudiPlateGenerator.generateRandomPlate();
        System.out.println("Generated Plate: " + plate);
        visitorCarsPage.open().verifyPlateIsUnused(plate);
        permitsPage.open().verifyPlateIsUnused(plate);
        return plate;
    }

    // Creates the permit of the test and keeps its ID for the cleanup
    private void createOwnPermit(SaudiPlate plate) {
        createdPermitId = permitsPage.open()
                .createVisitorPermit(plate, dataModel().Permits)
                .waitForSuccessMessage(dataModel().Permits.CREATED_MESSAGE)
                .searchSavedPermit(plate)
                .verifyPermitIsDisplayed(plate)
                .getPermitIdInTable(plate).trim();
        System.out.println("Created permit ID: " + createdPermitId);
    }

    // Deletes by ID because the plate of a permit is cleared when its car is deleted
    private void deleteCreatedPermit(SaudiPlate plate) {
        permitsPage.open();
        if (createdPermitId != null) {
            permitsPage.verifyPermitIsDisplayed(createdPermitId).deletePermit(createdPermitId);
            System.out.println("Cleanup deleted permit ID: " + createdPermitId);
            createdPermitId = null;
        } else if (permitsPage.isPermitListed(plate)) {
            // The test stopped before it could read the ID
            permitsPage.deletePermit(plate);
            System.out.println("Cleanup deleted permit: " + plate);
        }
    }

    // Deleting a permit does not delete its car, so the car needs its own cleanup
    private void deleteCreatedCar(SaudiPlate plate) {
        if (visitorCarsPage.openAndDeleteCarIfListed(plate)) {
            System.out.println("Cleanup deleted car: " + plate);
        }
    }

    // Runs a scenario and always attempts both cleanups. A failed cleanup never hides the failure of the scenario
    private void runWithCleanup(SaudiPlate plate, Runnable scenario) {
        Throwable failure = null;
        for (Runnable step : List.<Runnable>of(scenario,
                () -> deleteCreatedPermit(plate), () -> deleteCreatedCar(plate))) {
            try {
                step.run();
            } catch (RuntimeException | Error e) {
                if (failure == null) {
                    failure = e;
                } else {
                    System.out.println("Cleanup failed: " + e.getMessage());
                    failure.addSuppressed(e);
                }
            }
        }
        if (failure instanceof Error error) {
            throw error;
        } else if (failure != null) {
            throw (RuntimeException) failure;
        }
    }

    // VC-01

    @Test(priority = 1 , description = "Create a permit in the Permits module, then verify its vehicle is added to "
            + "Visitor Cars as a new record with the same plate and creation date and an Active status")
    public void verifyPermitVehicleIsListedInVisitorCars() {
        SaudiPlate plate = generateOwnPlate();
        List<VisitorCar> previousCars = visitorCarsPage.open().getAllCars();

        runWithCleanup(plate, () -> {
            createOwnPermit(plate);
            String permitCreationDate = permitsPage.getCreationDateInTable(plate);

            visitorCarsPage.open().searchCar(plate)
                    .verifyOnlyCarDisplayed(plate)
                    .verifyCarIsNew(plate, previousCars)
                    .verifyCreationDate(plate, permitCreationDate)
                    .verifyCarStatus(plate, dataModel().Vehicles.active);
        });
    }

    // VC-02

    @Test(priority = 2 , description = "Block an Active visitor car and activate it again, verifying the confirmation, "
            + "the success message and the saved status after each change")
    public void changeVisitorCarStatusToBlockedThenActive() {
        SaudiPlate plate = generateOwnPlate();

        runWithCleanup(plate, () -> {
            createOwnPermit(plate);
            visitorCarsPage.open().searchCar(plate)
                    .verifyCarStatus(plate, dataModel().Vehicles.active);

            visitorCarsPage.blockCar(plate)
                    .verifyCarStatus(plate, dataModel().Vehicles.blocked);
            visitorCarsPage.open().searchCar(plate)
                    .verifyCarStatus(plate, dataModel().Vehicles.blocked);

            visitorCarsPage.activateCar(plate)
                    .verifyCarStatus(plate, dataModel().Vehicles.active);
            visitorCarsPage.open().searchCar(plate)
                    .verifyCarStatus(plate, dataModel().Vehicles.active);
        });
    }

    // VC-03

    @Test(priority = 3 , description = "Search visitor cars by existing and non-existing plates, filter by Active and "
            + "Blocked, combine search with status, then clear both and verify the complete list is restored")
    public void searchAndFilterVisitorCars() {
        SaudiPlate plate = generateOwnPlate();
        SaudiPlate unusedPlate = generateOwnPlate();

        runWithCleanup(plate, () -> {
            createOwnPermit(plate);
            visitorCarsPage.open().searchCar(plate)
                    .verifyOnlyCarDisplayed(plate)
                    .blockCar(plate)
                    .searchCar(unusedPlate)
                    .verifyNoCarsDisplayed();

            List<VisitorCar> allCars = visitorCarsPage.clearSearch().getAllCars();
            visitorCarsPage.verifyStatusFilters(dataModel().Vehicles.active, dataModel().Vehicles.blocked, allCars);

            // Search combined with the Blocked filter, then with the Active filter
            visitorCarsPage.searchCar(plate)
                    .verifyCarStatus(plate, dataModel().Vehicles.blocked)
                    .filterByStatus(dataModel().Vehicles.active)
                    .verifyNoCarsDisplayed();

            visitorCarsPage.clearStatusFilter()
                    .verifyOnlyCarDisplayed(plate)
                    .clearSearch()
                    .verifyCompleteList(allCars);
        });
    }

    // VC-04

    @Test(priority = 4 , description = "Delete a visitor car created by the test, verifying the confirmation names its "
            + "plate, the success message, and that only this car is missing from the reloaded complete list")
    public void deleteVisitorCar() {
        SaudiPlate plate = generateOwnPlate();

        runWithCleanup(plate, () -> {
            createOwnPermit(plate);
            VisitorCar car = visitorCarsPage.open().searchCar(plate)
                    .verifyOnlyCarDisplayed(plate)
                    .getDisplayedCar(plate);

            visitorCarsPage.deleteCar(plate)
                    .verifyNoCarsDisplayed();
            visitorCarsPage.open()
                    .verifyCarNotInCompleteList(car);
            System.out.println("Deleted car: " + car);
        });
    }

    // VC-05

    @Test(priority = 5 , description = "Export visitor cars to Excel with and without a status, verifying the file is "
            + "downloaded and readable and its columns and records match the Visitor Cars table without duplicates")
    public void exportVisitorCars() {
        List<VisitorCar> allCars = visitorCarsPage.open().getAllCars();

        visitorCarsPage.verifyExport(allCars, null)
                .verifyExport(allCars, dataModel().Vehicles.blocked);
    }

    // VC-06

    @Test(priority = 6 , description = "Verify Total equals Active plus Blocked and that the three counters match the "
            + "list after a visitor car is added, blocked, activated and deleted")
    public void verifyVisitorCarsCounters() {
        SaudiPlate plate = generateOwnPlate();
        String blocked = dataModel().Vehicles.blocked;
        visitorCarsPage.open().verifyCountersMatchList(blocked);

        runWithCleanup(plate, () -> {
            createOwnPermit(plate);
            visitorCarsPage.open().verifyCountersMatchList(blocked)
                    .verifyCarInCompleteList(plate);

            // The counters follow the search, so these values only count the car of this test
            visitorCarsPage.open().searchCar(plate)
                    .verifyCounters(1, 0, 1)
                    .blockCar(plate)
                    .verifyCounters(1, 1, 0);
            visitorCarsPage.open().verifyCountersMatchList(blocked);

            visitorCarsPage.open().searchCar(plate)
                    .activateCar(plate)
                    .verifyCounters(1, 0, 1);
            visitorCarsPage.open().verifyCountersMatchList(blocked);

            visitorCarsPage.open().searchCar(plate)
                    .deleteCar(plate)
                    .verifyCounters(0, 0, 0);
            visitorCarsPage.open().verifyCountersMatchList(blocked);
        });
    }

    // VC-07

    @Test(priority = 7 , description = "Verify pagination, items per page, Refresh, Table Settings and Show deleted in "
            + "Visitor Cars, and that they keep the current search and status filter")
    public void verifyVisitorCarsTableControls() {
        visitorCarsPage.open()
                .verifyPagination()
                .verifyItemsPerPage()
                .verifyRefreshKeepsFilterAndPage(dataModel().Vehicles.active)
                .verifyTableSettings()
                .verifyShowDeleted()
                .verifyShowDeletedKeepsSearch();
    }
}
