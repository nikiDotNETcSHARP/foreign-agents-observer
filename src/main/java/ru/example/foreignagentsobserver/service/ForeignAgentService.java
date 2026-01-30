package ru.example.foreignagentsobserver.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.example.foreignagentsobserver.dto.SyncData;
import ru.example.foreignagentsobserver.model.ForeignAgent;
import ru.example.foreignagentsobserver.repository.ForeignAgentRepository;
import ru.example.foreignagentsobserver.repository.sync.SyncRepository;

import java.io.File;
import java.io.FileInputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ForeignAgentService {

    private final ForeignAgentRepository foreignAgentRepository;
    private final SyncRepository syncRepository;

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");


    @Transactional
    public SyncData processExcel(File excelFile) throws Exception {
        log.info("Начало парсинга Excel файла: {}", excelFile.getName());

        List<ForeignAgent> excelAgents = parseExcelFile(excelFile);
        log.info("Распаршено записей из Excel: {}", excelAgents.size());

        List<ForeignAgent> existingAgents = foreignAgentRepository.findAll();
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

        // Обрабатываем записи из Excel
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
                    log.debug("Данные идентичны, пропускаем: {}", uniqueKey);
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
            foreignAgentRepository.deleteAll(agentsToDelete);
            log.info("Удалено записей, отсутствующих в Excel: {}", agentsToDelete.size());
        }

        if (!agentsToUpdate.isEmpty()) {
            foreignAgentRepository.saveAll(agentsToUpdate);
            log.info("Обновлено записей: {}", agentsToUpdate.size());
        }

        if (!agentsToInsert.isEmpty()) {
            foreignAgentRepository.saveAll(agentsToInsert);
            log.info("Сохранено новых записей: {}", agentsToInsert.size());
        }

        log.info("Пропущено идентичных записей: {}", skippedIdenticalCount);

        // Подготавливаем данные для синхронизации
        SyncData syncData = syncRepository.prepareSyncData(agentsToInsert, agentsToUpdate, agentsToDelete);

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

        // Столбец A: № п/п
        agent.setEntryNumber(getCellValue(row, 0));

        // Столбец B: Полное наименование/ФИО
        agent.setFullName(getCellValue(row, 1));

        // Столбец C: Основания для включения
        agent.setInclusionReason(getCellValue(row, 2));

        // Столбец D: Дата решения о включении
        agent.setInclusionDecisionDate(parseDate(getCellValue(row, 3)));

        // Столбец E: Дата решения об исключении
        agent.setExclusionDecisionDate(parseDate(getCellValue(row, 4)));

        // Столбец F: Доменное имя
        agent.setWebsiteDomain(getCellValue(row, 5));

        // Столбец G: Тип иностранного агента
        agent.setAgentType(getCellValue(row, 6));

        // Столбец H: Регистрационный номер
        agent.setRegistrationNumber(getCellValue(row, 7));

        // Столбец I: ИНН
        agent.setInn(getCellValue(row, 8));

        // Столбец J: ОГРН
        agent.setOgrn(getCellValue(row, 9));

        // Столбец K: СНИЛС
        agent.setSnils(getCellValue(row, 10));

        // Столбец L: Дата рождения
        agent.setBirthDate(parseDate(getCellValue(row, 11)));

        // Столбец M: Участники
        agent.setParticipantsName(getCellValue(row, 12));

        // Столбец N: Адрес
        agent.setAddress(getCellValue(row, 13));

        // Столбец O: Дата опубликования решения
        agent.setPublicationDate(parseDate(getCellValue(row, 14)));

        // Столбец P: Номер специального счета
        agent.setSpecialAccountNumber(getCellValue(row, 15));

        // Столбец Q+R: Наименование и местонахождение банка
        agent.setAuthorizedBankName(getCellValue(row, 16));

        // Столбец S: БИК банка
        agent.setBankBic(getCellValue(row, 17));

        // Столбец T: Корреспондентский счет
        agent.setCorrespondentAccount(getCellValue(row, 18));

        // Столбец U: Дата открытия счета
        agent.setAccountOpeningDate(parseDate(getCellValue(row, 19)));

        // Столбец V: Дата договора счета
        agent.setAccountAgreementDate(parseDate(getCellValue(row, 20)));

        log.debug("Распарсен агент: {} (ИНН: {})", agent.getFullName(), agent.getInn());

        return agent;
    }

    private String getCellValue(Row row, int cellIndex) {
        if (row == null) return null;

        Cell cell = row.getCell(cellIndex);
        if (cell == null) return null;

        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    yield cell.getLocalDateTimeCellValue().toLocalDate().toString();
                }
                double numValue = cell.getNumericCellValue();
                if (numValue == (long) numValue) {
                    yield String.valueOf((long) numValue);
                }
                yield String.valueOf(numValue);
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> {
                switch (cell.getCachedFormulaResultType()) {
                    case STRING:
                        yield cell.getStringCellValue();
                    case NUMERIC:
                        yield String.valueOf(cell.getNumericCellValue());
                    case BOOLEAN:
                        yield String.valueOf(cell.getBooleanCellValue());
                    default:
                        yield null;
                }
            }
            default -> null;
        };
    }

    private LocalDate parseDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(dateStr, DATE_FORMATTER);
        } catch (Exception e) {
            try {
                return LocalDate.parse(dateStr);
            } catch (Exception ex) {
                log.warn("Не удалось распарсить дату: {}", dateStr);
                return null;
            }
        }
    }

    private LocalDateTime parseDateTime(String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.isBlank()) {
            return null;
        }

        try {
            if (dateTimeStr.contains(" ")) {
                return LocalDateTime.parse(dateTimeStr, DATE_TIME_FORMATTER);
            } else if (dateTimeStr.contains("-")) {
                return LocalDate.parse(dateTimeStr).atStartOfDay();
            } else {
                return LocalDate.parse(dateTimeStr, DATE_FORMATTER).atStartOfDay();
            }
        } catch (Exception e) {
            log.warn("Не удалось распарсить дату/время: {} ({})", dateTimeStr, e.getMessage());
            return null;
        }
    }

    /**
     * Метод для создания уникального ключа записи ForeignAgent
     * Используем комбинацию наиболее стабильных полей для идентификации уникальности
     */
    private String getUniqueKey(ForeignAgent agent) {
        StringBuilder keyBuilder = new StringBuilder();

        if (agent.getFullName() != null) {
            keyBuilder.append(agent.getFullName().trim().toLowerCase());
        }
        keyBuilder.append("|");

        if (agent.getInn() != null) {
            keyBuilder.append(agent.getInn().trim());
        }
        keyBuilder.append("|");

        if (agent.getInclusionDecisionDate() != null) {
            keyBuilder.append(agent.getInclusionDecisionDate());
        }
        keyBuilder.append("|");

        if (agent.getOgrn() != null) {
            keyBuilder.append(agent.getOgrn().trim());
        }
        keyBuilder.append("|");

        if (agent.getRegistrationNumber() != null) {
            keyBuilder.append(agent.getRegistrationNumber().trim());
        }

        return keyBuilder.toString();
    }

    /**
     * Проверяет, изменились ли данные агента
     */
    private boolean hasDataChanged(ForeignAgent newAgent, ForeignAgent existingAgent) {
        return !Objects.equals(newAgent.getFullName(), existingAgent.getFullName()) ||
                !Objects.equals(newAgent.getInn(), existingAgent.getInn()) ||
                !Objects.equals(newAgent.getOgrn(), existingAgent.getOgrn()) ||
                !Objects.equals(newAgent.getSnils(), existingAgent.getSnils()) ||
                !Objects.equals(newAgent.getInclusionReason(), existingAgent.getInclusionReason()) ||
                !Objects.equals(newAgent.getInclusionDecisionDate(), existingAgent.getInclusionDecisionDate()) ||
                !Objects.equals(newAgent.getExclusionDecisionDate(), existingAgent.getExclusionDecisionDate()) ||
                !Objects.equals(newAgent.getWebsiteDomain(), existingAgent.getWebsiteDomain()) ||
                !Objects.equals(newAgent.getAgentType(), existingAgent.getAgentType()) ||
                !Objects.equals(newAgent.getRegistrationNumber(), existingAgent.getRegistrationNumber()) ||
                !Objects.equals(newAgent.getBirthDate(), existingAgent.getBirthDate()) ||
                !Objects.equals(newAgent.getParticipantsName(), existingAgent.getParticipantsName()) ||
                !Objects.equals(newAgent.getAddress(), existingAgent.getAddress()) ||
                !Objects.equals(newAgent.getPublicationDate(), existingAgent.getPublicationDate()) ||
                !Objects.equals(newAgent.getSpecialAccountNumber(), existingAgent.getSpecialAccountNumber()) ||
                !Objects.equals(newAgent.getAuthorizedBankName(), existingAgent.getAuthorizedBankName()) ||
                !Objects.equals(newAgent.getBankBic(), existingAgent.getBankBic()) ||
                !Objects.equals(newAgent.getCorrespondentAccount(), existingAgent.getCorrespondentAccount()) ||
                !Objects.equals(newAgent.getAccountOpeningDate(), existingAgent.getAccountOpeningDate()) ||
                !Objects.equals(newAgent.getAccountAgreementDate(), existingAgent.getAccountAgreementDate());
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

        // Служебные поля не обновляем - они остаются как есть
        // existingAgent.setRegistryExportDate(registryExportDate);
        // existingAgent.setEntryNumber(entryNumber);

        if (hasChanges) {
            log.debug("Обновлены данные для агента: {} (ID: {})",
                    existingAgent.getFullName(), existingAgent.getId());
        } else {
            log.debug("Данные не изменились для агента: {} (ID: {})",
                    existingAgent.getFullName(), existingAgent.getId());
        }
    }

    /**
     * Сравнивает две строки с учетом null и trim
     */
    private boolean stringsEqual(String str1, String str2) {
        if (str1 == null && str2 == null) {
            return true;
        }
        if (str1 == null || str2 == null) {
            return false;
        }
        return str1.trim().equals(str2.trim());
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