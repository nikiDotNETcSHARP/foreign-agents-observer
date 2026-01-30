package ru.example.foreignagentsobserver.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import ru.example.foreignagentsobserver.dto.SyncData;

@Service
@RequiredArgsConstructor
@Slf4j
public class SyncService {

    private final ObjectMapper objectMapper;

    /**
     * Имитация отправки (для тестирования)
     */
    @Async
    public void mockSendSyncData(SyncData syncData) {
        try {
            log.info("=== ИМИТАЦИЯ ОТПРАВКИ В ДРУГОЕ ПРИЛОЖЕНИЕ ===");
            log.info("Отправляемые данные:");
            log.info("- Новые записи: {}", syncData.getAgentsToInsert().size());
            log.info("- Обновляемые записи: {}", syncData.getAgentsToUpdate().size());
            log.info("- ID для удаления: {}", syncData.getIdsToDelete().size());

            // Имитируем преобразование в JSON
            String json = objectMapper.writeValueAsString(syncData);
            log.debug("Данные в JSON (первые 200 символов): {}",
                    json.substring(0, Math.min(json.length(), 200)));

            log.info("Имитация отправки завершена");
        } catch (Exception e) {
            log.error("Ошибка при имитации отправки", e);
        }
    }
}