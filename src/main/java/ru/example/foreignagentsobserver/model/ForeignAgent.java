package ru.example.foreignagentsobserver.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "foreign_agents")
@Getter
@Setter
@EqualsAndHashCode
@ToString
public class ForeignAgent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Служебные данные
    @Column(name = "registry_export_date")
    private LocalDateTime registryExportDate; // 23.01.2026 16:06:00

    @Column(name = "entry_number")
    private String entryNumber; // № п/п (1132)

    // Основные данные
    @Column(name = "full_name", columnDefinition = "CLOB")
    private String fullName; // Полное наименование/ФИО

    // Реестровые данные
    @Column(name = "inclusion_reason", columnDefinition = "CLOB")
    private String inclusionReason; // Основания для включения

    @Column(name = "inclusion_decision_date")
    private LocalDate inclusionDecisionDate; // Дата решения о включении

    @Column(name = "exclusion_decision_date")
    private LocalDate exclusionDecisionDate; // Дата решения об исключении

    @Column(name = "website_domain", columnDefinition = "CLOB")
    private String websiteDomain; // Доменное имя

    @Column(name = "agent_type")
    private String agentType; // Тип иностранного агента

    @Column(name = "registration_number")
    private String registrationNumber; // Регистрационный номер

    // Идентификационные данные
    @Column(name = "inn")
    private String inn; // ИНН

    @Column(name = "ogrn")
    private String ogrn; // ОГРН

    @Column(name = "snils")
    private String snils; // СНИЛС

    @Column(name = "birth_date")
    private LocalDate birthDate; // Дата рождения

    // Участники
    @Column(name = "participants_name", columnDefinition = "CLOB")
    private String participantsName; // Участники организации

    // Адресные данные
    @Column(name = "address", columnDefinition = "CLOB")
    private String address; // Адрес (место нахождения)

    // Данные о публикации
    @Column(name = "publication_date")
    private LocalDate publicationDate; // Дата опубликования решения

    // Банковские реквизиты
    @Column(name = "special_account_number")
    private String specialAccountNumber; // Номер специального счета

    @Column(name = "authorized_bank_name")
    private String authorizedBankName; // Наименование и местонахождение банка

    @Column(name = "bank_bic")
    private String bankBic; // БИК банка

    @Column(name = "correspondent_account")
    private String correspondentAccount; // Корр. счет банка

    @Column(name = "account_opening_date")
    private LocalDate accountOpeningDate; // Дата открытия счета

    @Column(name = "account_agreement_date")
    private LocalDate accountAgreementDate; // Дата договора счета
}