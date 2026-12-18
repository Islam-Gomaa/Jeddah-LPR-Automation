package tests;

import base.BaseTests;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import pages.VisitorsLogPage;
import pages.VisitorsLogPage.VisitorLog;
import utilities.AuthHelper;

// These tests only read the existing logs. They never create, change, export or delete Stage records
public class VisitorsLog extends BaseTests {

    private VisitorsLogPage visitorsLogPage;

    // Every test opens the page again and changes no records, so the browser can be shared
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

}
