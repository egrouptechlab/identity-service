-- Manual SQL Server patch for the loaded identity database. Flyway remains disabled.
USE [identity];
GO
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET ARITHABORT ON;
SET NUMERIC_ROUNDABORT OFF;
GO
BEGIN TRY
    BEGIN TRANSACTION;

    IF COL_LENGTH(N'dbo.role_assignment', N'organisation_id') IS NULL
        ALTER TABLE dbo.role_assignment ADD organisation_id decimal(20,0) NULL;
    IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE parent_object_id = OBJECT_ID(N'dbo.role_assignment') AND name = N'fk_role_assignment_organisation')
        ALTER TABLE dbo.role_assignment WITH CHECK ADD CONSTRAINT fk_role_assignment_organisation
            FOREIGN KEY (organisation_id) REFERENCES dbo.organisation(id);
    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'dbo.role_assignment') AND name = N'ix_role_assignment_organisation')
        CREATE INDEX ix_role_assignment_organisation ON dbo.role_assignment(organisation_id);

    IF COL_LENGTH(N'dbo.organisation_user', N'version_number') IS NULL
        ALTER TABLE dbo.organisation_user ADD version_number bigint NOT NULL
            CONSTRAINT df_organisation_user_version_number DEFAULT 0;
    IF OBJECT_ID(N'dbo.identity_write_request', N'U') IS NOT NULL
        DROP TABLE dbo.identity_write_request;

    IF COL_LENGTH(N'dbo.api_client', N'previous_secret_hash') IS NULL
        ALTER TABLE dbo.api_client ADD previous_secret_hash nvarchar(255) NULL;
    IF COL_LENGTH(N'dbo.user_account', N'user_type') IS NULL
        ALTER TABLE dbo.user_account ADD user_type nvarchar(30) NOT NULL CONSTRAINT df_user_account_user_type DEFAULT N'LEGACY';
    IF COL_LENGTH(N'dbo.user_account', N'status_description') IS NULL
        ALTER TABLE dbo.user_account ADD status_description nvarchar(255) NULL;
    IF COL_LENGTH(N'dbo.user_account', N'created_at') IS NULL
        ALTER TABLE dbo.user_account ADD created_at datetime2(3) NULL;
    IF COL_LENGTH(N'dbo.user_account', N'updated_at') IS NULL
        ALTER TABLE dbo.user_account ADD updated_at datetime2(3) NULL;
    UPDATE dbo.user_account SET created_at = SYSUTCDATETIME() WHERE created_at IS NULL;
    UPDATE dbo.user_account SET updated_at = created_at WHERE updated_at IS NULL;
    IF COL_LENGTH(N'dbo.user_account', N'version_number') IS NULL
        ALTER TABLE dbo.user_account ADD version_number bigint NOT NULL
            CONSTRAINT df_user_account_version_number DEFAULT 0;
    IF OBJECT_ID(N'dbo.staff_channel_access', N'U') IS NULL
        CREATE TABLE dbo.staff_channel_access (
            id bigint IDENTITY(1,1) NOT NULL CONSTRAINT pk_staff_channel_access PRIMARY KEY,
            user_account_id decimal(20,0) NOT NULL,
            channel nvarchar(40) NOT NULL,
            status nvarchar(30) NOT NULL,
            status_description nvarchar(255) NULL,
            CONSTRAINT uq_staff_channel_access UNIQUE (user_account_id, channel),
            CONSTRAINT fk_staff_channel_access_account FOREIGN KEY (user_account_id) REFERENCES dbo.user_account(id)
        );
    IF OBJECT_ID(N'dbo.identity_outbox_event', N'U') IS NULL
    BEGIN
        CREATE TABLE dbo.identity_outbox_event (
            id bigint IDENTITY(1,1) NOT NULL CONSTRAINT pk_identity_outbox_event PRIMARY KEY,
            event_id nvarchar(36) NOT NULL CONSTRAINT uq_identity_outbox_event UNIQUE,
            event_type nvarchar(80) NOT NULL,
            payload nvarchar(max) NOT NULL,
            created_at datetime2(3) NOT NULL,
            published_at datetime2(3) NULL,
            attempt_count int NOT NULL CONSTRAINT df_identity_outbox_attempt_count DEFAULT 0,
            next_attempt_at datetime2(3) NULL,
            last_error nvarchar(255) NULL
        );
        CREATE INDEX ix_identity_outbox_pending ON dbo.identity_outbox_event(published_at, next_attempt_at, id);
    END
    IF OBJECT_ID(N'dbo.reference_delivery_attempt', N'U') IS NOT NULL
        DROP TABLE dbo.reference_delivery_attempt;
    IF OBJECT_ID(N'dbo.session_control_task', N'U') IS NOT NULL
        DROP TABLE dbo.session_control_task;
    IF OBJECT_ID(N'dbo.customer_email_verification', N'U') IS NULL
    BEGIN
        CREATE TABLE dbo.customer_email_verification (
            id bigint IDENTITY(1,1) NOT NULL CONSTRAINT pk_customer_email_verification PRIMARY KEY,
            user_account_id decimal(20,0) NOT NULL CONSTRAINT uq_customer_email_verification_account UNIQUE,
            token_hash char(64) NOT NULL CONSTRAINT uq_customer_email_verification_token UNIQUE,
            expires_at datetime2(3) NOT NULL,
            consumed_at datetime2(3) NULL,
            CONSTRAINT fk_customer_email_verification_account FOREIGN KEY (user_account_id) REFERENCES dbo.user_account(id)
        );
    END
    IF COL_LENGTH(N'dbo.customer_email_verification', N'last_issued_at') IS NULL
        ALTER TABLE dbo.customer_email_verification ADD last_issued_at datetime2(3) NULL;
    IF COL_LENGTH(N'dbo.customer_email_verification', N'version_number') IS NULL
        ALTER TABLE dbo.customer_email_verification ADD version_number bigint NOT NULL CONSTRAINT df_customer_email_verification_version DEFAULT 0;
    -- Merchant users are now active from creation, with a generated password delivered by SMS/email
    -- The active-account credential flow no longer uses the legacy setup-code table (ONB-09).
    IF OBJECT_ID(N'dbo.merchant_account_invitation', N'U') IS NOT NULL
        DROP TABLE dbo.merchant_account_invitation;
    IF COL_LENGTH(N'dbo.organisation', N'version_number') IS NULL
        ALTER TABLE dbo.organisation ADD version_number bigint NOT NULL CONSTRAINT df_organisation_version DEFAULT 0;
    IF COL_LENGTH(N'dbo.organisation_product', N'version_number') IS NULL
        ALTER TABLE dbo.organisation_product ADD version_number bigint NOT NULL CONSTRAINT df_organisation_product_version DEFAULT 0;
    IF COL_LENGTH(N'dbo.kyc_document', N'version_number') IS NULL
        ALTER TABLE dbo.kyc_document ADD version_number bigint NOT NULL CONSTRAINT df_kyc_document_version DEFAULT 0;
    IF OBJECT_ID(N'dbo.customer_profile', N'U') IS NULL
    BEGIN
        CREATE TABLE dbo.customer_profile (
            user_account_id decimal(20,0) NOT NULL CONSTRAINT pk_customer_profile PRIMARY KEY,
            registered_at datetime2(3) NOT NULL,
            CONSTRAINT fk_customer_profile_account FOREIGN KEY (user_account_id) REFERENCES dbo.user_account(id)
        );
    END
    IF COL_LENGTH(N'dbo.api_client', N'previous_secret_expires_at') IS NULL
        ALTER TABLE dbo.api_client ADD previous_secret_expires_at datetime2(0) NULL;
    IF COL_LENGTH(N'dbo.api_client', N'last_used_at') IS NULL
        ALTER TABLE dbo.api_client ADD last_used_at datetime2(0) NULL;

    -- The API gateway owns IP allowlists; remove the legacy identity column.
    IF COL_LENGTH(N'dbo.api_client', N'allowed_ips') IS NOT NULL
    BEGIN
        IF EXISTS (SELECT 1 FROM sys.check_constraints
                   WHERE parent_object_id = OBJECT_ID(N'dbo.api_client')
                     AND name = N'ck_api_client_allowed_ips_json')
            ALTER TABLE dbo.api_client DROP CONSTRAINT ck_api_client_allowed_ips_json;
        DECLARE @allowed_ips_default sysname;
        SELECT @allowed_ips_default = dc.name
        FROM sys.default_constraints dc
        JOIN sys.columns c ON c.object_id = dc.parent_object_id AND c.column_id = dc.parent_column_id
        WHERE dc.parent_object_id = OBJECT_ID(N'dbo.api_client') AND c.name = N'allowed_ips';
        IF @allowed_ips_default IS NOT NULL
        BEGIN
            DECLARE @drop_allowed_ips_sql nvarchar(max) =
                N'ALTER TABLE dbo.api_client DROP CONSTRAINT ' + QUOTENAME(@allowed_ips_default);
            EXEC(@drop_allowed_ips_sql);
        END
        ALTER TABLE dbo.api_client DROP COLUMN allowed_ips;
    END

    IF COL_LENGTH(N'dbo.kyc_check', N'note') IS NULL
        ALTER TABLE dbo.kyc_check ADD note nvarchar(255) NULL;
    IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID(N'dbo.kyc_check') AND name = N'check_type' AND is_nullable = 0)
        ALTER TABLE dbo.kyc_check ALTER COLUMN check_type nvarchar(40) NULL;

    -- organisation_product.product_role (identity.sql): the KYB row is psp/MERCHANT. Rows that
    -- existed before this column are backfilled: psp rows are KYB rows (MERCHANT); any other
    -- product's role was never recorded, so it is marked LEGACY, like user_account.user_type.
    IF COL_LENGTH(N'dbo.organisation_product', N'product_role') IS NULL
    BEGIN
        ALTER TABLE dbo.organisation_product ADD product_role nvarchar(30) NULL;
        EXEC(N'UPDATE op SET product_role = CASE WHEN p.code = N''psp'' THEN N''MERCHANT'' ELSE N''LEGACY'' END
               FROM dbo.organisation_product op JOIN dbo.product p ON p.id = op.product_id;');
        ALTER TABLE dbo.organisation_product ALTER COLUMN product_role nvarchar(30) NOT NULL;
    END

    -- kyc_document.organisation_id and reviewed_at (identity.sql). A document belongs to a person
    -- or to an organisation. ck_kyc_document_owner (exactly one of the two) is not added here:
    -- rows imported before this column may have neither and must be fixed first.
    IF COL_LENGTH(N'dbo.kyc_document', N'organisation_id') IS NULL
        ALTER TABLE dbo.kyc_document ADD organisation_id decimal(20,0) NULL;
    IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE parent_object_id = OBJECT_ID(N'dbo.kyc_document') AND name = N'fk_kyc_document_organisation')
        EXEC(N'ALTER TABLE dbo.kyc_document WITH CHECK ADD CONSTRAINT fk_kyc_document_organisation
                FOREIGN KEY (organisation_id) REFERENCES dbo.organisation(id);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'dbo.kyc_document') AND name = N'ix_kyc_document_organisation')
        EXEC(N'CREATE INDEX ix_kyc_document_organisation ON dbo.kyc_document(organisation_id);');
    IF COL_LENGTH(N'dbo.kyc_document', N'reviewed_at') IS NULL
        ALTER TABLE dbo.kyc_document ADD reviewed_at datetime2(0) NULL;

    IF NOT EXISTS (SELECT 1 FROM dbo.permission WHERE code = N'DOCUMENT_VERIFY')
        INSERT INTO dbo.permission(code, name, description)
        VALUES (N'DOCUMENT_VERIFY', N'Verify document', N'Mark an uploaded document as verified or rejected.');
    IF NOT EXISTS (SELECT 1 FROM dbo.permission WHERE code = N'REFERENCE_SYNC')
        INSERT INTO dbo.permission(code, name, description)
        VALUES (N'REFERENCE_SYNC', N'Synchronize reference data', N'Deliver Identity country and currency copies to peer services.');
    IF NOT EXISTS (SELECT 1 FROM dbo.permission WHERE code = N'psp.staff.manage')
        INSERT INTO dbo.permission(code, name, description)
        VALUES (N'psp.staff.manage', N'Manage users', N'Create and administer back office users.');
    IF NOT EXISTS (SELECT 1 FROM dbo.permission WHERE code = N'merchant.user.manage')
        INSERT INTO dbo.permission(code, name, description)
        VALUES (N'merchant.user.manage', N'Manage merchant users', N'Administer users of the assigned merchant.');
    IF NOT EXISTS (SELECT 1 FROM dbo.role WHERE code = N'STAFF_ADMIN')
        INSERT INTO dbo.role(code, name, description)
        VALUES (N'STAFF_ADMIN', N'User administrator', N'Administers back office users and their roles.');
    -- Display names say "users", never "staff"; codes (STAFF_ADMIN, psp.staff.manage) are unchanged.
    UPDATE dbo.role SET name = N'User administrator', description = N'Administers back office users and their roles.'
    WHERE code = N'STAFF_ADMIN' AND name <> N'User administrator';
    UPDATE dbo.permission SET name = N'Manage users'
    WHERE code = N'psp.staff.manage' AND name <> N'Manage users';
    UPDATE rp SET is_deleted = 0 FROM dbo.role_permission rp
    JOIN dbo.role r ON r.id = rp.role_id JOIN dbo.permission p ON p.id = rp.permission_id
    WHERE r.code = N'STAFF_ADMIN' AND p.code = N'psp.staff.manage' AND rp.is_deleted = 1;
    IF NOT EXISTS (SELECT 1 FROM dbo.role_permission rp
                   JOIN dbo.role r ON r.id = rp.role_id
                   JOIN dbo.permission p ON p.id = rp.permission_id
                   WHERE r.code = N'STAFF_ADMIN' AND p.code = N'psp.staff.manage' AND rp.is_deleted = 0)
        INSERT INTO dbo.role_permission(role_id, permission_id, is_deleted)
        SELECT r.id, p.id, 0 FROM dbo.role r CROSS JOIN dbo.permission p
        WHERE r.code = N'STAFF_ADMIN' AND p.code = N'psp.staff.manage';
    UPDATE rp SET is_deleted = 0 FROM dbo.role_permission rp
    JOIN dbo.role r ON r.id = rp.role_id JOIN dbo.permission p ON p.id = rp.permission_id
    WHERE r.code = N'STAFF_ADMIN' AND p.code = N'REFERENCE_SYNC' AND rp.is_deleted = 1;
    IF NOT EXISTS (SELECT 1 FROM dbo.role_permission rp
                   JOIN dbo.role r ON r.id = rp.role_id
                   JOIN dbo.permission p ON p.id = rp.permission_id
                   WHERE r.code = N'STAFF_ADMIN' AND p.code = N'REFERENCE_SYNC' AND rp.is_deleted = 0)
        INSERT INTO dbo.role_permission(role_id, permission_id, is_deleted)
        SELECT r.id, p.id, 0 FROM dbo.role r CROSS JOIN dbo.permission p
        WHERE r.code = N'STAFF_ADMIN' AND p.code = N'REFERENCE_SYNC';
    -- psp.audit.view: read-only audit log (GET /audit-logs). The portal's Admin role holds it.
    IF NOT EXISTS (SELECT 1 FROM dbo.permission WHERE code = N'psp.audit.view')
        INSERT INTO dbo.permission(code, name, description)
        VALUES (N'psp.audit.view', N'View the audit log', N'Read the audit trail of changes made through the back office.');
    UPDATE rp SET is_deleted = 0 FROM dbo.role_permission rp
    JOIN dbo.role r ON r.id = rp.role_id JOIN dbo.permission p ON p.id = rp.permission_id
    WHERE r.code = N'STAFF_ADMIN' AND p.code = N'psp.audit.view' AND rp.is_deleted = 1;
    IF NOT EXISTS (SELECT 1 FROM dbo.role_permission rp
                   JOIN dbo.role r ON r.id = rp.role_id
                   JOIN dbo.permission p ON p.id = rp.permission_id
                   WHERE r.code = N'STAFF_ADMIN' AND p.code = N'psp.audit.view' AND rp.is_deleted = 0)
        INSERT INTO dbo.role_permission(role_id, permission_id, is_deleted)
        SELECT r.id, p.id, 0 FROM dbo.role r CROSS JOIN dbo.permission p
        WHERE r.code = N'STAFF_ADMIN' AND p.code = N'psp.audit.view';

    IF NOT EXISTS (SELECT 1 FROM dbo.product WHERE code = N'psp')
        INSERT INTO dbo.product(code, name, status) VALUES (N'psp', N'PSP merchant', N'ACTIVE');
    IF NOT EXISTS (SELECT 1 FROM dbo.product WHERE code = N'PSP_COLLECTION')
        INSERT INTO dbo.product(code, name, status) VALUES (N'PSP_COLLECTION', N'PSP Collection', N'ACTIVE');
    IF NOT EXISTS (SELECT 1 FROM dbo.product WHERE code = N'PSP_PAYOUT')
        INSERT INTO dbo.product(code, name, status) VALUES (N'PSP_PAYOUT', N'PSP Payout', N'ACTIVE');

    IF NOT EXISTS (SELECT 1 FROM dbo.role WHERE code = N'MERCHANT_VIEWER')
        INSERT INTO dbo.role(code, name, description) VALUES (N'MERCHANT_VIEWER', N'Merchant viewer', N'Views merchant transactions and settings');
    IF NOT EXISTS (SELECT 1 FROM dbo.role WHERE code = N'MERCHANT_MAKER')
        INSERT INTO dbo.role(code, name, description) VALUES (N'MERCHANT_MAKER', N'Merchant maker', N'Creates merchant transactions');
    IF NOT EXISTS (SELECT 1 FROM dbo.role WHERE code = N'MERCHANT_CHECKER')
        INSERT INTO dbo.role(code, name, description) VALUES (N'MERCHANT_CHECKER', N'Merchant checker', N'Approves merchant transactions');
    IF NOT EXISTS (SELECT 1 FROM dbo.role WHERE code = N'MERCHANT_ADMIN')
        INSERT INTO dbo.role(code, name, description) VALUES (N'MERCHANT_ADMIN', N'Merchant admin', N'Manages merchant users, webhooks and API keys');
    UPDATE rp SET is_deleted = 0 FROM dbo.role_permission rp
    JOIN dbo.role r ON r.id = rp.role_id JOIN dbo.permission p ON p.id = rp.permission_id
    WHERE r.code = N'MERCHANT_ADMIN' AND p.code = N'merchant.user.manage' AND rp.is_deleted = 1;
    IF NOT EXISTS (SELECT 1 FROM dbo.role_permission rp
                   JOIN dbo.role r ON r.id = rp.role_id
                   JOIN dbo.permission p ON p.id = rp.permission_id
                   WHERE r.code = N'MERCHANT_ADMIN' AND p.code = N'merchant.user.manage' AND rp.is_deleted = 0)
        INSERT INTO dbo.role_permission(role_id, permission_id, is_deleted)
        SELECT r.id, p.id, 0 FROM dbo.role r CROSS JOIN dbo.permission p
        WHERE r.code = N'MERCHANT_ADMIN' AND p.code = N'merchant.user.manage';
    IF NOT EXISTS (SELECT 1 FROM dbo.role WHERE code = N'FINANCE_TEAM')
        INSERT INTO dbo.role(code, name, description) VALUES (N'FINANCE_TEAM', N'Finance team', N'Finance team membership within the assignment scope');
    IF NOT EXISTS (SELECT 1 FROM dbo.role WHERE code = N'COLLECTION_TEAM')
        INSERT INTO dbo.role(code, name, description) VALUES (N'COLLECTION_TEAM', N'Collection team', N'Collection team membership within the assignment scope');
    IF NOT EXISTS (SELECT 1 FROM dbo.role WHERE code = N'PAYOUT_TEAM')
        INSERT INTO dbo.role(code, name, description) VALUES (N'PAYOUT_TEAM', N'Payout team', N'Payout team membership within the assignment scope');

    UPDATE dbo.currency SET is_enabled = 1 WHERE currency_code IN (N'KES', N'UGX', N'TZS', N'RWF');
    IF NOT EXISTS (SELECT 1 FROM dbo.currency WHERE currency_code = N'KES')
        INSERT INTO dbo.currency(currency_code,numeric_code,name,minor_units,is_enabled) VALUES (N'KES',N'404',N'Kenyan shilling',2,1);
    IF NOT EXISTS (SELECT 1 FROM dbo.currency WHERE currency_code = N'UGX')
        INSERT INTO dbo.currency(currency_code,numeric_code,name,minor_units,is_enabled) VALUES (N'UGX',N'800',N'Ugandan shilling',0,1);
    IF NOT EXISTS (SELECT 1 FROM dbo.currency WHERE currency_code = N'TZS')
        INSERT INTO dbo.currency(currency_code,numeric_code,name,minor_units,is_enabled) VALUES (N'TZS',N'834',N'Tanzanian shilling',2,1);
    IF NOT EXISTS (SELECT 1 FROM dbo.currency WHERE currency_code = N'RWF')
        INSERT INTO dbo.currency(currency_code,numeric_code,name,minor_units,is_enabled) VALUES (N'RWF',N'646',N'Rwandan franc',0,1);

    IF NOT EXISTS (SELECT 1 FROM dbo.country WHERE country_code = N'KE')
        INSERT INTO dbo.country(country_code,alpha3_code,numeric_code,name,currency_id,dial_code,national_number_length)
        VALUES (N'KE',N'KEN',N'404',N'Kenya',(SELECT id FROM dbo.currency WHERE currency_code=N'KES'),N'254',9);
    IF NOT EXISTS (SELECT 1 FROM dbo.country WHERE country_code = N'UG')
        INSERT INTO dbo.country(country_code,alpha3_code,numeric_code,name,currency_id,dial_code,national_number_length)
        VALUES (N'UG',N'UGA',N'800',N'Uganda',(SELECT id FROM dbo.currency WHERE currency_code=N'UGX'),N'256',9);
    IF NOT EXISTS (SELECT 1 FROM dbo.country WHERE country_code = N'TZ')
        INSERT INTO dbo.country(country_code,alpha3_code,numeric_code,name,currency_id,dial_code,national_number_length)
        VALUES (N'TZ',N'TZA',N'834',N'Tanzania',(SELECT id FROM dbo.currency WHERE currency_code=N'TZS'),N'255',9);
    IF NOT EXISTS (SELECT 1 FROM dbo.country WHERE country_code = N'RW')
        INSERT INTO dbo.country(country_code,alpha3_code,numeric_code,name,currency_id,dial_code,national_number_length)
        VALUES (N'RW',N'RWA',N'646',N'Rwanda',(SELECT id FROM dbo.currency WHERE currency_code=N'RWF'),N'250',9);

    -- ISO 3166-1 country and territory catalogue (249 entries).
    -- Source: https://github.com/stefangabos/world_countries/blob/master/data/countries/en/world.php
    -- Source licence: CC BY-SA 4.0, https://github.com/stefangabos/world_countries/blob/master/LICENSE.txt
    -- Operational country rows retain their own currency, phone and availability settings.
    IF OBJECT_ID(N'dbo.country_catalogue', N'U') IS NULL
    BEGIN
        CREATE TABLE dbo.country_catalogue (
            country_code char(2) NOT NULL CONSTRAINT pk_country_catalogue PRIMARY KEY,
            alpha3_code char(3) NOT NULL CONSTRAINT uq_country_catalogue_alpha3 UNIQUE,
            numeric_code char(3) NOT NULL CONSTRAINT uq_country_catalogue_numeric UNIQUE,
            name nvarchar(80) NOT NULL
        );
    END;

    ;WITH catalogue(country_code, alpha3_code, numeric_code, name) AS (
        SELECT country_code, alpha3_code, numeric_code, name
        FROM (VALUES
            (N'AD', N'AND', N'020', N'Andorra'),
            (N'AE', N'ARE', N'784', N'United Arab Emirates'),
            (N'AF', N'AFG', N'004', N'Afghanistan'),
            (N'AG', N'ATG', N'028', N'Antigua and Barbuda'),
            (N'AI', N'AIA', N'660', N'Anguilla'),
            (N'AL', N'ALB', N'008', N'Albania'),
            (N'AM', N'ARM', N'051', N'Armenia'),
            (N'AO', N'AGO', N'024', N'Angola'),
            (N'AQ', N'ATA', N'010', N'Antarctica'),
            (N'AR', N'ARG', N'032', N'Argentina'),
            (N'AS', N'ASM', N'016', N'American Samoa'),
            (N'AT', N'AUT', N'040', N'Austria'),
            (N'AU', N'AUS', N'036', N'Australia'),
            (N'AW', N'ABW', N'533', N'Aruba'),
            (N'AX', N'ALA', N'248', N'Åland Islands'),
            (N'AZ', N'AZE', N'031', N'Azerbaijan'),
            (N'BA', N'BIH', N'070', N'Bosnia and Herzegovina'),
            (N'BB', N'BRB', N'052', N'Barbados'),
            (N'BD', N'BGD', N'050', N'Bangladesh'),
            (N'BE', N'BEL', N'056', N'Belgium'),
            (N'BF', N'BFA', N'854', N'Burkina Faso'),
            (N'BG', N'BGR', N'100', N'Bulgaria'),
            (N'BH', N'BHR', N'048', N'Bahrain'),
            (N'BI', N'BDI', N'108', N'Burundi'),
            (N'BJ', N'BEN', N'204', N'Benin'),
            (N'BL', N'BLM', N'652', N'Saint Barthélemy'),
            (N'BM', N'BMU', N'060', N'Bermuda'),
            (N'BN', N'BRN', N'096', N'Brunei Darussalam'),
            (N'BO', N'BOL', N'068', N'Bolivia, Plurinational State of'),
            (N'BQ', N'BES', N'535', N'Bonaire, Sint Eustatius and Saba'),
            (N'BR', N'BRA', N'076', N'Brazil'),
            (N'BS', N'BHS', N'044', N'Bahamas'),
            (N'BT', N'BTN', N'064', N'Bhutan'),
            (N'BV', N'BVT', N'074', N'Bouvet Island'),
            (N'BW', N'BWA', N'072', N'Botswana'),
            (N'BY', N'BLR', N'112', N'Belarus'),
            (N'BZ', N'BLZ', N'084', N'Belize'),
            (N'CA', N'CAN', N'124', N'Canada'),
            (N'CC', N'CCK', N'166', N'Cocos (Keeling) Islands'),
            (N'CD', N'COD', N'180', N'Congo, Democratic Republic of the'),
            (N'CF', N'CAF', N'140', N'Central African Republic'),
            (N'CG', N'COG', N'178', N'Congo'),
            (N'CH', N'CHE', N'756', N'Switzerland'),
            (N'CI', N'CIV', N'384', N'Côte d\''Ivoire'),
            (N'CK', N'COK', N'184', N'Cook Islands'),
            (N'CL', N'CHL', N'152', N'Chile'),
            (N'CM', N'CMR', N'120', N'Cameroon'),
            (N'CN', N'CHN', N'156', N'China'),
            (N'CO', N'COL', N'170', N'Colombia'),
            (N'CR', N'CRI', N'188', N'Costa Rica'),
            (N'CU', N'CUB', N'192', N'Cuba'),
            (N'CV', N'CPV', N'132', N'Cabo Verde'),
            (N'CW', N'CUW', N'531', N'Curaçao'),
            (N'CX', N'CXR', N'162', N'Christmas Island'),
            (N'CY', N'CYP', N'196', N'Cyprus'),
            (N'CZ', N'CZE', N'203', N'Czechia'),
            (N'DE', N'DEU', N'276', N'Germany'),
            (N'DJ', N'DJI', N'262', N'Djibouti'),
            (N'DK', N'DNK', N'208', N'Denmark'),
            (N'DM', N'DMA', N'212', N'Dominica'),
            (N'DO', N'DOM', N'214', N'Dominican Republic'),
            (N'DZ', N'DZA', N'012', N'Algeria'),
            (N'EC', N'ECU', N'218', N'Ecuador'),
            (N'EE', N'EST', N'233', N'Estonia'),
            (N'EG', N'EGY', N'818', N'Egypt'),
            (N'EH', N'ESH', N'732', N'Western Sahara'),
            (N'ER', N'ERI', N'232', N'Eritrea'),
            (N'ES', N'ESP', N'724', N'Spain'),
            (N'ET', N'ETH', N'231', N'Ethiopia'),
            (N'FI', N'FIN', N'246', N'Finland'),
            (N'FJ', N'FJI', N'242', N'Fiji'),
            (N'FK', N'FLK', N'238', N'Falkland Islands (Malvinas)'),
            (N'FM', N'FSM', N'583', N'Micronesia, Federated States of'),
            (N'FO', N'FRO', N'234', N'Faroe Islands'),
            (N'FR', N'FRA', N'250', N'France'),
            (N'GA', N'GAB', N'266', N'Gabon'),
            (N'GB', N'GBR', N'826', N'United Kingdom of Great Britain and Northern Ireland'),
            (N'GD', N'GRD', N'308', N'Grenada'),
            (N'GE', N'GEO', N'268', N'Georgia'),
            (N'GF', N'GUF', N'254', N'French Guiana'),
            (N'GG', N'GGY', N'831', N'Guernsey'),
            (N'GH', N'GHA', N'288', N'Ghana'),
            (N'GI', N'GIB', N'292', N'Gibraltar'),
            (N'GL', N'GRL', N'304', N'Greenland'),
            (N'GM', N'GMB', N'270', N'Gambia'),
            (N'GN', N'GIN', N'324', N'Guinea'),
            (N'GP', N'GLP', N'312', N'Guadeloupe'),
            (N'GQ', N'GNQ', N'226', N'Equatorial Guinea'),
            (N'GR', N'GRC', N'300', N'Greece'),
            (N'GS', N'SGS', N'239', N'South Georgia and the South Sandwich Islands'),
            (N'GT', N'GTM', N'320', N'Guatemala'),
            (N'GU', N'GUM', N'316', N'Guam'),
            (N'GW', N'GNB', N'624', N'Guinea-Bissau'),
            (N'GY', N'GUY', N'328', N'Guyana'),
            (N'HK', N'HKG', N'344', N'Hong Kong'),
            (N'HM', N'HMD', N'334', N'Heard Island and McDonald Islands'),
            (N'HN', N'HND', N'340', N'Honduras'),
            (N'HR', N'HRV', N'191', N'Croatia'),
            (N'HT', N'HTI', N'332', N'Haiti'),
            (N'HU', N'HUN', N'348', N'Hungary'),
            (N'ID', N'IDN', N'360', N'Indonesia'),
            (N'IE', N'IRL', N'372', N'Ireland'),
            (N'IL', N'ISR', N'376', N'Israel'),
            (N'IM', N'IMN', N'833', N'Isle of Man'),
            (N'IN', N'IND', N'356', N'India'),
            (N'IO', N'IOT', N'086', N'British Indian Ocean Territory'),
            (N'IQ', N'IRQ', N'368', N'Iraq'),
            (N'IR', N'IRN', N'364', N'Iran, Islamic Republic of'),
            (N'IS', N'ISL', N'352', N'Iceland'),
            (N'IT', N'ITA', N'380', N'Italy'),
            (N'JE', N'JEY', N'832', N'Jersey'),
            (N'JM', N'JAM', N'388', N'Jamaica'),
            (N'JO', N'JOR', N'400', N'Jordan'),
            (N'JP', N'JPN', N'392', N'Japan'),
            (N'KE', N'KEN', N'404', N'Kenya'),
            (N'KG', N'KGZ', N'417', N'Kyrgyzstan'),
            (N'KH', N'KHM', N'116', N'Cambodia'),
            (N'KI', N'KIR', N'296', N'Kiribati'),
            (N'KM', N'COM', N'174', N'Comoros'),
            (N'KN', N'KNA', N'659', N'Saint Kitts and Nevis'),
            (N'KP', N'PRK', N'408', N'Korea, Democratic People\''s Republic of'),
            (N'KR', N'KOR', N'410', N'Korea, Republic of'),
            (N'KW', N'KWT', N'414', N'Kuwait'),
            (N'KY', N'CYM', N'136', N'Cayman Islands'),
            (N'KZ', N'KAZ', N'398', N'Kazakhstan'),
            (N'LA', N'LAO', N'418', N'Lao People\''s Democratic Republic'),
            (N'LB', N'LBN', N'422', N'Lebanon'),
            (N'LC', N'LCA', N'662', N'Saint Lucia'),
            (N'LI', N'LIE', N'438', N'Liechtenstein'),
            (N'LK', N'LKA', N'144', N'Sri Lanka'),
            (N'LR', N'LBR', N'430', N'Liberia'),
            (N'LS', N'LSO', N'426', N'Lesotho'),
            (N'LT', N'LTU', N'440', N'Lithuania'),
            (N'LU', N'LUX', N'442', N'Luxembourg'),
            (N'LV', N'LVA', N'428', N'Latvia'),
            (N'LY', N'LBY', N'434', N'Libya'),
            (N'MA', N'MAR', N'504', N'Morocco'),
            (N'MC', N'MCO', N'492', N'Monaco'),
            (N'MD', N'MDA', N'498', N'Moldova, Republic of'),
            (N'ME', N'MNE', N'499', N'Montenegro'),
            (N'MF', N'MAF', N'663', N'Saint Martin (French part)'),
            (N'MG', N'MDG', N'450', N'Madagascar'),
            (N'MH', N'MHL', N'584', N'Marshall Islands'),
            (N'MK', N'MKD', N'807', N'North Macedonia'),
            (N'ML', N'MLI', N'466', N'Mali'),
            (N'MM', N'MMR', N'104', N'Myanmar'),
            (N'MN', N'MNG', N'496', N'Mongolia'),
            (N'MO', N'MAC', N'446', N'Macao'),
            (N'MP', N'MNP', N'580', N'Northern Mariana Islands'),
            (N'MQ', N'MTQ', N'474', N'Martinique'),
            (N'MR', N'MRT', N'478', N'Mauritania'),
            (N'MS', N'MSR', N'500', N'Montserrat'),
            (N'MT', N'MLT', N'470', N'Malta'),
            (N'MU', N'MUS', N'480', N'Mauritius'),
            (N'MV', N'MDV', N'462', N'Maldives'),
            (N'MW', N'MWI', N'454', N'Malawi'),
            (N'MX', N'MEX', N'484', N'Mexico'),
            (N'MY', N'MYS', N'458', N'Malaysia'),
            (N'MZ', N'MOZ', N'508', N'Mozambique'),
            (N'NA', N'NAM', N'516', N'Namibia'),
            (N'NC', N'NCL', N'540', N'New Caledonia'),
            (N'NE', N'NER', N'562', N'Niger'),
            (N'NF', N'NFK', N'574', N'Norfolk Island'),
            (N'NG', N'NGA', N'566', N'Nigeria'),
            (N'NI', N'NIC', N'558', N'Nicaragua'),
            (N'NL', N'NLD', N'528', N'Netherlands'),
            (N'NO', N'NOR', N'578', N'Norway'),
            (N'NP', N'NPL', N'524', N'Nepal'),
            (N'NR', N'NRU', N'520', N'Nauru'),
            (N'NU', N'NIU', N'570', N'Niue'),
            (N'NZ', N'NZL', N'554', N'New Zealand'),
            (N'OM', N'OMN', N'512', N'Oman'),
            (N'PA', N'PAN', N'591', N'Panama'),
            (N'PE', N'PER', N'604', N'Peru'),
            (N'PF', N'PYF', N'258', N'French Polynesia'),
            (N'PG', N'PNG', N'598', N'Papua New Guinea'),
            (N'PH', N'PHL', N'608', N'Philippines'),
            (N'PK', N'PAK', N'586', N'Pakistan'),
            (N'PL', N'POL', N'616', N'Poland'),
            (N'PM', N'SPM', N'666', N'Saint Pierre and Miquelon'),
            (N'PN', N'PCN', N'612', N'Pitcairn'),
            (N'PR', N'PRI', N'630', N'Puerto Rico'),
            (N'PS', N'PSE', N'275', N'Palestine, State of'),
            (N'PT', N'PRT', N'620', N'Portugal'),
            (N'PW', N'PLW', N'585', N'Palau'),
            (N'PY', N'PRY', N'600', N'Paraguay'),
            (N'QA', N'QAT', N'634', N'Qatar'),
            (N'RE', N'REU', N'638', N'Réunion'),
            (N'RO', N'ROU', N'642', N'Romania'),
            (N'RS', N'SRB', N'688', N'Serbia'),
            (N'RU', N'RUS', N'643', N'Russian Federation'),
            (N'RW', N'RWA', N'646', N'Rwanda'),
            (N'SA', N'SAU', N'682', N'Saudi Arabia'),
            (N'SB', N'SLB', N'090', N'Solomon Islands'),
            (N'SC', N'SYC', N'690', N'Seychelles'),
            (N'SD', N'SDN', N'729', N'Sudan'),
            (N'SE', N'SWE', N'752', N'Sweden'),
            (N'SG', N'SGP', N'702', N'Singapore'),
            (N'SH', N'SHN', N'654', N'Saint Helena, Ascension and Tristan da Cunha'),
            (N'SI', N'SVN', N'705', N'Slovenia'),
            (N'SJ', N'SJM', N'744', N'Svalbard and Jan Mayen'),
            (N'SK', N'SVK', N'703', N'Slovakia'),
            (N'SL', N'SLE', N'694', N'Sierra Leone'),
            (N'SM', N'SMR', N'674', N'San Marino'),
            (N'SN', N'SEN', N'686', N'Senegal'),
            (N'SO', N'SOM', N'706', N'Somalia'),
            (N'SR', N'SUR', N'740', N'Suriname'),
            (N'SS', N'SSD', N'728', N'South Sudan'),
            (N'ST', N'STP', N'678', N'Sao Tome and Principe'),
            (N'SV', N'SLV', N'222', N'El Salvador'),
            (N'SX', N'SXM', N'534', N'Sint Maarten (Dutch part)'),
            (N'SY', N'SYR', N'760', N'Syrian Arab Republic'),
            (N'SZ', N'SWZ', N'748', N'Eswatini'),
            (N'TC', N'TCA', N'796', N'Turks and Caicos Islands'),
            (N'TD', N'TCD', N'148', N'Chad'),
            (N'TF', N'ATF', N'260', N'French Southern Territories'),
            (N'TG', N'TGO', N'768', N'Togo'),
            (N'TH', N'THA', N'764', N'Thailand'),
            (N'TJ', N'TJK', N'762', N'Tajikistan'),
            (N'TK', N'TKL', N'772', N'Tokelau'),
            (N'TL', N'TLS', N'626', N'Timor-Leste'),
            (N'TM', N'TKM', N'795', N'Turkmenistan'),
            (N'TN', N'TUN', N'788', N'Tunisia'),
            (N'TO', N'TON', N'776', N'Tonga'),
            (N'TR', N'TUR', N'792', N'Türkiye'),
            (N'TT', N'TTO', N'780', N'Trinidad and Tobago'),
            (N'TV', N'TUV', N'798', N'Tuvalu'),
            (N'TW', N'TWN', N'158', N'Taiwan, Province of China'),
            (N'TZ', N'TZA', N'834', N'Tanzania, United Republic of'),
            (N'UA', N'UKR', N'804', N'Ukraine'),
            (N'UG', N'UGA', N'800', N'Uganda'),
            (N'UM', N'UMI', N'581', N'United States Minor Outlying Islands'),
            (N'US', N'USA', N'840', N'United States of America'),
            (N'UY', N'URY', N'858', N'Uruguay'),
            (N'UZ', N'UZB', N'860', N'Uzbekistan'),
            (N'VA', N'VAT', N'336', N'Holy See'),
            (N'VC', N'VCT', N'670', N'Saint Vincent and the Grenadines'),
            (N'VE', N'VEN', N'862', N'Venezuela, Bolivarian Republic of'),
            (N'VG', N'VGB', N'092', N'Virgin Islands (British)'),
            (N'VI', N'VIR', N'850', N'Virgin Islands (U.S.)'),
            (N'VN', N'VNM', N'704', N'Viet Nam'),
            (N'VU', N'VUT', N'548', N'Vanuatu'),
            (N'WF', N'WLF', N'876', N'Wallis and Futuna'),
            (N'WS', N'WSM', N'882', N'Samoa'),
            (N'YE', N'YEM', N'887', N'Yemen'),
            (N'YT', N'MYT', N'175', N'Mayotte'),
            (N'ZA', N'ZAF', N'710', N'South Africa'),
            (N'ZM', N'ZMB', N'894', N'Zambia'),
            (N'ZW', N'ZWE', N'716', N'Zimbabwe')
        ) AS entries(country_code, alpha3_code, numeric_code, name)
    )
    INSERT INTO dbo.country_catalogue(country_code, alpha3_code, numeric_code, name)
    SELECT source.country_code, source.alpha3_code, source.numeric_code, source.name
    FROM catalogue AS source
    WHERE NOT EXISTS (SELECT 1 FROM dbo.country_catalogue AS stored WHERE stored.country_code = source.country_code);


    -- List filter indexes. Every list filters and sorts only on these columns; search is a prefix
    -- match (term%), which these indexes serve. An index is skipped when one already starts with
    -- the same key columns, or when a text column is nvarchar(max) and cannot be an index key.
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.audit_log')
                   AND INDEX_COL(N'dbo.audit_log', i.index_id, 1) = N'created_at')
        EXEC(N'CREATE INDEX ix_audit_log_created_at ON dbo.audit_log(created_at);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.audit_log')
                   AND INDEX_COL(N'dbo.audit_log', i.index_id, 1) = N'organisation_id'
                   AND INDEX_COL(N'dbo.audit_log', i.index_id, 2) = N'created_at')
        EXEC(N'CREATE INDEX ix_audit_log_organisation_created ON dbo.audit_log(organisation_id, created_at);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.audit_log')
                   AND INDEX_COL(N'dbo.audit_log', i.index_id, 1) = N'user_account_id'
                   AND INDEX_COL(N'dbo.audit_log', i.index_id, 2) = N'created_at')
        EXEC(N'CREATE INDEX ix_audit_log_user_account_created ON dbo.audit_log(user_account_id, created_at);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.audit_log')
                   AND INDEX_COL(N'dbo.audit_log', i.index_id, 1) = N'api_client_id'
                   AND INDEX_COL(N'dbo.audit_log', i.index_id, 2) = N'created_at')
        EXEC(N'CREATE INDEX ix_audit_log_api_client_created ON dbo.audit_log(api_client_id, created_at);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.audit_log')
                   AND INDEX_COL(N'dbo.audit_log', i.index_id, 1) = N'entity_type'
                   AND INDEX_COL(N'dbo.audit_log', i.index_id, 2) = N'entity_id')
       AND COL_LENGTH(N'dbo.audit_log', N'entity_type') <> -1
        EXEC(N'CREATE INDEX ix_audit_log_entity ON dbo.audit_log(entity_type, entity_id);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.audit_log')
                   AND INDEX_COL(N'dbo.audit_log', i.index_id, 1) = N'action'
                   AND INDEX_COL(N'dbo.audit_log', i.index_id, 2) = N'created_at')
       AND COL_LENGTH(N'dbo.audit_log', N'action') <> -1
        EXEC(N'CREATE INDEX ix_audit_log_action_created ON dbo.audit_log(action, created_at);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.organisation')
                   AND INDEX_COL(N'dbo.organisation', i.index_id, 1) = N'trading_name')
       AND COL_LENGTH(N'dbo.organisation', N'trading_name') <> -1
        EXEC(N'CREATE INDEX ix_organisation_trading_name ON dbo.organisation(trading_name);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.organisation')
                   AND INDEX_COL(N'dbo.organisation', i.index_id, 1) = N'registration_number')
       AND COL_LENGTH(N'dbo.organisation', N'registration_number') <> -1
        EXEC(N'CREATE INDEX ix_organisation_registration_number ON dbo.organisation(registration_number);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.organisation')
                   AND INDEX_COL(N'dbo.organisation', i.index_id, 1) = N'status'
                   AND INDEX_COL(N'dbo.organisation', i.index_id, 2) = N'created_at')
       AND COL_LENGTH(N'dbo.organisation', N'status') <> -1
        EXEC(N'CREATE INDEX ix_organisation_status_created ON dbo.organisation(status, created_at);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.organisation')
                   AND INDEX_COL(N'dbo.organisation', i.index_id, 1) = N'created_at')
        EXEC(N'CREATE INDEX ix_organisation_created_at ON dbo.organisation(created_at);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.user_account')
                   AND INDEX_COL(N'dbo.user_account', i.index_id, 1) = N'user_type'
                   AND INDEX_COL(N'dbo.user_account', i.index_id, 2) = N'status')
       AND COL_LENGTH(N'dbo.user_account', N'user_type') <> -1
       AND COL_LENGTH(N'dbo.user_account', N'status') <> -1
        EXEC(N'CREATE INDEX ix_user_account_type_status ON dbo.user_account(user_type, status);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.user_account')
                   AND INDEX_COL(N'dbo.user_account', i.index_id, 1) = N'username')
       AND COL_LENGTH(N'dbo.user_account', N'username') <> -1
        EXEC(N'CREATE INDEX ix_user_account_username ON dbo.user_account(username);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.organisation_user')
                   AND INDEX_COL(N'dbo.organisation_user', i.index_id, 1) = N'organisation_id'
                   AND INDEX_COL(N'dbo.organisation_user', i.index_id, 2) = N'status')
       AND COL_LENGTH(N'dbo.organisation_user', N'status') <> -1
        EXEC(N'CREATE INDEX ix_organisation_user_organisation_status ON dbo.organisation_user(organisation_id, status);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.api_client')
                   AND INDEX_COL(N'dbo.api_client', i.index_id, 1) = N'organisation_id'
                   AND INDEX_COL(N'dbo.api_client', i.index_id, 2) = N'status')
       AND COL_LENGTH(N'dbo.api_client', N'status') <> -1
        EXEC(N'CREATE INDEX ix_api_client_organisation_status ON dbo.api_client(organisation_id, status);');
    IF NOT EXISTS (SELECT 1 FROM sys.indexes i WHERE i.object_id = OBJECT_ID(N'dbo.api_client')
                   AND INDEX_COL(N'dbo.api_client', i.index_id, 1) = N'client_id')
       AND COL_LENGTH(N'dbo.api_client', N'client_id') <> -1
        EXEC(N'CREATE INDEX ix_api_client_client_id ON dbo.api_client(client_id);');

    -- Phone numbers are stored as E.164 digits without "+": country code first (254712345678).
    -- Older rows hold "+254…" or Kenyan local "07…"/"01…" numbers. A person whose new form already
    -- belongs to someone else is left as it is (uq_person_phone) for someone to resolve by hand.
    UPDATE dbo.person SET phone_number = SUBSTRING(phone_number, 2, 15)
    WHERE phone_number LIKE N'+[1-9]%' AND SUBSTRING(phone_number, 2, 15) NOT LIKE N'%[^0-9]%'
      AND NOT EXISTS (SELECT 1 FROM dbo.person other
                      WHERE other.phone_number = SUBSTRING(dbo.person.phone_number, 2, 15));
    UPDATE dbo.person SET phone_number = N'254' + SUBSTRING(phone_number, 2, 9)
    WHERE LEN(phone_number) = 10 AND phone_number LIKE N'0[17]%' AND phone_number NOT LIKE N'%[^0-9]%'
      AND NOT EXISTS (SELECT 1 FROM dbo.person other
                      WHERE other.phone_number = N'254' + SUBSTRING(dbo.person.phone_number, 2, 9));
    UPDATE dbo.organisation SET phone_number = SUBSTRING(phone_number, 2, 15)
    WHERE phone_number LIKE N'+[1-9]%' AND SUBSTRING(phone_number, 2, 15) NOT LIKE N'%[^0-9]%';
    UPDATE dbo.organisation SET phone_number = N'254' + SUBSTRING(phone_number, 2, 9)
    WHERE LEN(phone_number) = 10 AND phone_number LIKE N'0[17]%' AND phone_number NOT LIKE N'%[^0-9]%';

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
