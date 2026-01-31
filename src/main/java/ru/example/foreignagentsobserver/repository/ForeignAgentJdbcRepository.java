package ru.example.foreignagentsobserver.repository;

import org.springframework.stereotype.Repository;
import ru.example.foreignagentsobserver.model.ForeignAgent;

import java.util.List;

@Repository
public interface ForeignAgentJdbcRepository  {

    List<ForeignAgent> findAll();

    void saveAllProcedure(List<ForeignAgent> agents);

    void updateAgentsInBatch(List<ForeignAgent> agentsToUpdate);

    void deleteAll(List<ForeignAgent> agents);
}
