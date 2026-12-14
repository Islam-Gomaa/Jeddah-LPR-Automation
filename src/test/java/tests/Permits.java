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

    // Positive Scenarios

    @Test(priority = 1 , description = "Add an Employee permit with a generated Saudi plate, "
            + "today as Start Date and the last day of the month as End Date")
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

    @Test(priority = 2 , description = "")
    public void editEmployeePermitWithGeneratedSaudiPlate() {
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
    @Test(priority = 3 , description = "")
    public void editEmployeePermitWithPermitTypeFromEmployeeToVisitor() {
        SaudiPlate plate = SaudiPlateGenerator.generateRandomPlate();
        System.out.println("Generated Plate: " + plate);

        permitsPage.editPermit(plate)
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

    // Delete permits created by the test so each test stays independent
    @Test(priority = 4)
    public void deleteCreatedEmployeePermits() {
        for (SaudiPlate plate : createdPermits) {
            try {
                driver.navigate().refresh();
                permitsPage = new PermitsPage(driver);
                permitsPage.searchInputs(String.valueOf(plate.getPlateNumber()));
                if (permitsPage.isPermitDisplayedInTable(plate)) {
                    permitsPage.deletePermit(plate);
                }
            } catch (RuntimeException e) {
                System.out.println("Cleanup failed for permit " + plate + ": " + e.getMessage());}}
        createdPermits.clear();
    }

    @Test(priority = 3 ,description = "Add a Visitor permit with a reason for visit")
    public void addVisitorPermitWithVisitReason() {
        SaudiPlate plate = SaudiPlateGenerator.generateRandomPlate();
        System.out.println("Generated Plate: " + plate);

        permitsPage.clickAddPermitBtn()
                .enterPlateNumber(plate)
                .selectPermitType(dataModel().Permits.visitorType)
                .enterVehicleType(dataModel().Permits.VEHICLE_TYPE)
                .enterDriver(dataModel().Permits.DRIVER)
                .enterVisitReason(dataModel().Permits.VISIT_REASON)
                .selectStartDateTime(today(), START_TIME)
                .selectEndDateTime(lastDayOfCurrentMonth(), END_TIME);

        createdPermits.add(plate);
        permitsPage.clickSavePermit();
        verifyPermitCreated(plate, dataModel().Permits.visitorType);

        Assertions.myAssertEquals(permitsPage.getPermitRow(plate),
                permitsPage.getProjectInTable(plate), dataModel().Permits.PROJECT, "Incorrect project in table");
        Assertions.myAssertEquals(permitsPage.getPermitRow(plate),
                permitsPage.getDriverInTable(plate), dataModel().Permits.DRIVER, "Incorrect driver in table");
    }

    // Delete permits created by the test so each test stays independent
    @Test(priority = 4)
    public void deleteCreatedVisitPermits() {
        for (SaudiPlate plate : createdPermits) {
            try {
                driver.navigate().refresh();
                permitsPage = new PermitsPage(driver);
                permitsPage.searchInputs(String.valueOf(plate.getPlateNumber()));
                if (permitsPage.isPermitDisplayedInTable(plate)) {
                    permitsPage.deletePermit(plate);
                }
            } catch (RuntimeException e) {
                System.out.println("Cleanup failed for permit " + plate + ": " + e.getMessage());}}
        createdPermits.clear();
    }





}
