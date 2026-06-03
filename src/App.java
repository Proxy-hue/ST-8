import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class App {
    private static final String BASE_URL = "http://www.papercdcase.com/";
    private static final Path DATA_FILE = Path.of("data", "data.txt");
    private static final Path RESULT_DIR = Path.of("result").toAbsolutePath();
    private static final Path RESULT_FILE = RESULT_DIR.resolve("cd.pdf");

    public static void main(String[] args) throws Exception {
        AlbumData albumData = AlbumData.fromFile(DATA_FILE);
        Files.createDirectories(RESULT_DIR);
        Files.deleteIfExists(RESULT_FILE);

        ChromeOptions options = new ChromeOptions();
        options.setAcceptInsecureCerts(true);
        Map<String, Object> prefs = new HashMap<>();
        prefs.put("download.default_directory", RESULT_DIR.toString());
        prefs.put("download.prompt_for_download", false);
        prefs.put("plugins.always_open_pdf_externally", true);
        options.setExperimentalOption("prefs", prefs);

        WebDriver webDriver = new ChromeDriver(options);
        try {
            WebDriverWait wait = new WebDriverWait(webDriver, Duration.ofSeconds(30));
            webDriver.get(BASE_URL);

            wait.until(ExpectedConditions.visibilityOfElementLocated(By.name("artist")))
                    .sendKeys(albumData.artist());
            webDriver.findElement(By.name("title")).sendKeys(albumData.title());

            for (int i = 0; i < albumData.tracks().size(); i++) {
                webDriver.findElement(By.name("track" + (i + 1))).sendKeys(albumData.tracks().get(i));
            }

            webDriver.findElement(By.xpath("//input[@name='template' and @value='jewel']")).click();
            webDriver.findElement(By.xpath("//input[@name='size' and @value='a4']")).click();

            WebElement submitButton = webDriver.findElement(By.name("submit"));
            submitButton.submit();

            waitForPdfDownload();
        } finally {
            webDriver.quit();
        }
    }

    private static void waitForPdfDownload() throws IOException, InterruptedException {
        Path downloadedPdf = RESULT_DIR.resolve("papercdcase.pdf");
        long deadline = System.currentTimeMillis() + Duration.ofSeconds(60).toMillis();

        while (System.currentTimeMillis() < deadline) {
            if (Files.exists(RESULT_FILE) && Files.size(RESULT_FILE) > 0) {
                return;
            }
            if (Files.exists(downloadedPdf) && Files.size(downloadedPdf) > 0) {
                Files.move(downloadedPdf, RESULT_FILE);
                return;
            }
            Thread.sleep(500);
        }

        throw new IOException("PDF file was not downloaded to " + RESULT_FILE);
    }

    private record AlbumData(String artist, String title, List<String> tracks) {
        private static AlbumData fromFile(Path path) throws IOException {
            List<String> lines = Files.readAllLines(path).stream()
                    .map(String::trim)
                    .filter(line -> !line.isEmpty())
                    .collect(Collectors.toList());

            if (lines.size() < 3) {
                throw new IOException("data.txt must contain artist, title and at least one track");
            }
            if (lines.size() > 18) {
                throw new IOException("data.txt must contain no more than 16 tracks for the basic form");
            }

            return new AlbumData(lines.get(0), lines.get(1), lines.subList(2, lines.size()));
        }
    }
}
