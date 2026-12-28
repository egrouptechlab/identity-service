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

    -- client_key_hash was never used: a client is looked up by its public client_key, never by a
    -- hash of it, and client_secret_hash already covers the secret. Drop whatever index, check and
    -- default constraints still reference it, then the column itself.
    IF COL_LENGTH(N'dbo.api_client', N'client_key_hash') IS NOT NULL
    BEGIN
        DECLARE @client_key_hash_index sysname;
        SELECT TOP 1 @client_key_hash_index = i.name
        FROM sys.indexes i
        JOIN sys.index_columns ic ON ic.object_id = i.object_id AND ic.index_id = i.index_id
        JOIN sys.columns c ON c.object_id = ic.object_id AND c.column_id = ic.column_id
        WHERE i.object_id = OBJECT_ID(N'dbo.api_client') AND c.name = N'client_key_hash';
        IF @client_key_hash_index IS NOT NULL
        BEGIN
            DECLARE @drop_client_key_hash_index_sql nvarchar(max) =
                N'DROP INDEX ' + QUOTENAME(@client_key_hash_index) + N' ON dbo.api_client';
            EXEC(@drop_client_key_hash_index_sql);
        END

        DECLARE @client_key_hash_check sysname;
        SELECT @client_key_hash_check = cc.name
        FROM sys.check_constraints cc
        JOIN sys.columns c ON c.object_id = cc.parent_object_id AND c.column_id = cc.parent_column_id
        WHERE cc.parent_object_id = OBJECT_ID(N'dbo.api_client') AND c.name = N'client_key_hash';
        IF @client_key_hash_check IS NOT NULL
        BEGIN
            DECLARE @drop_client_key_hash_check_sql nvarchar(max) =
                N'ALTER TABLE dbo.api_client DROP CONSTRAINT ' + QUOTENAME(@client_key_hash_check);
            EXEC(@drop_client_key_hash_check_sql);
        END

        DECLARE @client_key_hash_default sysname;
        SELECT @client_key_hash_default = dc.name
        FROM sys.default_constraints dc
        JOIN sys.columns c ON c.object_id = dc.parent_object_id AND c.column_id = dc.parent_column_id
        WHERE dc.parent_object_id = OBJECT_ID(N'dbo.api_client') AND c.name = N'client_key_hash';
        IF @client_key_hash_default IS NOT NULL
        BEGIN
            DECLARE @drop_client_key_hash_default_sql nvarchar(max) =
                N'ALTER TABLE dbo.api_client DROP CONSTRAINT ' + QUOTENAME(@client_key_hash_default);
            EXEC(@drop_client_key_hash_default_sql);
        END

        ALTER TABLE dbo.api_client DROP COLUMN client_key_hash;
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
    IF NOT EXISTS (SELECT 1 FROM dbo.permission WHERE code = N'backoffice.staff.manage')
        INSERT INTO dbo.permission(code, name, description)
        VALUES (N'backoffice.staff.manage', N'Manage users', N'Create and administer back office users.');
    IF NOT EXISTS (SELECT 1 FROM dbo.permission WHERE code = N'merchant.user.manage')
        INSERT INTO dbo.permission(code, name, description)
        VALUES (N'merchant.user.manage', N'Manage merchant users', N'Administer users of the assigned merchant.');
    IF NOT EXISTS (SELECT 1 FROM dbo.role WHERE code = N'STAFF_ADMIN')
        INSERT INTO dbo.role(code, name, description)
        VALUES (N'STAFF_ADMIN', N'User administrator', N'Administers back office users and their roles.');
    -- Display names say "users", never "staff"; codes (STAFF_ADMIN, backoffice.staff.manage) are unchanged.
    UPDATE dbo.role SET name = N'User administrator', description = N'Administers back office users and their roles.'
    WHERE code = N'STAFF_ADMIN' AND name <> N'User administrator';
    UPDATE dbo.permission SET name = N'Manage users'
    WHERE code = N'backoffice.staff.manage' AND name <> N'Manage users';
    UPDATE rp SET is_deleted = 0 FROM dbo.role_permission rp
    JOIN dbo.role r ON r.id = rp.role_id JOIN dbo.permission p ON p.id = rp.permission_id
    WHERE r.code = N'STAFF_ADMIN' AND p.code = N'backoffice.staff.manage' AND rp.is_deleted = 1;
    IF NOT EXISTS (SELECT 1 FROM dbo.role_permission rp
                   JOIN dbo.role r ON r.id = rp.role_id
                   JOIN dbo.permission p ON p.id = rp.permission_id
                   WHERE r.code = N'STAFF_ADMIN' AND p.code = N'backoffice.staff.manage' AND rp.is_deleted = 0)
        INSERT INTO dbo.role_permission(role_id, permission_id, is_deleted)
        SELECT r.id, p.id, 0 FROM dbo.role r CROSS JOIN dbo.permission p
        WHERE r.code = N'STAFF_ADMIN' AND p.code = N'backoffice.staff.manage';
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
    -- backoffice.audit.view: read-only audit log (GET /audit-logs). The portal's Admin role holds it.
    IF NOT EXISTS (SELECT 1 FROM dbo.permission WHERE code = N'backoffice.audit.view')
        INSERT INTO dbo.permission(code, name, description)
        VALUES (N'backoffice.audit.view', N'View the audit log', N'Read the audit trail of changes made through the back office.');
    UPDATE rp SET is_deleted = 0 FROM dbo.role_permission rp
    JOIN dbo.role r ON r.id = rp.role_id JOIN dbo.permission p ON p.id = rp.permission_id
    WHERE r.code = N'STAFF_ADMIN' AND p.code = N'backoffice.audit.view' AND rp.is_deleted = 1;
    IF NOT EXISTS (SELECT 1 FROM dbo.role_permission rp
                   JOIN dbo.role r ON r.id = rp.role_id
                   JOIN dbo.permission p ON p.id = rp.permission_id
                   WHERE r.code = N'STAFF_ADMIN' AND p.code = N'backoffice.audit.view' AND rp.is_deleted = 0)
        INSERT INTO dbo.role_permission(role_id, permission_id, is_deleted)
        SELECT r.id, p.id, 0 FROM dbo.role r CROSS JOIN dbo.permission p
        WHERE r.code = N'STAFF_ADMIN' AND p.code = N'backoffice.audit.view';

    -- Role code prefix PSP_ renamed to BACKOFFICE_: "PSP" is the whole platform, not just these
    -- back-office roles. A plain UPDATE is naturally idempotent (it matches nothing once a row is
    -- already renamed), so this is safe to run on every environment regardless of how far along it is.
    UPDATE dbo.role SET code = N'BACKOFFICE_SUPER_ADMIN' WHERE code = N'PSP_SUPER_ADMIN';
    UPDATE dbo.role SET code = N'BACKOFFICE_CEO' WHERE code = N'PSP_CEO';
    UPDATE dbo.role SET code = N'BACKOFFICE_COO' WHERE code = N'PSP_COO';
    UPDATE dbo.role SET code = N'BACKOFFICE_CBO' WHERE code = N'PSP_CBO';
    UPDATE dbo.role SET code = N'BACKOFFICE_FINANCE' WHERE code = N'PSP_FINANCE';
    UPDATE dbo.role SET code = N'BACKOFFICE_ADMIN' WHERE code = N'PSP_ADMIN';
    UPDATE dbo.role SET code = N'BACKOFFICE_PAYOUT' WHERE code = N'PSP_PAYOUT';
    UPDATE dbo.role SET code = N'BACKOFFICE_COLLECTIONS' WHERE code = N'PSP_COLLECTIONS';
    UPDATE dbo.role SET code = N'BACKOFFICE_ONBOARDING' WHERE code = N'PSP_ONBOARDING';

    -- backoffice.merchant.sync: force an on-demand resync of one merchant to Collection, Payout and
    -- Finance (POST /merchants/{id}/resync). BACKOFFICE_SUPER_ADMIN, BACKOFFICE_CBO and BACKOFFICE_ONBOARDING hold it,
    -- but unlike STAFF_ADMIN this patch file never creates those roles, so each grant is guarded
    -- on the role actually existing.
    IF NOT EXISTS (SELECT 1 FROM dbo.permission WHERE code = N'backoffice.merchant.sync')
        INSERT INTO dbo.permission(code, name, description)
        VALUES (N'backoffice.merchant.sync', N'Resend a merchant to the services',
                N'Force an on-demand resend of one merchant to Collection, Payout and Finance.');
    IF EXISTS (SELECT 1 FROM dbo.role WHERE code = N'BACKOFFICE_SUPER_ADMIN')
    BEGIN
        UPDATE rp SET is_deleted = 0 FROM dbo.role_permission rp
        JOIN dbo.role r ON r.id = rp.role_id JOIN dbo.permission p ON p.id = rp.permission_id
        WHERE r.code = N'BACKOFFICE_SUPER_ADMIN' AND p.code = N'backoffice.merchant.sync' AND rp.is_deleted = 1;
        IF NOT EXISTS (SELECT 1 FROM dbo.role_permission rp
                       JOIN dbo.role r ON r.id = rp.role_id
                       JOIN dbo.permission p ON p.id = rp.permission_id
                       WHERE r.code = N'BACKOFFICE_SUPER_ADMIN' AND p.code = N'backoffice.merchant.sync' AND rp.is_deleted = 0)
            INSERT INTO dbo.role_permission(role_id, permission_id, is_deleted)
            SELECT r.id, p.id, 0 FROM dbo.role r CROSS JOIN dbo.permission p
            WHERE r.code = N'BACKOFFICE_SUPER_ADMIN' AND p.code = N'backoffice.merchant.sync';
    END
    IF EXISTS (SELECT 1 FROM dbo.role WHERE code = N'BACKOFFICE_CBO')
    BEGIN
        UPDATE rp SET is_deleted = 0 FROM dbo.role_permission rp
        JOIN dbo.role r ON r.id = rp.role_id JOIN dbo.permission p ON p.id = rp.permission_id
        WHERE r.code = N'BACKOFFICE_CBO' AND p.code = N'backoffice.merchant.sync' AND rp.is_deleted = 1;
        IF NOT EXISTS (SELECT 1 FROM dbo.role_permission rp
                       JOIN dbo.role r ON r.id = rp.role_id
                       JOIN dbo.permission p ON p.id = rp.permission_id
                       WHERE r.code = N'BACKOFFICE_CBO' AND p.code = N'backoffice.merchant.sync' AND rp.is_deleted = 0)
            INSERT INTO dbo.role_permission(role_id, permission_id, is_deleted)
            SELECT r.id, p.id, 0 FROM dbo.role r CROSS JOIN dbo.permission p
            WHERE r.code = N'BACKOFFICE_CBO' AND p.code = N'backoffice.merchant.sync';
    END
    IF EXISTS (SELECT 1 FROM dbo.role WHERE code = N'BACKOFFICE_ONBOARDING')
    BEGIN
        UPDATE rp SET is_deleted = 0 FROM dbo.role_permission rp
        JOIN dbo.role r ON r.id = rp.role_id JOIN dbo.permission p ON p.id = rp.permission_id
        WHERE r.code = N'BACKOFFICE_ONBOARDING' AND p.code = N'backoffice.merchant.sync' AND rp.is_deleted = 1;
        IF NOT EXISTS (SELECT 1 FROM dbo.role_permission rp
                       JOIN dbo.role r ON r.id = rp.role_id
                       JOIN dbo.permission p ON p.id = rp.permission_id
                       WHERE r.code = N'BACKOFFICE_ONBOARDING' AND p.code = N'backoffice.merchant.sync' AND rp.is_deleted = 0)
            INSERT INTO dbo.role_permission(role_id, permission_id, is_deleted)
            SELECT r.id, p.id, 0 FROM dbo.role r CROSS JOIN dbo.permission p
            WHERE r.code = N'BACKOFFICE_ONBOARDING' AND p.code = N'backoffice.merchant.sync';
    END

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

    -- Tables nothing reads or writes: left over from the old platform (consent, customer_product,
    -- person_address), replaced by staff_channel_access (user_channel_access), or a lookup list no
    -- code uses (country_catalogue). Nothing references them. Each table's row count is printed
    -- before it is dropped, so the run's output records what went.
    DECLARE @unused_table sysname, @unused_rows bigint, @unused_count_sql nvarchar(400), @unused_drop_sql nvarchar(400);
    DECLARE unused_tables CURSOR LOCAL FAST_FORWARD FOR
        SELECT name FROM (VALUES (N'consent'), (N'customer_product'), (N'person_address'),
                                 (N'user_channel_access'), (N'country_catalogue')) AS unused(name)
        WHERE OBJECT_ID(N'dbo.' + name, N'U') IS NOT NULL;
    OPEN unused_tables;
    FETCH NEXT FROM unused_tables INTO @unused_table;
    WHILE @@FETCH_STATUS = 0
    BEGIN
        SET @unused_count_sql = N'SELECT @rows = COUNT_BIG(*) FROM dbo.' + QUOTENAME(@unused_table) + N';';
        EXEC sp_executesql @unused_count_sql, N'@rows bigint OUTPUT', @rows = @unused_rows OUTPUT;
        PRINT N'Dropping dbo.' + @unused_table + N' (' + CAST(@unused_rows AS nvarchar(20)) + N' rows).';
        SET @unused_drop_sql = N'DROP TABLE dbo.' + QUOTENAME(@unused_table) + N';';
        EXEC sp_executesql @unused_drop_sql;
        FETCH NEXT FROM unused_tables INTO @unused_table;
    END;
    CLOSE unused_tables;
    DEALLOCATE unused_tables;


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

    -- Customer registration stores the person's gender. The baseline schema should already have the column.
    IF COL_LENGTH(N'dbo.person', N'gender') IS NULL
        ALTER TABLE dbo.person ADD gender nvarchar(20) NULL;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
