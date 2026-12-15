package tests;

import static dataReader.ReadDataFromJson.dataModel;

import api.SaudiPlate;
import api.SaudiPlateGenerator;
import base.BaseTests;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.testng.annotations.*;
import pages.BasePage;
import pages.PermitsPage;
import utilities.AuthHelper;
import utils.Assertions;
import utils.TextUtils;

public class Permits extends BaseTests {

    private static final LocalTime START_TIME = LocalTime.of(8, 30);
    private static final LocalTime END_TIME = LocalTime.of(23, 45);

    enum RequiredField { PLATE, VEHICLE_TYPE, PROJECT, START_DATE, END_DATE }

    private BasePage basePage;
    private PermitsPage permitsPage;
    private final List<SaudiPlate> createdPermits = new ArrayList<>();
    private final List<SaudiPlate> createdVisitorPermits = new ArrayList<>();

    // Admin Login
    @BeforeMethod
    public void setupAdminSession() {
        openSystem();
        basePage = AuthHelper.login(driver);
        permitsPage = basePage.openPermits();
    }

    // Helpers

    private static LocalDate today() {
        return LocalDate.now();
    }

    private static LocalDate lastDayOfCurrentMonth() {
        return today().withDayOfMonth(today().lengthOfMonth());
    }

    private static String plateLettersEn(SaudiPlate plate) {
        return plate.getPlateEn().split(" ")[1];
    }

    private static String plateLettersAr(SaudiPlate plate) {
        return plate.getPlateAr().split(" ")[0];
    }


    private void verifyPermitCreated(SaudiPlate plate, String expectedType) {
        Assertions.myAssertTrue(permitsPage.isPermitFormClosed(),
                "Permit form did not close after saving");

        permitsPage.waitForSuccessMessage(dataModel().Permits.CREATED_MESSAGE);
        Assertions.myAssertEquals(
                permitsPage.getSuccessMessage(),
                permitsPage.getSuccessMessageText(),
                dataModel().Permits.CREATED_MESSAGE,
                "Permit was not created");

        permitsPage.waitForPopupToClose()
                .searchInputs(String.valueOf(plate.getPlateNumber()));

        Assertions.myAssertTrue(permitsPage.isPermitDisplayedInTable(plate),
                "Created permit is not displayed in the table: " + plate);

        Assertions.myAssertEqualsIgnoreSpaces(
                permitsPage.getPermitRow(plate),
                permitsPage.getPlateEnglishInTable(plate),
                plateLettersEn(plate) + "-" + plate.getPlateNumber(),
                "Incorrect English plate in table");

        Assertions.myAssertEqualsIgnoreSpaces(
                permitsPage.getPermitRow(plate),
                TextUtils.normalizeArabicNumbers(permitsPage.getPlateArabicInTable(plate)),
                plateLettersAr(plate) + "-" + plate.getPlateNumber(),
                "Incorrect Arabic plate in table");

        Assertions.myAssertEquals(
                permitsPage.getPermitRow(plate),
                permitsPage.getPermitTypeInTable(plate),
                expectedType.toUpperCase(),
                "Incorrect permit type in table");
    }

    // Generates a plate and confirms no permit uses it, so the test can only ever edit or delete its own permit
    private SaudiPlate generateUnusedPlate() {
        SaudiPlate plate = SaudiPlateGenerator.generateRandomPlate();
        System.out.println("Generated Plate: " + plate);

        permitsPage.searchInputs(String.valueOf(plate.getPlateNumber()));
        Assertions.myAssertFalse(permitsPage.isPermitDisplayedInTable(plate),
                "A permit already exists for the generated plate: " + plate);
        return plate;
    }

    // Creates an Employee permit and returns its ID; the calling test deletes it
    private String createEmployeePermit(SaudiPlate plate) {
        permitsPage.clickAddPermitBtn()
                .enterPlateNumber(plate)
                .selectPermitType(dataModel().Permits.employeeType)
                .enterVehicleType(dataModel().Permits.VEHICLE_TYPE)
                .enterDriver(dataModel().Permits.DRIVER)
                .selectProject(dataModel().Permits.PROJECT)
                .selectStartDateTime(today(), START_TIME)
                .selectEndDateTime(lastDayOfCurrentMonth(), END_TIME)
                .clickSavePermit();

        verifyPermitCreated(plate, dataModel().Permits.employeeType);
        return permitsPage.getPermitIdInTable(plate);
    }

    // Opens the Edit form and confirms it shows the saved data of the permit
    private void openEditForm(SaudiPlate plate, String savedVehicleType) {
        permitsPage.editPermit(plate);
        Assertions.myAssertEquals(permitsPage.getVehicleTypeInput(),
                permitsPage.getVehicleTypeValue(), savedVehicleType, "Incorrect vehicle type in Edit form");
    }

