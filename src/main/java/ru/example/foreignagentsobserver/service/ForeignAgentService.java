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
import ru.example.foreignagentsobserver.model.ForeignAgent;
import ru.example.foreignagentsobserver.repository.ForeignAgentRepository;

import java.io.File;
import java.io.FileInputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ForeignAgentService {

    private final ForeignAgentRepository foreignAgentRepository;

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");


    @Transactional
    public void processExcel(File excelFile) throws Exception {
        log.info("Начало парсинга Excel файла: {}", excelFile.getName());

        List<ForeignAgent> excelAgents = parseExcelFile(excelFile);
        log.info("Распаршено записей из Excel: {}", excelAgents.size());

        // Получаем все существующие записи из БД
        List<ForeignAgent> existingAgents = foreignAgentRepository.findAll();
        log.info("Найдено записей в базе данных: {}", existingAgents.size());

        // Создаем множество уникальных идентификаторов из БД для быстрого поиска
        Set<String> existingUniqueKeys = existingAgents.stream()
                .map(this::getUniqueKey)
                .collect(Collectors.toSet());

        List<ForeignAgent> agentsToInsert = new ArrayList<>();
        int skippedCount = 0;

        // Сравниваем каждую запись из Excel
        for (ForeignAgent excelAgent : excelAgents) {
            String uniqueKey = getUniqueKey(excelAgent);

            if (!existingUniqueKeys.contains(uniqueKey)) {
                agentsToInsert.add(excelAgent);
            } else {
                skippedCount++;
                log.debug("Запись уже существует, пропускаем: {}", uniqueKey);
            }
        }

        // Вставляем только новые записи
        if (!agentsToInsert.isEmpty()) {
            foreignAgentRepository.saveAllProcedure(agentsToInsert);
            log.info("Сохранено новых записей: {} из {}", agentsToInsert.size(), excelAgents.size());
        } else {
            log.info("Нет новых записей для сохранения");
        }

        log.info("Пропущено существующих записей: {}", skippedCount);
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
}