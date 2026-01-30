package ru.example.foreignagentsobserver.repository.sync;

import org.springframework.stereotype.Repository;
import ru.example.foreignagentsobserver.dto.SyncData;
import ru.example.foreignagentsobserver.model.ForeignAgent;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Repository
public class SyncRepository {

    private static final DateTimeFormatter TIMESTAMP_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * Подготавливает данные для синхронизации
     */
    public SyncData prepareSyncData(
            List<ForeignAgent> agentsToInsert,
            List<ForeignAgent> agentsToUpdate,
            List<ForeignAgent> agentsToDelete) {

        // Преобразуем записи для удаления в список ID
        List<Long> idsToDelete = agentsToDelete.stream()
                .map(ForeignAgent::getId)
                .collect(Collectors.toList());

        return new SyncData(
                agentsToInsert,
                agentsToUpdate,
                idsToDelete,
                LocalDateTime.now().format(TIMESTAMP_FORMATTER),
                "foreign-agents-observer"
        );
    }
}