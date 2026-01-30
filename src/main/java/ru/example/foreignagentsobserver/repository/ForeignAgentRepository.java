package ru.example.foreignagentsobserver.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.example.foreignagentsobserver.model.ForeignAgent;
import ru.example.foreignagentsobserver.repository.procedure.ForeignAgentProcedureRepository;

@Repository
public interface ForeignAgentRepository extends JpaRepository<ForeignAgent, Long>, ForeignAgentProcedureRepository {
}