    private void verifyPermitUpdated(SaudiPlate plate, String permitId) {
        Assertions.myAssertTrue(permitsPage.isPermitFormClosed(),
                "Permit form did not close after saving");

        permitsPage.waitForSuccessMessage(dataModel().Permits.UPDATED_MESSAGE);
        Assertions.myAssertEquals(
                permitsPage.getSuccessMessage(),
                permitsPage.getSuccessMessageText(),
                dataModel().Permits.UPDATED_MESSAGE,
                "Permit was not updated");

        permitsPage.waitForPopupToClose()
                .searchInputs(String.valueOf(plate.getPlateNumber()));

        Assertions.myAssertTrue(permitsPage.isPermitDisplayedInTable(plate),
                "Edited permit is not displayed in the table: " + plate);
        Assertions.myAssertEquals(permitsPage.getPermitRow(plate),
                permitsPage.getPermitIdInTable(plate), permitId, "A different permit record was updated");
    }

    private void verifyDriverInTable(SaudiPlate plate, String expectedDriver) {
        Assertions.myAssertEquals(permitsPage.getPermitRow(plate),
                permitsPage.getDriverInTable(plate), expectedDriver, "Incorrect driver in table");
    }

    private void verifyProjectInTable(SaudiPlate plate) {
        Assertions.myAssertEquals(permitsPage.getPermitRow(plate),
                permitsPage.getProjectInTable(plate), dataModel().Permits.PROJECT, "Incorrect project in table");
    }

    private void verifyTypeInTable(SaudiPlate plate, String expectedType) {
        Assertions.myAssertEquals(permitsPage.getPermitRow(plate),
                permitsPage.getPermitTypeInTable(plate), expectedType.toUpperCase(), "Incorrect permit type in table");
    }

    // The table has no Reason for visit column, so the saved value is read from the Edit form
    private void verifySavedVisitReason(SaudiPlate plate, String expectedReason) {
        openEditForm(plate, dataModel().Permits.VEHICLE_TYPE);
        Assertions.myAssertEquals(permitsPage.getVisitReasonInput(),
                permitsPage.getVisitReasonValue(), expectedReason, "Incorrect reason for visit");
    }

    // Deletes only the permit created by the calling test
    private void deleteCreatedPermit(SaudiPlate plate) {
        driver.navigate().refresh();
        permitsPage = new PermitsPage(driver);
        permitsPage.searchInputs(String.valueOf(plate.getPlateNumber()));
        Assertions.myAssertTrue(permitsPage.isPermitDisplayedInTable(plate),
                "Cleanup did not find the created permit: " + plate);
        permitsPage.deletePermit(plate);
        System.out.println("Cleanup deleted permit: " + plate);
    }

    // Attempts cleanup after a failed test and keeps the original failure as the reported one
    private void deleteCreatedPermitAfterFailure(SaudiPlate plate, Throwable testFailure) {
        try {
            deleteCreatedPermit(plate);
        } catch (RuntimeException | Error cleanupFailure) {
            System.out.println("Cleanup failed for permit " + plate + ": " + cleanupFailure.getMessage());
            testFailure.addSuppressed(cleanupFailure);
        }
    }

    // Deletes the registered permits only, and fails if any of them could not be deleted
    private void deleteRegisteredPermits(List<SaudiPlate> registeredPermits) {
        System.out.println("Permits to clean up: " + registeredPermits);
        // openPermits() does not wait for navigation; refreshing too early reloads the home page
        permitsPage.clearSearchInputs();

        for (SaudiPlate plate : List.copyOf(registeredPermits)) {
            try {
                deleteCreatedPermit(plate);
                registeredPermits.remove(plate);
            } catch (RuntimeException | AssertionError e) {
                System.out.println("Cleanup failed for permit " + plate + ": " + e.getMessage());
            }
        }
        Assertions.myAssertTrue(registeredPermits.isEmpty(),
                "Permits could not be cleaned up: " + registeredPermits);
    }

    // Positive Scenarios

    @Test(priority = 1 , description = "Add an Employee permit with a generated Saudi plate, valid from today to the last day "
            + "of the month, then verify its plate, Employee type, Project and Driver in the table")
    public void addEmployeePermitWithGeneratedSaudiPlate() {
        SaudiPlate plate = SaudiPlateGenerator.generateRandomPlate();
        System.out.println("Generated Plate: " + plate);

        permitsPage.clickAddPermitBtn()
                .enterPlateNumber(plate)
                .selectPermitType(dataModel().Permits.employeeType)
                .enterVehicleType(dataModel().Permits.VEHICLE_TYPE)
                .enterDriver(dataModel().Permits.DRIVER)
                .selectProject(dataModel().Permits.PROJECT)
                .selectStartDateTime(today(), START_TIME)
                .selectEndDateTime(lastDayOfCurrentMonth(), END_TIME);

        createdPermits.add(plate);
        permitsPage.clickSavePermit();
        verifyPermitCreated(plate, dataModel().Permits.employeeType);
        Assertions.myAssertEquals(permitsPage.getPermitRow(plate),
                permitsPage.getProjectInTable(plate), dataModel().Permits.PROJECT, "Incorrect project in table");
        Assertions.myAssertEquals(permitsPage.getPermitRow(plate),
                permitsPage.getDriverInTable(plate), dataModel().Permits.DRIVER, "Incorrect driver in table");
    }

