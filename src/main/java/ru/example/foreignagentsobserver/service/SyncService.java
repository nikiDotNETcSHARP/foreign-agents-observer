package ru.example.foreignagentsobserver.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import ru.example.foreignagentsobserver.model.SyncData;

@Service
@RequiredArgsConstructor
@Slf4j
public class SyncService {

    /**
     * Имитация отправки в основное приложение
     */
    @Async
    public void mockSendSyncData(SyncData syncData) {
        try {
            log.info("=== ИМИТАЦИЯ ОТПРАВКИ В ДРУГОЕ ПРИЛОЖЕНИЕ ===");
            log.info("Отправляемые данные:");
            log.info("- Новые записи: {}", syncData.getAgentsToInsert().size());
            log.info("- Обновляемые записи: {}", syncData.getAgentsToUpdate().size());
            log.info("- Удаляемые записи: {}", syncData.getIdsToDelete().size());

            log.info("");

            log.info("Имитация отправки завершена");
        } catch (Exception e) {
            log.error("Ошибка при имитации отправки", e);
        }
    }
}