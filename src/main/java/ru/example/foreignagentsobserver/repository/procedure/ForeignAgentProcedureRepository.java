package ru.example.foreignagentsobserver.repository.procedure;

import org.springframework.stereotype.Repository;
import ru.example.foreignagentsobserver.model.ForeignAgent;

import java.util.List;

@Repository
public interface ForeignAgentProcedureRepository {

    void saveAllProcedure(List<ForeignAgent> agents);
}
