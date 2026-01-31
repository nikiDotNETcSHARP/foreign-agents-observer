package ru.example.foreignagentsobserver.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class SyncData {
    private List<ForeignAgent> agentsToInsert;
    private List<ForeignAgent> agentsToUpdate;
    private List<ForeignAgent> idsToDelete;
    private String timestamp;
    private String source = "foreign-agents-observer";

    public boolean isEmpty() {
        return (agentsToInsert == null || agentsToInsert.isEmpty()) &&
                (agentsToUpdate == null || agentsToUpdate.isEmpty()) &&
                (idsToDelete == null || idsToDelete.isEmpty());
    }
}