    @Test(priority = 2 , description = "Edit an existing Employee permit: change its Driver and Vehicle Type, "
            + "then verify the same permit shows the new values and keeps its Employee type and Project")
    public void editEmployeePermitWithGeneratedSaudiPlate() {
        SaudiPlate plate = generateUnusedPlate();

        try {
            String permitId = createEmployeePermit(plate);

            openEditForm(plate, dataModel().Permits.VEHICLE_TYPE);
            permitsPage.enterVehicleType(dataModel().Permits.EDITED_VEHICLE_TYPE)
                    .enterDriver(dataModel().Permits.EDITED_DRIVER)
                    .clickSavePermit();

            verifyPermitUpdated(plate, permitId);
            verifyDriverInTable(plate, dataModel().Permits.EDITED_DRIVER);
            verifyTypeInTable(plate, dataModel().Permits.employeeType);
            verifyProjectInTable(plate);
            // The table has no Vehicle Type column, so the saved value is read from the Edit form
            openEditForm(plate, dataModel().Permits.EDITED_VEHICLE_TYPE);
        } catch (RuntimeException | Error testFailure) {
            deleteCreatedPermitAfterFailure(plate, testFailure);
            throw testFailure;
        }
        deleteCreatedPermit(plate);
    }

    @Test(priority = 4 , description = "Convert an existing Employee permit to a Visitor permit with a Reason for visit, "
            + "then verify the same permit is now of type Visitor with the saved reason and an unchanged Driver")
    public void editEmployeePermitWithPermitTypeFromEmployeeToVisitor() {
        SaudiPlate plate = generateUnusedPlate();

        try {
            String permitId = createEmployeePermit(plate);

            openEditForm(plate, dataModel().Permits.VEHICLE_TYPE);
            permitsPage.selectPermitType(dataModel().Permits.visitorType)
                    .enterVisitReason(dataModel().Permits.VISIT_REASON)
                    .clickSavePermit();

            verifyPermitUpdated(plate, permitId);
            verifyTypeInTable(plate, dataModel().Permits.visitorType);
            verifyDriverInTable(plate, dataModel().Permits.DRIVER);
            verifySavedVisitReason(plate, dataModel().Permits.VISIT_REASON);
        } catch (RuntimeException | Error testFailure) {
            deleteCreatedPermitAfterFailure(plate, testFailure);
            throw testFailure;
        }
        deleteCreatedPermit(plate);
    }

    // Delete permits created by the test so each test stays independent
    @Test(priority = 5 , description = "Clean up test data: delete the Employee permits created by the Add Employee test "
            + "in this run, and fail if any of them could not be deleted")
    public void deleteCreatedEmployeePermits() {
        deleteRegisteredPermits(createdPermits);
    }

    @Test(priority = 3 , description = "Add a Visitor permit with a generated Saudi plate and a Reason for visit, "
            + "then verify its plate, Visitor type, Driver and saved reason")
    public void addVisitorPermitWithVisitReason() {
        SaudiPlate plate = generateUnusedPlate();

        permitsPage.clickAddPermitBtn()
                .enterPlateNumber(plate)
                .selectPermitType(dataModel().Permits.visitorType)
                .enterVehicleType(dataModel().Permits.VEHICLE_TYPE)
                .enterDriver(dataModel().Permits.DRIVER)
                .enterVisitReason(dataModel().Permits.VISIT_REASON)
                .selectStartDateTime(today(), START_TIME)
                .selectEndDateTime(lastDayOfCurrentMonth(), END_TIME);

        createdVisitorPermits.add(plate);
        permitsPage.clickSavePermit();
        verifyPermitCreated(plate, dataModel().Permits.visitorType);

        verifyDriverInTable(plate, dataModel().Permits.DRIVER);
        verifySavedVisitReason(plate, dataModel().Permits.VISIT_REASON);
    }

    // Delete permits created by the test so each test stays independent
    @Test(priority = 6 , description = "Clean up test data: delete the Visitor permits created by the Add Visitor test "
            + "in this run, and fail if any of them could not be deleted")
    public void deleteCreatedVisitPermits() {
        deleteRegisteredPermits(createdVisitorPermits);
    }

}
