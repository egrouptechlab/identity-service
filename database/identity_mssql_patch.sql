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
    IF COL_LENGTH(N'dbo.api_client', N'previous_secret_expires_at') IS NULL
        ALTER TABLE dbo.api_client ADD previous_secret_expires_at datetime2(0) NULL;
    IF COL_LENGTH(N'dbo.api_client', N'last_used_at') IS NULL
        ALTER TABLE dbo.api_client ADD last_used_at datetime2(0) NULL;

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
