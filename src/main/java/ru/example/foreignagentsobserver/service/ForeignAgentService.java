package ru.example.foreignagentsobserver.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.example.foreignagentsobserver.model.SyncData;
import ru.example.foreignagentsobserver.model.ForeignAgent;
import ru.example.foreignagentsobserver.repository.ForeignAgentJdbcRepository;

import java.io.File;
import java.io.FileInputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ForeignAgentService {

    private final ForeignAgentJdbcRepository foreignAgentJdbcRepository;

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");


    @Transactional
    public SyncData processExcel(File excelFile) throws Exception {
        log.info("Начало парсинга Excel файла: {}", excelFile.getName());

        List<ForeignAgent> excelAgents = parseExcelFile(excelFile);
        log.info("Распаршено записей из Excel: {}", excelAgents.size());

        List<ForeignAgent> existingAgents = foreignAgentJdbcRepository.findAll();
        log.info("Найдено записей в базе данных: {}", existingAgents.size());

        Map<String, ForeignAgent> existingAgentsMap = existingAgents.stream()
                .collect(Collectors.toMap(
                        this::getUniqueKey,
                        agent -> agent,
                        (agent1, agent2) -> agent1
                ));

        Set<String> excelUniqueKeys = excelAgents.stream()
                .map(this::getUniqueKey)
                .collect(Collectors.toSet());

        List<ForeignAgent> agentsToInsert = new ArrayList<>();
        List<ForeignAgent> agentsToUpdate = new ArrayList<>();
        List<ForeignAgent> agentsToDelete = new ArrayList<>();
        int skippedIdenticalCount = 0; // Счетчик идентичных записей

        // Сравнение данных Excel и БД
        for (ForeignAgent excelAgent : excelAgents) {
            String uniqueKey = getUniqueKey(excelAgent);
            ForeignAgent existingAgent = existingAgentsMap.get(uniqueKey);

            if (existingAgent == null) {
                agentsToInsert.add(excelAgent); // Новая запись
            } else {
                // Запись уже существует - проверяем изменения
                if (hasDataChanged(excelAgent, existingAgent)) {
                    // Данные изменились - обновляем
                    updateAgentData(existingAgent, excelAgent);
                    agentsToUpdate.add(existingAgent);
                    log.debug("Данные изменились, обновляем: {}", uniqueKey);
                } else {
                    // Данные идентичны - пропускаем
                    skippedIdenticalCount++;
                }
            }
        }

        // Находим записи для удаления
        for (ForeignAgent existingAgent : existingAgents) {
            String uniqueKey = getUniqueKey(existingAgent);
            if (!excelUniqueKeys.contains(uniqueKey)) {
                agentsToDelete.add(existingAgent);
            }
        }

        // Выполняем операции в БД
        if (!agentsToDelete.isEmpty()) {
            foreignAgentJdbcRepository.deleteAll(agentsToDelete);
            log.info("Удалено записей, отсутствующих в Excel: {}", agentsToDelete.size());
        }

        if (!agentsToUpdate.isEmpty()) {
            foreignAgentJdbcRepository.updateAgentsInBatch(agentsToUpdate);
            log.info("Обновлено записей: {}", agentsToUpdate.size());
        }

        if (!agentsToInsert.isEmpty()) {
            foreignAgentJdbcRepository.saveAllProcedure(agentsToInsert);
            log.info("Сохранено новых записей: {}", agentsToInsert.size());
        }

        log.info("Пропущено идентичных записей: {}", skippedIdenticalCount);

        // Подготавливаем данные для синхронизации
        SyncData syncData = new SyncData(agentsToInsert,
                                         agentsToUpdate,
                                         agentsToDelete,
                                         LocalDateTime.now().format(DATE_TIME_FORMATTER),
                                         "foreign-agents-observer");

        log.info("Подготовлены данные для синхронизации: +{} новых, ~{} обновлено, -{} удалено, ={} пропущено",
                agentsToInsert.size(), agentsToUpdate.size(), agentsToDelete.size(), skippedIdenticalCount);

        return syncData;
    }

    private List<ForeignAgent> parseExcelFile(File excelFile) throws Exception {
        List<ForeignAgent> agents = new ArrayList<>();

        try (FileInputStream fis = new FileInputStream(excelFile);
             Workbook workbook = WorkbookFactory.create(fis)) {

            Sheet sheet = workbook.getSheetAt(0);

            Row row2 = sheet.getRow(1);
            LocalDateTime exportDate = parseDateTime(getCellValue(row2, 0));
            log.info("Дата экспорта реестра: {}", exportDate);

            for (int rowIndex = 4; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null) continue;

                ForeignAgent agent = parseRow(row, exportDate);
                if (agent.getFullName() != null && !agent.getFullName().trim().isEmpty()) {
                    agents.add(agent);
                }
            }
        }

        return agents;
    }

    private ForeignAgent parseRow(Row row, LocalDateTime exportDate) {
        ForeignAgent agent = new ForeignAgent();
        agent.setRegistryExportDate(exportDate);

        // Столбец A: № п/п - идентификатор записи
        String entryNumber = getCellValue(row, 0);
        if (entryNumber == null || entryNumber.trim().isEmpty()) {
            log.warn("Пропущена строка {}: отсутствует № п/п", row.getRowNum() + 1);
            return null;
        }
        agent.setEntryNumber(entryNumber.trim());

        String fullName = getCellValue(row, 1);
        if (fullName == null || fullName.trim().isEmpty()) {
            log.warn("Пропущена строка {} (№ п/п: {}): отсутствует ФИО/наименование",
                    row.getRowNum() + 1, entryNumber);
            return null;
        }
        agent.setFullName(fullName.trim());

        agent.setInclusionReason(getCellValue(row, 2));
        agent.setInclusionDecisionDate(parseDate(getCellValue(row, 3)));
        agent.setExclusionDecisionDate(parseDate(getCellValue(row, 4)));
        agent.setWebsiteDomain(getCellValue(row, 5));
        agent.setAgentType(getCellValue(row, 6));
        agent.setRegistrationNumber(getCellValue(row, 7));
        agent.setInn(getCellValue(row, 8));
        agent.setOgrn(getCellValue(row, 9));
        agent.setSnils(getCellValue(row, 10));
        agent.setBirthDate(parseDate(getCellValue(row, 11)));
        agent.setParticipantsName(getCellValue(row, 12));
        agent.setAddress(getCellValue(row, 13));
        agent.setPublicationDate(parseDate(getCellValue(row, 14)));
        agent.setSpecialAccountNumber(getCellValue(row, 15));
        agent.setAuthorizedBankName(getCellValue(row, 16));
        agent.setBankBic(getCellValue(row, 17));
        agent.setCorrespondentAccount(getCellValue(row, 18));
        agent.setAccountOpeningDate(parseDate(getCellValue(row, 19)));
        agent.setAccountAgreementDate(parseDate(getCellValue(row, 20)));

        if (log.isDebugEnabled()) {
            log.debug("Распарсен агент: '{}' (ИНН: {}, строка: {})",
                    agent.getFullName(),
                    agent.getInn() != null ? agent.getInn() : "<нет>",
                    row.getRowNum() + 1);
        }

        return agent;
    }

    private String getCellValue(Row row, int cellIndex) {
        if (row == null) return null;

        Cell cell = row.getCell(cellIndex);
        if (cell == null) return null;

        try {
            switch (cell.getCellType()) {
                case STRING:
                    String stringValue = cell.getStringCellValue();
                    return stringValue != null ? stringValue.trim() : "";

                case NUMERIC:
                    if (DateUtil.isCellDateFormatted(cell)) {
                        LocalDate date = cell.getLocalDateTimeCellValue().toLocalDate();
                        return date.format(DATE_FORMATTER);
                    }

                    double numValue = cell.getNumericCellValue();
                    if (numValue == (long) numValue) {
                        long longValue = (long) numValue;
                        // Для ИНН/ОГРН
                        if (longValue > 0 && longValue < 10_000_000_000_000L) {
                            return String.valueOf(longValue);
                        }
                    }
                    return String.valueOf(numValue);

                case BOOLEAN:
                    return String.valueOf(cell.getBooleanCellValue());

                case FORMULA:
                    try {
                        if (DateUtil.isCellDateFormatted(cell)) {
                            LocalDate date = cell.getLocalDateTimeCellValue().toLocalDate();
                            return date.format(DATE_FORMATTER);
                        }

                        return switch (cell.getCachedFormulaResultType()) {
                            case STRING -> {
                                String formulaString = cell.getStringCellValue();
                                yield formulaString != null ? formulaString.trim() : "";
                            }
                            case NUMERIC -> String.valueOf(cell.getNumericCellValue());
                            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
                            default -> "";
                        };
                    } catch (Exception e) {
                        log.warn("Ошибка чтения формулы в строке {} столбец {}",
                                row.getRowNum() + 1, cellIndex + 1);
                        return "";
                    }

                case ERROR:
                    log.warn("Ячейка с ошибкой в строке {} столбец {}",
                            row.getRowNum() + 1, cellIndex + 1);
                    return "";
                case BLANK:
                default:
                    return "";
            }
        } catch (Exception e) {
            log.warn("Ошибка чтения ячейки в строке {} столбец {}: {}",
                    row.getRowNum() + 1, cellIndex + 1, e.getMessage());
            return "";
        }
    }

    private LocalDate parseDate(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return null;
        }

        String trimmed = dateStr.trim();

        try {
            return LocalDate.parse(trimmed, DATE_FORMATTER);
        } catch (Exception e) {
            try {
                double excelDateValue = Double.parseDouble(trimmed);
                LocalDate baseDate = LocalDate.of(1899, 12, 30);
                return baseDate.plusDays((long) excelDateValue);
            } catch (NumberFormatException nfe) {
                log.debug("Не удалось распарсить дату: '{}'", trimmed);
                return null;
            }
        }
    }

    private LocalDateTime parseDateTime(String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.trim().isEmpty()) {
            return null;
        }

        String trimmed = dateTimeStr.trim();

        try {
            if (trimmed.contains(" ")) {
                return LocalDateTime.parse(trimmed, DATE_TIME_FORMATTER);
            }
            LocalDate date = parseDate(trimmed);
            return date != null ? date.atStartOfDay() : null;
        } catch (Exception e) {
            log.warn("Не удалось распарсить дату/время: {}", trimmed);
            return null;
        }
    }

    /**
     * Метод для создания уникального ключа записи ForeignAgent
     * Используем entryNumber (№ п/п) как уникальный идентификатор записи в реестре
     */
    private String getUniqueKey(ForeignAgent agent) {
        if (agent == null) return null;

        // Используем entryNumber как уникальный ключ
        // Даже у одной организации могут быть разные записи в реестре
        if (agent.getEntryNumber() != null && !agent.getEntryNumber().trim().isEmpty()) {
            String key = normalizeString(agent.getEntryNumber());

            if (log.isTraceEnabled()) {
                log.trace("Создан ключ для {}: entryNumber={}", agent.getFullName(), key);
            }

            return key;
        }
        log.warn("У агента отсутствует entryNumber: {}", agent.getFullName());
        return "";
    }

    private String normalizeString(String str) {
        if (str == null) return "";
        return str.trim();
    }

    /**
     * Проверяет, изменились ли данные агента
     */
    private boolean hasDataChanged(ForeignAgent newAgent, ForeignAgent existingAgent) {
        boolean changed = !normalizedEquals(newAgent.getFullName(), existingAgent.getFullName()) ||
                !normalizedEquals(newAgent.getInn(), existingAgent.getInn()) ||
                !normalizedEquals(newAgent.getOgrn(), existingAgent.getOgrn()) ||
                !normalizedEquals(newAgent.getSnils(), existingAgent.getSnils()) ||
                !normalizedEquals(newAgent.getInclusionReason(), existingAgent.getInclusionReason()) ||
                !Objects.equals(newAgent.getInclusionDecisionDate(), existingAgent.getInclusionDecisionDate()) ||
                !Objects.equals(newAgent.getExclusionDecisionDate(), existingAgent.getExclusionDecisionDate()) ||
                !normalizedEquals(newAgent.getWebsiteDomain(), existingAgent.getWebsiteDomain()) ||
                !normalizedEquals(newAgent.getAgentType(), existingAgent.getAgentType()) ||
                !normalizedEquals(newAgent.getRegistrationNumber(), existingAgent.getRegistrationNumber()) ||
                !Objects.equals(newAgent.getBirthDate(), existingAgent.getBirthDate()) ||
                !normalizedEquals(newAgent.getParticipantsName(), existingAgent.getParticipantsName()) ||
                !normalizedEquals(newAgent.getAddress(), existingAgent.getAddress()) ||
                !Objects.equals(newAgent.getPublicationDate(), existingAgent.getPublicationDate()) ||
                !normalizedEquals(newAgent.getSpecialAccountNumber(), existingAgent.getSpecialAccountNumber()) ||
                !normalizedEquals(newAgent.getAuthorizedBankName(), existingAgent.getAuthorizedBankName()) ||
                !normalizedEquals(newAgent.getBankBic(), existingAgent.getBankBic()) ||
                !normalizedEquals(newAgent.getCorrespondentAccount(), existingAgent.getCorrespondentAccount()) ||
                !Objects.equals(newAgent.getAccountOpeningDate(), existingAgent.getAccountOpeningDate()) ||
                !Objects.equals(newAgent.getAccountAgreementDate(), existingAgent.getAccountAgreementDate());

        if (changed) {
            log.info("Запись ИЗМЕНИЛАСЬ: {} (entryNumber={}, ID={})",
                    existingAgent.getFullName(),
                    existingAgent.getEntryNumber(),
                    existingAgent.getId());

            log.info("Агент из Excel (entryNumber={}): {}",
                    newAgent.getEntryNumber(), newAgent);
            log.info("Агент из БД (entryNumber={}): {}",
                    existingAgent.getEntryNumber(), existingAgent);

            logChangedFields(newAgent, existingAgent);
        }

        return changed;
    }

    /**
     * Логирует конкретные изменения полей для отладки
     */
    private void logChangedFields(ForeignAgent newAgent, ForeignAgent existingAgent) {
        List<String> changedFields = new ArrayList<>();

        if (!Objects.equals(newAgent.getFullName(), existingAgent.getFullName()))
            changedFields.add("FullName");
        if (!Objects.equals(newAgent.getInn(), existingAgent.getInn()))
            changedFields.add("INN");
        if (!Objects.equals(newAgent.getOgrn(), existingAgent.getOgrn()))
            changedFields.add("OGRN");
        if (!Objects.equals(newAgent.getSnils(), existingAgent.getSnils()))
            changedFields.add("SNILS");
        if (!Objects.equals(newAgent.getInclusionReason(), existingAgent.getInclusionReason()))
            changedFields.add("InclusionReason");
        if (!Objects.equals(newAgent.getInclusionDecisionDate(), existingAgent.getInclusionDecisionDate()))
            changedFields.add("InclusionDecisionDate");
        if (!Objects.equals(newAgent.getExclusionDecisionDate(), existingAgent.getExclusionDecisionDate()))
            changedFields.add("ExclusionDecisionDate");
        if (!Objects.equals(newAgent.getWebsiteDomain(), existingAgent.getWebsiteDomain()))
            changedFields.add("WebsiteDomain");
        if (!Objects.equals(newAgent.getAgentType(), existingAgent.getAgentType()))
            changedFields.add("AgentType");
        if (!Objects.equals(newAgent.getRegistrationNumber(), existingAgent.getRegistrationNumber()))
            changedFields.add("RegistrationNumber");
        if (!Objects.equals(newAgent.getBirthDate(), existingAgent.getBirthDate()))
            changedFields.add("BirthDate");
        if (!Objects.equals(newAgent.getParticipantsName(), existingAgent.getParticipantsName()))
            changedFields.add("ParticipantsName");
        if (!Objects.equals(newAgent.getAddress(), existingAgent.getAddress()))
            changedFields.add("Address");
        if (!Objects.equals(newAgent.getPublicationDate(), existingAgent.getPublicationDate()))
            changedFields.add("PublicationDate");
        if (!Objects.equals(newAgent.getSpecialAccountNumber(), existingAgent.getSpecialAccountNumber()))
            changedFields.add("SpecialAccountNumber");
        if (!Objects.equals(newAgent.getAuthorizedBankName(), existingAgent.getAuthorizedBankName()))
            changedFields.add("AuthorizedBankName");
        if (!Objects.equals(newAgent.getBankBic(), existingAgent.getBankBic()))
            changedFields.add("BankBic");
        if (!Objects.equals(newAgent.getCorrespondentAccount(), existingAgent.getCorrespondentAccount()))
            changedFields.add("CorrespondentAccount");
        if (!Objects.equals(newAgent.getAccountOpeningDate(), existingAgent.getAccountOpeningDate()))
            changedFields.add("AccountOpeningDate");
        if (!Objects.equals(newAgent.getAccountAgreementDate(), existingAgent.getAccountAgreementDate()))
            changedFields.add("AccountAgreementDate");

        if (!changedFields.isEmpty()) {
            log.info("Измененные поля: {}", String.join(", ", changedFields));
        }
    }

    /**
     * Сравнение строк с нормализацией: NULL, пустая строка и строка из пробелов считаются равными
     */
    private boolean normalizedEquals(String str1, String str2) {
        // Нормализуем обе строки
        String norm1 = normalizeForComparison(str1);
        String norm2 = normalizeForComparison(str2);

        // Сравниваем нормализованные значения
        return Objects.equals(norm1, norm2);
    }

    /**
     * Нормализация для сравнения: приводим NULL, пустые строки и пробелы к единому виду
     */
    private String normalizeForComparison(String str) {
        if (str == null) return "";

        String trimmed = str.trim();

        // Если после trim строка пустая - возвращаем пустую строку
        if (trimmed.isEmpty()) return "";

        return trimmed;
    }

    /**
     * Обновляет данные существующего агента новыми значениями
     * Изменяет только те поля, которые действительно изменились
     */
    private void updateAgentData(ForeignAgent existingAgent, ForeignAgent newAgent) {
        boolean hasChanges = false;

        // Проверяем и обновляем только изменившиеся поля
        if (!stringsEqual(existingAgent.getFullName(), newAgent.getFullName())) {
            existingAgent.setFullName(newAgent.getFullName());
            hasChanges = true;
        }

        if (!stringsEqual(existingAgent.getInn(), newAgent.getInn())) {
            existingAgent.setInn(newAgent.getInn());
            hasChanges = true;
        }

        if (!stringsEqual(existingAgent.getOgrn(), newAgent.getOgrn())) {
            existingAgent.setOgrn(newAgent.getOgrn());
            hasChanges = true;
        }

        if (!stringsEqual(existingAgent.getSnils(), newAgent.getSnils())) {
            existingAgent.setSnils(newAgent.getSnils());
            hasChanges = true;
        }

        if (!stringsEqual(existingAgent.getInclusionReason(), newAgent.getInclusionReason())) {
            existingAgent.setInclusionReason(newAgent.getInclusionReason());
            hasChanges = true;
        }

        if (!datesEqual(existingAgent.getInclusionDecisionDate(), newAgent.getInclusionDecisionDate())) {
            existingAgent.setInclusionDecisionDate(newAgent.getInclusionDecisionDate());
            hasChanges = true;
        }

        if (!datesEqual(existingAgent.getExclusionDecisionDate(), newAgent.getExclusionDecisionDate())) {
            existingAgent.setExclusionDecisionDate(newAgent.getExclusionDecisionDate());
            hasChanges = true;
        }

        if (!stringsEqual(existingAgent.getWebsiteDomain(), newAgent.getWebsiteDomain())) {
            existingAgent.setWebsiteDomain(newAgent.getWebsiteDomain());
            hasChanges = true;
        }

        if (!stringsEqual(existingAgent.getAgentType(), newAgent.getAgentType())) {
            existingAgent.setAgentType(newAgent.getAgentType());
            hasChanges = true;
        }

        if (!stringsEqual(existingAgent.getRegistrationNumber(), newAgent.getRegistrationNumber())) {
            existingAgent.setRegistrationNumber(newAgent.getRegistrationNumber());
            hasChanges = true;
        }

        if (!datesEqual(existingAgent.getBirthDate(), newAgent.getBirthDate())) {
            existingAgent.setBirthDate(newAgent.getBirthDate());
            hasChanges = true;
        }

        if (!stringsEqual(existingAgent.getParticipantsName(), newAgent.getParticipantsName())) {
            existingAgent.setParticipantsName(newAgent.getParticipantsName());
            hasChanges = true;
        }

        if (!stringsEqual(existingAgent.getAddress(), newAgent.getAddress())) {
            existingAgent.setAddress(newAgent.getAddress());
            hasChanges = true;
        }

        if (!datesEqual(existingAgent.getPublicationDate(), newAgent.getPublicationDate())) {
            existingAgent.setPublicationDate(newAgent.getPublicationDate());
            hasChanges = true;
        }

        if (!stringsEqual(existingAgent.getSpecialAccountNumber(), newAgent.getSpecialAccountNumber())) {
            existingAgent.setSpecialAccountNumber(newAgent.getSpecialAccountNumber());
            hasChanges = true;
        }

        if (!stringsEqual(existingAgent.getAuthorizedBankName(), newAgent.getAuthorizedBankName())) {
            existingAgent.setAuthorizedBankName(newAgent.getAuthorizedBankName());
            hasChanges = true;
        }

        if (!stringsEqual(existingAgent.getBankBic(), newAgent.getBankBic())) {
            existingAgent.setBankBic(newAgent.getBankBic());
            hasChanges = true;
        }

        if (!stringsEqual(existingAgent.getCorrespondentAccount(), newAgent.getCorrespondentAccount())) {
            existingAgent.setCorrespondentAccount(newAgent.getCorrespondentAccount());
            hasChanges = true;
        }

        if (!datesEqual(existingAgent.getAccountOpeningDate(), newAgent.getAccountOpeningDate())) {
            existingAgent.setAccountOpeningDate(newAgent.getAccountOpeningDate());
            hasChanges = true;
        }

        if (!datesEqual(existingAgent.getAccountAgreementDate(), newAgent.getAccountAgreementDate())) {
            existingAgent.setAccountAgreementDate(newAgent.getAccountAgreementDate());
            hasChanges = true;
        }

        if (hasChanges) {
            log.debug("Обновлены данные для агента: {} (ID: {})",
                    existingAgent.getFullName(), existingAgent.getId());
        } else {
            log.debug("Данные не изменились для агента: {} (ID: {})",
                    existingAgent.getFullName(), existingAgent.getId());
        }
    }

    /**
     * Сравнивает две строки с учетом null, пустых строк и пробелов
     */
    private boolean stringsEqual(String str1, String str2) {
        // Нормализуем обе строки
        String norm1 = normalizeForComparison(str1);
        String norm2 = normalizeForComparison(str2);

        // Сравниваем нормализованные значения
        return Objects.equals(norm1, norm2);
    }

    /**
     * Сравнивает две даты LocalDate с учетом null
     */
    private boolean datesEqual(LocalDate date1, LocalDate date2) {
        if (date1 == null && date2 == null) {
            return true;
        }
        if (date1 == null || date2 == null) {
            return false;
        }
        return date1.equals(date2);
    }
}