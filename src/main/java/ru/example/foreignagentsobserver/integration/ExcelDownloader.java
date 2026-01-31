package ru.example.foreignagentsobserver.integration;

import io.github.bonigarcia.wdm.WebDriverManager;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

@Component
@Slf4j
public class ExcelDownloader {

    @PostConstruct
    public void init() {
        WebDriverManager.chromedriver().setup();
        log.info("ChromeDriver настроен через WebDriverManager");
    }

    /**
     * Метод для скачивания реестра иностранных агентов
     */
    public File downloadRegistry() throws Exception {
        ChromeOptions options = new ChromeOptions();

        Map<String, Object> prefs = new HashMap<>();
        prefs.put("download.default_directory", "C:\\temp\\downloads");
        prefs.put("download.prompt_for_download", false);

        options.setExperimentalOption("prefs", prefs);

        WebDriver driver = new ChromeDriver(options);

        try {
            driver.get("https://minjust.gov.ru/ru/pages/reestr-inostryannykh-agentov/");

            Thread.sleep(3000);

            WebElement downloadButton = driver.findElement(By.id("registry_download_xls"));
            downloadButton.click();

            System.out.println("Скачивание началось...");

            Thread.sleep(5000);

            File downloadDir = new File("C:\\temp\\downloads");
            File[] files = downloadDir.listFiles((dir, name) ->
                    name.toLowerCase().endsWith(".xls") ||
                            name.toLowerCase().endsWith(".xlsx"));

            if (files == null || files.length == 0) {
                throw new RuntimeException("Файл не найден в папке");
            }

            Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
            File downloadedFile = files[0];

            System.out.println("Скачан: " + downloadedFile.getName());

            return downloadedFile;

        } finally {
            driver.quit();
        }
    }
}
