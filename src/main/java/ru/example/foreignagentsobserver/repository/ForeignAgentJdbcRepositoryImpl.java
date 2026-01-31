package ru.example.foreignagentsobserver.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.example.foreignagentsobserver.model.ForeignAgent;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Repository
@RequiredArgsConstructor
@Slf4j
public class ForeignAgentJdbcRepositoryImpl implements ForeignAgentJdbcRepository {

    private final JdbcTemplate jdbcTemplate;

    public List<ForeignAgent> findAll() {
        log.debug("Получение всех записей через JDBC");

        String sql = "SELECT " +
                "id, " +
                "registry_export_date, " +
                "entry_number, " +
                "full_name, " +
                "inclusion_reason, " +
                "inclusion_decision_date, " +
                "exclusion_decision_date, " +
                "website_domain, " +
                "agent_type, " +
                "registration_number, " +
                "inn, " +
                "ogrn, " +
                "snils, " +
                "birth_date, " +
                "participants_name, " +
                "address, " +
                "publication_date, " +
                "special_account_number, " +
                "authorized_bank_name, " +
                "bank_bic, " +
                "correspondent_account, " +
                "account_opening_date, " +
                "account_agreement_date " +
                "FROM foreign_agents " +
                "ORDER BY id";

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            ForeignAgent agent = new ForeignAgent();

            agent.setId(rs.getLong("id"));

            // Таймстампы
            Timestamp registryExportDate = rs.getTimestamp("registry_export_date");
            agent.setRegistryExportDate(registryExportDate != null ?
                    registryExportDate.toLocalDateTime() : null);

            // Строки
            agent.setEntryNumber(rs.getString("entry_number"));
            agent.setFullName(rs.getString("full_name"));
            agent.setInclusionReason(rs.getString("inclusion_reason"));
            agent.setWebsiteDomain(rs.getString("website_domain"));
            agent.setAgentType(rs.getString("agent_type"));
            agent.setRegistrationNumber(rs.getString("registration_number"));
            agent.setInn(rs.getString("inn"));
            agent.setOgrn(rs.getString("ogrn"));
            agent.setSnils(rs.getString("snils"));
            agent.setParticipantsName(rs.getString("participants_name"));
            agent.setAddress(rs.getString("address"));
            agent.setSpecialAccountNumber(rs.getString("special_account_number"));
            agent.setAuthorizedBankName(rs.getString("authorized_bank_name"));
            agent.setBankBic(rs.getString("bank_bic"));
            agent.setCorrespondentAccount(rs.getString("correspondent_account"));

            // Даты
            agent.setInclusionDecisionDate(getLocalDate(rs, "inclusion_decision_date"));
            agent.setExclusionDecisionDate(getLocalDate(rs, "exclusion_decision_date"));
            agent.setBirthDate(getLocalDate(rs, "birth_date"));
            agent.setPublicationDate(getLocalDate(rs, "publication_date"));
            agent.setAccountOpeningDate(getLocalDate(rs, "account_opening_date"));
            agent.setAccountAgreementDate(getLocalDate(rs, "account_agreement_date"));

            return agent;
        });
    }

    /**
     * Вспомогательный метод для безопасного получения LocalDate
     */
    private LocalDate getLocalDate(ResultSet rs, String columnName) throws SQLException {
        Date date = rs.getDate(columnName);
        return date != null ? date.toLocalDate() : null;
    }

    /**
     * Тестовое применение хранимой процедуры
     */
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

    @Override
    public void updateAgentsInBatch(List<ForeignAgent> agentsToUpdate) {
        if (agentsToUpdate.isEmpty()) return;

        String sql = "UPDATE foreign_agents SET " +
                "registry_export_date = ?, entry_number = ?, full_name = ?, " +
                "inclusion_reason = ?, inclusion_decision_date = ?, exclusion_decision_date = ?, " +
                "website_domain = ?, agent_type = ?, registration_number = ?, inn = ?, " +
                "ogrn = ?, snils = ?, birth_date = ?, participants_name = ?, address = ?, " +
                "publication_date = ?, special_account_number = ?, authorized_bank_name = ?, " +
                "bank_bic = ?, correspondent_account = ?, account_opening_date = ?, " +
                "account_agreement_date = ? WHERE id = ?";

        int batchSize = 300;
        int totalProcessed = 0;

        for (int i = 0; i < agentsToUpdate.size(); i += batchSize) {
            List<ForeignAgent> batch = agentsToUpdate.subList(i,
                    Math.min(i + batchSize, agentsToUpdate.size()));

            jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
                @Override
                public void setValues(PreparedStatement ps, int j) throws SQLException {
                    ForeignAgent agent = batch.get(j);

                    ps.setTimestamp(1, agent.getRegistryExportDate() != null ?
                            Timestamp.valueOf(agent.getRegistryExportDate()) : null);
                    ps.setString(2, agent.getEntryNumber());
                    ps.setString(3, agent.getFullName());
                    ps.setString(4, agent.getInclusionReason());
                    ps.setDate(5, agent.getInclusionDecisionDate() != null ?
                            Date.valueOf(agent.getInclusionDecisionDate()) : null);
                    ps.setDate(6, agent.getExclusionDecisionDate() != null ?
                            Date.valueOf(agent.getExclusionDecisionDate()) : null);
                    ps.setString(7, agent.getWebsiteDomain());
                    ps.setString(8, agent.getAgentType());
                    ps.setString(9, agent.getRegistrationNumber());
                    ps.setString(10, agent.getInn());
                    ps.setString(11, agent.getOgrn());
                    ps.setString(12, agent.getSnils());
                    ps.setDate(13, agent.getBirthDate() != null ?
                            Date.valueOf(agent.getBirthDate()) : null);
                    ps.setString(14, agent.getParticipantsName());
                    ps.setString(15, agent.getAddress());
                    ps.setDate(16, agent.getPublicationDate() != null ?
                            Date.valueOf(agent.getPublicationDate()) : null);
                    ps.setString(17, agent.getSpecialAccountNumber());
                    ps.setString(18, agent.getAuthorizedBankName());
                    ps.setString(19, agent.getBankBic());
                    ps.setString(20, agent.getCorrespondentAccount());
                    ps.setDate(21, agent.getAccountOpeningDate() != null ?
                            Date.valueOf(agent.getAccountOpeningDate()) : null);
                    ps.setDate(22, agent.getAccountAgreementDate() != null ?
                            Date.valueOf(agent.getAccountAgreementDate()) : null);
                    ps.setLong(23, agent.getId());
                }

                @Override
                public int getBatchSize() {
                    return batch.size();
                }
            });

            totalProcessed += batch.size();
            log.debug("Обработано {}/{} записей", totalProcessed, agentsToUpdate.size());
        }

        log.info("Batch update завершен. Обновлено {} записей", totalProcessed);
    }

    /**
     * Удалить список агентов
     */
    @Transactional
    public void deleteAll(List<ForeignAgent> agents) {
        if (agents.isEmpty()) return;

        List<Long> ids = agents.stream()
                .map(ForeignAgent::getId)
                .filter(Objects::nonNull)
                .toList();

        if (ids.isEmpty()) return;

        String placeholders = ids.stream()
                .map(id -> "?")
                .collect(Collectors.joining(","));

        String sql = "DELETE FROM foreign_agents WHERE id IN (" + placeholders + ")";

        int deletedCount = jdbcTemplate.update(sql, ids.toArray());
        log.info("Удалено записей: {}", deletedCount);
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