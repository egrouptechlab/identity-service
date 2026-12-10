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

    IF COL_LENGTH(N'dbo.api_client', N'previous_secret_hash') IS NULL
        ALTER TABLE dbo.api_client ADD previous_secret_hash nvarchar(255) NULL;
    IF COL_LENGTH(N'dbo.user_account', N'user_type') IS NULL
        ALTER TABLE dbo.user_account ADD user_type nvarchar(30) NOT NULL CONSTRAINT df_user_account_user_type DEFAULT N'LEGACY';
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
    IF OBJECT_ID(N'dbo.merchant_account_invitation', N'U') IS NULL
    BEGIN
        CREATE TABLE dbo.merchant_account_invitation (
            id bigint IDENTITY(1,1) NOT NULL CONSTRAINT pk_merchant_account_invitation PRIMARY KEY,
            user_account_id decimal(20,0) NOT NULL CONSTRAINT uq_merchant_account_invitation_account UNIQUE,
            token_hash char(64) NOT NULL CONSTRAINT uq_merchant_account_invitation_token UNIQUE,
            expires_at datetime2(3) NOT NULL,
            consumed_at datetime2(3) NULL,
            CONSTRAINT fk_merchant_account_invitation_account FOREIGN KEY (user_account_id) REFERENCES dbo.user_account(id)
        );
    END
    IF COL_LENGTH(N'dbo.merchant_account_invitation', N'last_issued_at') IS NULL
        ALTER TABLE dbo.merchant_account_invitation ADD last_issued_at datetime2(3) NULL;
    IF COL_LENGTH(N'dbo.merchant_account_invitation', N'version_number') IS NULL
        ALTER TABLE dbo.merchant_account_invitation ADD version_number bigint NOT NULL CONSTRAINT df_merchant_account_invitation_version DEFAULT 0;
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
        DECLARE @allowed_ips_default sysname;
        SELECT @allowed_ips_default = dc.name
        FROM sys.default_constraints dc
        JOIN sys.columns c ON c.object_id = dc.parent_object_id AND c.column_id = dc.parent_column_id
        WHERE dc.parent_object_id = OBJECT_ID(N'dbo.api_client') AND c.name = N'allowed_ips';
        IF @allowed_ips_default IS NOT NULL
            EXEC(N'ALTER TABLE dbo.api_client DROP CONSTRAINT ' + QUOTENAME(@allowed_ips_default));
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

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
