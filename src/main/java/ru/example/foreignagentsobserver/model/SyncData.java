package ru.example.foreignagentsobserver.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import ru.example.foreignagentsobserver.model.ForeignAgent;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class SyncData {
    private List<ForeignAgent> agentsToInsert;
    private List<ForeignAgent> agentsToUpdate;
    private List<Long> idsToDelete; // Просто ID для удаления
    private String timestamp;
    private String source = "foreign-agents-observer";
}