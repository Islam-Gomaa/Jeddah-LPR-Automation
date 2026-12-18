package base;

import org.openqa.selenium.WebDriver;
import org.testng.ITestResult;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import utilities.ConfigReader;
import utilities.DriverFactory;
import utilities.VideoRecorder;
import java.lang.reflect.Method;
import java.time.Duration;
import org.testng.annotations.Listeners;
import listeners.AllureListener;
import utils.Assertions;

import java.awt.AWTException;


@Listeners(AllureListener.class)
public class BaseTests {

    protected WebDriver driver;
    public VideoRecorder recorder;

    // False when the test continues in the logged-in browser of the previous test
    protected boolean newBrowser;

    // A test class can return true to keep one logged-in browser for all its tests
    protected boolean reuseBrowser() {
        return false;
    }

    @BeforeMethod
    public void setUp(Method method) throws AWTException {

        System.out.println("Starting Test: " + method.getName());

        // Start recording
        recorder = new VideoRecorder();
        recorder.startRecording(method.getName());

        newBrowser = driver == null;
        if (!newBrowser) {
            return;
        }

        // Create driver from configuration
        driver = DriverFactory.createDriver(
                ConfigReader.get("browser"));

        Assertions.setDriver(driver);

        // Maximize window
        driver.manage().window().maximize();

        // Implicit wait
        driver.manage().timeouts()
                .implicitlyWait(Duration.ofSeconds(10));
    }

    protected void openSystem() {
        driver.get(ConfigReader.get("baseUrl"));
    }

    @AfterMethod
    public void tearDown(ITestResult result) {

        recorder.stopRecording();

        System.out.println("Recording stopped");

        // A failed test may leave the browser in any state, so the next test gets a new one
        if (!reuseBrowser() || !result.isSuccess()) {
            quitBrowser();
        }
    }

    @AfterClass(alwaysRun = true)
    public void quitBrowser() {
        if (driver != null) {
            driver.quit();
            driver = null;
        }
    }
}