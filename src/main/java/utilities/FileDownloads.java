package utilities;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.stream.Stream;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chromium.HasCdp;
import org.openqa.selenium.support.ui.WebDriverWait;

public final class FileDownloads {

    private FileDownloads() {
    }

    // Sends the browser's downloads to a new empty folder, so a test only ever sees its own file
    public static Path useNewFolder(WebDriver driver) {
        try {
            Path folder = Files.createTempDirectory("lpr-downloads");
            ((HasCdp) driver).executeCdpCommand("Browser.setDownloadBehavior",
                    Map.of("behavior", "allow", "downloadPath", folder.toString()));
            return folder;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // Chrome keeps the .crdownload extension until the file is complete
    public static Path waitForFile(WebDriver driver, Path folder, String extension) {
        return new WebDriverWait(driver, Duration.ofSeconds(30))
                .withMessage("No " + extension + " file was downloaded to " + folder)
                .until(d -> {
                    try (Stream<Path> files = Files.list(folder)) {
                        return files.filter(file -> file.toString().endsWith(extension))
                                .findFirst().orElse(null);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
    }
}
