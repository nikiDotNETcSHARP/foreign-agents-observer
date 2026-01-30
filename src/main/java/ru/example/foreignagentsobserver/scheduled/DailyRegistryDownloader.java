package ru.example.foreignagentsobserver.scheduled;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.example.foreignagentsobserver.integration.ExcelDownloader;
import ru.example.foreignagentsobserver.service.ForeignAgentService;

import java.io.File;

@Component
@RequiredArgsConstructor
public class DailyRegistryDownloader {

    private final ExcelDownloader downloader = new ExcelDownloader();
    private final ForeignAgentService foreignAgentService;

    // Это с тестовым параметром, скачивающим реестр каждые 10 секунд.
    // Можно поменять на любое значение (раз в сутки/неделю/месяц)
    @Scheduled(fixedRate = 10000)
    public void downloadDaily() {
        System.out.println("Запуск ежедневного скачивания реестра...");

        try {
            File excelFile = downloader.downloadRegistry();

            foreignAgentService.parseExcelAndSave(excelFile);

            System.out.println("Ежедневное скачивание завершено: " + excelFile.getName());

        } catch (Exception e) {
            System.err.println("Ошибка при скачивании: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
