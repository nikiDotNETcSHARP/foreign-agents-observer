package ru.example.foreignagentsobserver.repository.procedure;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.example.foreignagentsobserver.model.ForeignAgent;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class ForeignAgentProcedureRepositoryImpl implements ForeignAgentProcedureRepository {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void saveAllProcedure(List<ForeignAgent> agents) {
        if (agents == null || agents.isEmpty()) {
            return;
        }

        String callSql = "{ CALL save_single_agent(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) }";

        jdbcTemplate.batchUpdate(callSql, agents.stream()
                .map(agent -> new Object[]{
                        convertToSqlDate(agent.getAccountAgreementDate()),
                        convertToSqlDate(agent.getAccountOpeningDate()),
                        agent.getAddress(),
                        agent.getAgentType(),
                        agent.getAuthorizedBankName(),
                        agent.getBankBic(),
                        convertToSqlDate(agent.getBirthDate()),
                        agent.getCorrespondentAccount(),
                        agent.getEntryNumber(),
                        convertToSqlDate(agent.getExclusionDecisionDate()),
                        agent.getFullName(),
                        convertToSqlDate(agent.getInclusionDecisionDate()),
                        agent.getInclusionReason(),
                        agent.getInn(),
                        agent.getOgrn(),
                        agent.getParticipantsName(),
                        convertToSqlDate(agent.getPublicationDate()),
                        agent.getRegistrationNumber(),
                        convertToSqlTimestamp(agent.getRegistryExportDate()),
                        agent.getSnils(),
                        agent.getSpecialAccountNumber(),
                        agent.getWebsiteDomain()
                })
                .toList());
    }

    private java.sql.Date convertToSqlDate(LocalDate localDate) {
        return localDate != null ? java.sql.Date.valueOf(localDate) : null;
    }

    private java.sql.Timestamp convertToSqlTimestamp(LocalDateTime localDateTime) {
        return localDateTime != null ? java.sql.Timestamp.valueOf(localDateTime) : null;
    }
}