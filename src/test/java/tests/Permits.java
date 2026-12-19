package tests;

import static dataReader.ReadDataFromJson.dataModel;

import api.SaudiPlate;
import api.SaudiPlateGenerator;
import base.BaseTests;
import java.util.ArrayList;
import java.util.List;
import org.testng.annotations.*;
import pages.PermitsPage;
import pages.VisitorCarsPage;
import utilities.AuthHelper;
import utils.Assertions;

public class Permits extends BaseTests {

    enum RequiredField { PLATE, VEHICLE_TYPE, PROJECT, START_DATE, END_DATE }

    private PermitsPage permitsPage;
    private final List<SaudiPlate> createdPermits = new ArrayList<>();
    private final List<SaudiPlate> createdVisitorPermits = new ArrayList<>();

    // Every test opens its pages again and only uses its own records, so the browser can be shared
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
        permitsPage = new PermitsPage(driver).open();
    }

    // Cleanup of the permits created by these tests

    // Deletes only the permit created by the calling test, then the car that the permit added to Visitor Cars
    private void deleteCreatedPermit(SaudiPlate plate) {
        permitsPage.openAndDeletePermit(plate);
        System.out.println("Cleanup deleted permit: " + plate);
        if (new VisitorCarsPage(driver).openAndDeleteCarIfListed(plate)) {
            System.out.println("Cleanup deleted car: " + plate);
        }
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
                .fillEmployeePermitForm(plate, dataModel().Permits);

        createdPermits.add(plate);
        permitsPage.clickSavePermit();
        permitsPage.verifyPermitCreated(plate, dataModel().Permits.employeeType, dataModel().Permits)
                .verifyProjectInTable(plate, dataModel().Permits.PROJECT)
                .verifyDriverInTable(plate, dataModel().Permits.DRIVER);
    }

    @Test(priority = 2 , description = "Edit an existing Employee permit: change its Driver and Vehicle Type, "
            + "then verify the same permit shows the new values and keeps its Employee type and Project")
    public void editEmployeePermitWithGeneratedSaudiPlate() {
        SaudiPlate plate = SaudiPlateGenerator.generateRandomPlate();
        System.out.println("Generated Plate: " + plate);
        permitsPage.verifyPlateIsUnused(plate);

        try {
            permitsPage.createEmployeePermit(plate, dataModel().Permits)
                    .verifyPermitCreated(plate, dataModel().Permits.employeeType, dataModel().Permits);
            String permitId = permitsPage.getPermitIdInTable(plate);

            permitsPage.editPermit(plate)
                    .verifyVehicleTypeInEditForm(dataModel().Permits.VEHICLE_TYPE)
                    .updateVehicleTypeAndDriver(dataModel().Permits)
                    .verifyPermitUpdated(plate, permitId, dataModel().Permits)
                    .verifyDriverInTable(plate, dataModel().Permits.EDITED_DRIVER)
                    .verifyTypeInTable(plate, dataModel().Permits.employeeType)
                    .verifyProjectInTable(plate, dataModel().Permits.PROJECT);
            // The table has no Vehicle Type column, so the saved value is read from the Edit form
            permitsPage.editPermit(plate)
                    .verifyVehicleTypeInEditForm(dataModel().Permits.EDITED_VEHICLE_TYPE);
        } catch (RuntimeException | Error testFailure) {
            deleteCreatedPermitAfterFailure(plate, testFailure);
            throw testFailure;
        }
        deleteCreatedPermit(plate);
    }

    @Test(priority = 4 , description = "Convert an existing Employee permit to a Visitor permit with a Reason for visit, "
            + "then verify the same permit is now of type Visitor with the saved reason and an unchanged Driver")
    public void editEmployeePermitWithPermitTypeFromEmployeeToVisitor() {
        SaudiPlate plate = SaudiPlateGenerator.generateRandomPlate();
        System.out.println("Generated Plate: " + plate);
        permitsPage.verifyPlateIsUnused(plate);

        try {
            permitsPage.createEmployeePermit(plate, dataModel().Permits)
                    .verifyPermitCreated(plate, dataModel().Permits.employeeType, dataModel().Permits);
            String permitId = permitsPage.getPermitIdInTable(plate);

            permitsPage.editPermit(plate)
                    .verifyVehicleTypeInEditForm(dataModel().Permits.VEHICLE_TYPE)
                    .convertToVisitorPermit(dataModel().Permits)
                    .verifyPermitUpdated(plate, permitId, dataModel().Permits)
                    .verifyTypeInTable(plate, dataModel().Permits.visitorType)
                    .verifyDriverInTable(plate, dataModel().Permits.DRIVER);
            // The table has no Reason for visit column, so the saved value is read from the Edit form
            permitsPage.editPermit(plate)
                    .verifyVehicleTypeInEditForm(dataModel().Permits.VEHICLE_TYPE)
                    .verifyVisitReasonInEditForm(dataModel().Permits.VISIT_REASON);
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
        SaudiPlate plate = SaudiPlateGenerator.generateRandomPlate();
        System.out.println("Generated Plate: " + plate);
        permitsPage.verifyPlateIsUnused(plate);

        permitsPage.clickAddPermitBtn()
                .fillVisitorPermitForm(plate, dataModel().Permits);

        createdVisitorPermits.add(plate);
        permitsPage.clickSavePermit()
                .verifyPermitCreated(plate, dataModel().Permits.visitorType, dataModel().Permits)
                .verifyDriverInTable(plate, dataModel().Permits.DRIVER);
        // The table has no Reason for visit column, so the saved value is read from the Edit form
        permitsPage.editPermit(plate)
                .verifyVehicleTypeInEditForm(dataModel().Permits.VEHICLE_TYPE)
                .verifyVisitReasonInEditForm(dataModel().Permits.VISIT_REASON);
    }

    // Delete permits created by the test so each test stays independent
    @Test(priority = 6 , description = "Clean up test data: delete the Visitor permits created by the Add Visitor test "
            + "in this run, and fail if any of them could not be deleted")
    public void deleteCreatedVisitPermits() {
        deleteRegisteredPermits(createdVisitorPermits);
    }

}
