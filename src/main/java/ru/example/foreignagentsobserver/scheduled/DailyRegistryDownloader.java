package ru.example.foreignagentsobserver.scheduled;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.example.foreignagentsobserver.dto.SyncData;
import ru.example.foreignagentsobserver.integration.ExcelDownloader;
import ru.example.foreignagentsobserver.service.ForeignAgentService;
import ru.example.foreignagentsobserver.service.SyncService;

import java.io.File;

@Component
@RequiredArgsConstructor
@Slf4j
public class DailyRegistryDownloader {

    private final ExcelDownloader downloader = new ExcelDownloader();
    private final ForeignAgentService foreignAgentService;
    private final SyncService syncService;

    // Это с тестовым параметром, скачивающим реестр каждые 10 секунд.
    // Можно поменять на любое значение (раз в сутки/неделю/месяц)
    @Scheduled(fixedRate = 10000)
    public void downloadDaily() {
        log.info("Запуск ежедневного скачивания реестра...");

        try {
            File excelFile = downloader.downloadRegistry();
            log.info("Файл скачан: {}", excelFile.getName());

            // Обрабатываем Excel и получаем данные для синхронизации
            SyncData syncData = foreignAgentService.processExcel(excelFile);

            log.info("Обработка завершена. Данные для синхронизации подготовлены");

            // Имитируем отправку в другое приложение
            syncService.mockSendSyncData(syncData);

            // Или реальная отправка
            // syncService.sendSyncData(syncData);

            log.info("Ежедневное скачивание завершено успешно");

        } catch (Exception e) {
            log.error("Ошибка при скачивании и обработке реестра", e);
        }
    }
}
