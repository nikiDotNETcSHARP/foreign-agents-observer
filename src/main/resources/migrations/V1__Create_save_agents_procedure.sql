
BEGIN
    EXECUTE IMMEDIATE 'DROP PROCEDURE save_single_agent';
EXCEPTION
    WHEN OTHERS THEN
        IF SQLCODE != -4043 THEN
            RAISE;
        END IF;
END;
/

CREATE OR REPLACE PROCEDURE save_single_agent(
    p_account_agreement_date DATE,
    p_account_opening_date DATE,
    p_address CLOB,
    p_agent_type VARCHAR2(255),
    p_authorized_bank_name VARCHAR2(255),
    p_bank_bic VARCHAR2(255),
    p_birth_date DATE,
    p_correspondent_account VARCHAR2(255),
    p_entry_number VARCHAR2(255),
    p_exclusion_decision_date DATE,
    p_full_name CLOB,
    p_inclusion_decision_date DATE,
    p_inclusion_reason CLOB,
    p_inn VARCHAR2(255),
    p_ogrn VARCHAR2(255),
    p_participants_name CLOB,
    p_publication_date DATE,
    p_registration_number VARCHAR2(255),
    p_registry_export_date TIMESTAMP,
    p_snils VARCHAR2(255),
    p_special_account_number VARCHAR2(255),
    p_website_domain CLOB
)
IS
BEGIN
    INSERT INTO foreign_agents (
        account_agreement_date,
        account_opening_date,
        address,
        agent_type,
        authorized_bank_name,
        bank_bic,
        birth_date,
        correspondent_account,
        entry_number,
        exclusion_decision_date,
        full_name,
        inclusion_decision_date,
        inclusion_reason,
        inn,
        ogrn,
        participants_name,
        publication_date,
        registration_number,
        registry_export_date,
        snils,
        special_account_number,
        website_domain
    ) VALUES (
                 p_account_agreement_date,
                 p_account_opening_date,
                 p_address,
                 p_agent_type,
                 p_authorized_bank_name,
                 p_bank_bic,
                 p_birth_date,
                 p_correspondent_account,
                 p_entry_number,
                 p_exclusion_decision_date,
                 p_full_name,
                 p_inclusion_decision_date,
                 p_inclusion_reason,
                 p_inn,
                 p_ogrn,
                 p_participants_name,
                 p_publication_date,
                 p_registration_number,
                 p_registry_export_date,
                 p_snils,
                 p_special_account_number,
                 p_website_domain
    );
END;
/