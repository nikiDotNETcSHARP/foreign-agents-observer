package ru.example.foreignagentsobserver.repository.procedure;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.example.foreignagentsobserver.model.ForeignAgent;

import java.sql.*;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class ForeignAgentProcedureRepositoryImpl implements ForeignAgentProcedureRepository {

    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public void saveAllProcedure(List<ForeignAgent> agents) {
        if (agents == null || agents.isEmpty()) {
            return;
        }

        int batchSize = 300;

        for (int i = 0; i < agents.size(); i += batchSize) {
            List<ForeignAgent> batch = agents.subList(i, Math.min(i + batchSize, agents.size()));
            saveBatch(batch);
        }
    }

    private void saveBatch(List<ForeignAgent> agents) {
        jdbcTemplate.execute((Connection conn) -> {
            String procedureCall = "{CALL save_single_agent(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)}";

            try (CallableStatement stmt = conn.prepareCall(procedureCall)) {
                for (ForeignAgent agent : agents) {
                    setParameters(stmt, agent);
                    stmt.addBatch();
                }

                stmt.executeBatch();
            }
            return null;
        });
    }

    private void setParameters(CallableStatement stmt, ForeignAgent agent) throws SQLException {
        int paramIndex = 1;

        setDateOrNull(stmt, paramIndex++, agent.getAccountAgreementDate());
        setDateOrNull(stmt, paramIndex++, agent.getAccountOpeningDate());
        setStringOrNull(stmt, paramIndex++, agent.getAddress(), Types.CLOB);
        setStringOrNull(stmt, paramIndex++, agent.getAgentType(), Types.VARCHAR);
        setStringOrNull(stmt, paramIndex++, agent.getAuthorizedBankName(), Types.VARCHAR);
        setStringOrNull(stmt, paramIndex++, agent.getBankBic(), Types.VARCHAR);
        setDateOrNull(stmt, paramIndex++, agent.getBirthDate());
        setStringOrNull(stmt, paramIndex++, agent.getCorrespondentAccount(), Types.VARCHAR);
        setStringOrNull(stmt, paramIndex++, agent.getEntryNumber(), Types.VARCHAR);
        setDateOrNull(stmt, paramIndex++, agent.getExclusionDecisionDate());
        setStringOrNull(stmt, paramIndex++, agent.getFullName(), Types.CLOB);
        setDateOrNull(stmt, paramIndex++, agent.getInclusionDecisionDate());
        setStringOrNull(stmt, paramIndex++, agent.getInclusionReason(), Types.CLOB);
        setStringOrNull(stmt, paramIndex++, agent.getInn(), Types.VARCHAR);
        setStringOrNull(stmt, paramIndex++, agent.getOgrn(), Types.VARCHAR);
        setStringOrNull(stmt, paramIndex++, agent.getParticipantsName(), Types.CLOB);
        setDateOrNull(stmt, paramIndex++, agent.getPublicationDate());
        setStringOrNull(stmt, paramIndex++, agent.getRegistrationNumber(), Types.VARCHAR);
        setTimestampOrNull(stmt, paramIndex++, agent.getRegistryExportDate());
        setStringOrNull(stmt, paramIndex++, agent.getSnils(), Types.VARCHAR);
        setStringOrNull(stmt, paramIndex++, agent.getSpecialAccountNumber(), Types.VARCHAR);
        setStringOrNull(stmt, paramIndex++, agent.getWebsiteDomain(), Types.CLOB);
    }

    private void setDateOrNull(CallableStatement stmt, int index, java.time.LocalDate date) throws SQLException {
        if (date != null) {
            stmt.setDate(index, java.sql.Date.valueOf(date));
        } else {
            stmt.setNull(index, Types.DATE);
        }
    }

    private void setTimestampOrNull(CallableStatement stmt, int index, java.time.LocalDateTime dateTime) throws SQLException {
        if (dateTime != null) {
            stmt.setTimestamp(index, java.sql.Timestamp.valueOf(dateTime));
        } else {
            stmt.setNull(index, Types.TIMESTAMP);
        }
    }

    private void setStringOrNull(CallableStatement stmt, int index, String value, int sqlType) throws SQLException {
        if (value != null && !value.trim().isEmpty()) {
            stmt.setString(index, value);
        } else {
            stmt.setNull(index, sqlType);
        }
    }
}