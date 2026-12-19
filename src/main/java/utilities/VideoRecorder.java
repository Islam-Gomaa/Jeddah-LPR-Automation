package utilities;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class VideoRecorder {

    private Process process;
    private String outputPath;

    // The configured executable, or the one on PATH. -DffmpegPath wins over Configuration.properties
    private static String ffmpegPath() {
        String path = System.getProperty("ffmpegPath", ConfigReader.get("ffmpegPath")).trim();
        return path.isEmpty() ? "ffmpeg" : path;
    }

    // Each system captures its screen with another FFmpeg device. Null if the system is not supported
    private static List<String> screenInput() {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        if (os.startsWith("windows")) {
            return List.of("-f", "gdigrab", "-framerate", "20", "-i", "desktop");
        }
        if (os.startsWith("mac")) {
            return List.of("-f", "avfoundation", "-framerate", "20", "-capture_cursor", "1",
                    "-i", "Capture screen 0:none");
        }
        return null;
    }

    // A test always runs without its recording
    private void reportUnavailable(String reason) {
        process = null;
        System.out.println("Video recording unavailable: " + reason);
    }

    public void startRecording(String testName) {

        try {

            if (process != null && process.isAlive()) {
                System.out.println("Recording already running...");
                return;
            }

            List<String> screenInput = screenInput();
            if (screenInput == null) {
                reportUnavailable(System.getProperty("os.name") + " is not supported");
                return;
            }

            String folderPath = "test-recordings";
            new File(folderPath).mkdirs();

            outputPath = folderPath
                    + File.separator
                    + testName.replaceAll("[^a-zA-Z0-9-_]", "_")
                    + "_"
                    + System.currentTimeMillis()
                    + ".mp4";

            List<String> command = new ArrayList<>(List.of(ffmpegPath(), "-y"));
            command.addAll(screenInput);
            command.addAll(List.of(

                    // FIX FOR ODD SCREEN WIDTHS
                    "-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2",
                    "-c:v", "libx264",
                    "-preset", "ultrafast",
                    "-pix_fmt", "yuv420p",

                    outputPath
            ));

            Process started = new ProcessBuilder(command).start();
            process = started;

            // اقرأ stderr
            Thread logReader = new Thread(() -> {
                try (BufferedReader br =
                             new BufferedReader(
                                     new InputStreamReader(
                                             started.getErrorStream()))) {

                    String line;

                    while ((line = br.readLine()) != null) {
                        System.out.println("FFMPEG >> " + line);
                    }

                } catch (Exception ignored) {
                }
            });
            logReader.setDaemon(true);
            logReader.start();

            // FFmpeg exits at once if it can't capture the screen
            if (started.waitFor(3, TimeUnit.SECONDS)) {
                reportUnavailable("FFmpeg stopped with exit code " + started.exitValue() + ", see FFMPEG >> above");
                return;
            }

            System.out.println("\n====================================");
            System.out.println("Video Recording Started");
            System.out.println("Process Alive : " + process.isAlive());
            System.out.println("Output File   : " + outputPath);
            System.out.println("====================================\n");

        } catch (InterruptedException e) {
            process.destroy();
            Thread.currentThread().interrupt();
            reportUnavailable("the test was interrupted");
        } catch (Exception e) {
            reportUnavailable(e.getMessage());
        }
    }

    public void stopRecording() {

        try {

            if (process == null) {
                return;
            }

            if (!process.isAlive()) {

                System.out.println("Recording process already stopped.");
                return;
            }

            try {

                OutputStream os = process.getOutputStream();

                os.write("q\n".getBytes());

                os.flush();

                os.close();

            } catch (Exception ignored) {
            }

            boolean finished =
                    process.waitFor(15, TimeUnit.SECONDS);

            if (!finished) {

                process.destroy();

                if (!process.waitFor(5, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                }
            }

            File video = new File(outputPath);

            System.out.println("\n====================================");
            System.out.println("Video Recording Stopped");
            System.out.println("Saved File : " + outputPath);

            if (video.exists()) {
                System.out.println("File Size  : "
                        + (video.length() / 1024)
                        + " KB");
            }

            System.out.println("====================================\n");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}