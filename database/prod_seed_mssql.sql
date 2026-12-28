-- PRODUCTION seed for the identity database. Run it FIRST of the four prod seeds:
--   1. stride-identity-service/database/prod_seed_mssql.sql      (this file)
--   2. stride-collection-service/database/prod_seed_mssql.sql
--   3. stride-payout-service/database/prod_seed_mssql.sql
--   4. stride-finance-service/database/prod_seed_mssql.sql
-- The runbook is stride-finance-service/docs/production-seed-runbook.md.
--
-- What it creates
--   * the role and permission catalogue (the same as database/seed.sql)
--   * back-office users, one for each back-office role and two super admins (dummy names: change them later)
--   * organisation 1, Stride: the platform itself. Payout flags its merchant as the system merchant, which sends
--     reversals, refunds and platform payments from Stride's M-Pesa and I&M accounts. It has no psp product,
--     so it never shows up as a merchant.
--   * organisation 2, Buysimu: the first merchant, with KYB approved and Collection and Payout switched on,
--     plus four merchant users (admin, maker, checker, viewer)
--
-- THE SHARED IDS. The other three prod seeds type these ids in rather than looking them up, so they must not change:
--   organisation 1 = Stride, organisation 2 = Buysimu.
-- The script stops if either id already belongs to a different organisation.
--
-- Passwords: every seeded user gets the bcrypt hash in @password_hash and must change it at first sign-in.
-- Generate the hash for a temporary password and paste it below. For example:
--   htpasswd -bnBC 10 "" 'TheTemporaryPassword' | tr -d ':\n' | sed 's/^\$2y/\$2a/'
-- Give the temporary password to each person privately. Never commit the hash or the password.
--
-- Names, emails, phone numbers, registration and tax numbers are dummy values. Correct them from the portal
-- (or here, before running). Everything is keyed on ids, usernames and codes, so correcting them later
-- breaks nothing.
--
-- Run it after the base identity schema and database/identity_mssql_patch.sql, connected to the
-- production identity database (there is no USE line). It can be run again: rows that already exist are
-- left as they are.
--
-- At the end it prints Identity's ids for the KES currency and the Kenya country. Copy both into the
-- Collection and Payout prod seeds (@KesCurrencyId, @KeCountryId).
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET ARITHABORT ON;
SET NUMERIC_ROUNDABORT OFF;
SET NOCOUNT ON;
SET XACT_ABORT ON;
GO
DECLARE @password_hash nvarchar(255) = N'REPLACE_WITH_BCRYPT_HASH';

BEGIN TRY
    IF @password_hash = N'REPLACE_WITH_BCRYPT_HASH' OR @password_hash NOT LIKE N'$2[aby]$1[0-9]$%' OR LEN(@password_hash) <> 60
        THROW 50000, N'Set @password_hash to a bcrypt hash ($2a$10$..., 60 characters) of a temporary password first.', 1;
    IF COL_LENGTH(N'dbo.user_account', N'user_type') IS NULL
       OR COL_LENGTH(N'dbo.role_assignment', N'organisation_id') IS NULL
       OR COL_LENGTH(N'dbo.organisation_product', N'product_role') IS NULL
        THROW 50001, N'Run database/identity_mssql_patch.sql before this seed.', 1;
    IF NOT EXISTS (SELECT 1 FROM dbo.country WHERE country_code = N'KE' AND is_deleted = 0)
       OR NOT EXISTS (SELECT 1 FROM dbo.currency WHERE currency_code = N'KES')
        THROW 50002, N'Country KE or currency KES is missing: run database/identity_mssql_patch.sql first.', 1;

    BEGIN TRANSACTION;

    DECLARE @now datetime2(0) = SYSUTCDATETIME();
    DECLARE @ke_country_id bigint = (SELECT id FROM dbo.country WHERE country_code = N'KE' AND is_deleted = 0);

    ------------------------------------------------------------------------------------------------------
    -- Permissions
    ------------------------------------------------------------------------------------------------------
    DECLARE @permission TABLE (code nvarchar(80) PRIMARY KEY, name nvarchar(120) NOT NULL);
    INSERT INTO @permission (code, name) VALUES
    (N'backoffice.merchant.view', N'View merchants'),
    (N'backoffice.merchant.edit', N'Edit merchants'),
    (N'backoffice.kyb.review', N'Review KYB documents and checks'),
    (N'backoffice.kyb.approve', N'Approve or reject KYB'),
    (N'backoffice.merchant.sync', N'Resend a merchant to the services'),
    (N'backoffice.feature.manage', N'Switch PSP features'),
    (N'backoffice.collection.view', N'View collections'),
    (N'backoffice.suspense.work', N'Work suspense cases'),
    (N'backoffice.webhook.resend', N'Resend webhooks'),
    (N'backoffice.webhook.bulk_resend', N'Resend all of a merchant''s dead webhooks'),
    (N'backoffice.suspense.resolve', N'Resolve suspense cases'),
    (N'backoffice.provider.manage', N'Manage providers and paybills'),
    (N'backoffice.fee.manage', N'Manage collection fee plans'),
    (N'backoffice.payout.view', N'View payouts'),
    (N'backoffice.payout.upload', N'Upload bulk payout files'),
    (N'backoffice.payout.status_query', N'Run payout status queries'),
    (N'backoffice.beneficiary.manage', N'Manage beneficiaries'),
    (N'backoffice.route.manage', N'Manage routes and funding accounts'),
    (N'backoffice.payout.approve', N'Approve payouts and batches'),
    (N'backoffice.screening.review', N'Review screening hits'),
    (N'backoffice.payout.enable', N'Enable payouts for a merchant'),
    (N'backoffice.payout.fee_manage', N'Manage payout fee plans'),
    (N'backoffice.payout.webhook_resend', N'Resend one failed or dead payout webhook'),
    (N'backoffice.payout.webhook_bulk_resend', N'Resend all dead payout webhooks for a merchant'),
    (N'backoffice.ledger.view', N'View balances and the ledger'),
    (N'backoffice.report.view', N'View finance reports'),
    (N'backoffice.ledger.adjust', N'Post adjustments and reversals'),
    (N'backoffice.float.fund', N'Record float funding and sweeps'),
    (N'backoffice.refund.propose', N'Propose refunds'),
    (N'backoffice.refund.approve', N'Approve refunds'),
    (N'backoffice.platform.propose', N'Propose platform payments'),
    (N'backoffice.platform.approve', N'Approve platform payments'),
    (N'backoffice.audit.view', N'View the audit log'),
    (N'backoffice.staff.manage', N'Manage users'),
    (N'backoffice.role.manage', N'Create roles and change their permissions'),
    (N'REFERENCE_SYNC', N'Deliver countries and currencies to the services'),
    (N'merchant.dashboard.view', N'View the merchant dashboard'),
    (N'merchant.collection.view', N'View the merchant''s collections'),
    (N'merchant.payout.view', N'View the merchant''s payouts'),
    (N'merchant.statement.view', N'View and download statements'),
    (N'merchant.payout.create', N'Create payouts'),
    (N'merchant.payout.upload', N'Upload bulk payout files'),
    (N'merchant.beneficiary.manage', N'Manage beneficiaries'),
    (N'merchant.suspense.flag', N'Flag suspense cases as ours'),
    (N'merchant.payout.approve', N'Approve payouts and batches'),
    (N'merchant.user.manage', N'Manage the merchant''s users'),
    (N'merchant.webhook.manage', N'Manage webhook URLs'),
    (N'merchant.apikey.manage', N'Manage API keys');

    INSERT INTO dbo.permission (code, name, is_deleted, created_at, updated_at)
    SELECT s.code, s.name, 0, @now, @now FROM @permission s
    WHERE NOT EXISTS (SELECT 1 FROM dbo.permission p WHERE p.code = s.code);
    UPDATE p SET is_deleted = 0, updated_at = @now
    FROM dbo.permission p JOIN @permission s ON s.code = p.code WHERE p.is_deleted = 1;

    ------------------------------------------------------------------------------------------------------
    -- Roles and their permissions
    ------------------------------------------------------------------------------------------------------
    DECLARE @role TABLE (code nvarchar(60) PRIMARY KEY, name nvarchar(120) NOT NULL, description nvarchar(255) NOT NULL);
    INSERT INTO @role (code, name, description) VALUES
    (N'BACKOFFICE_SUPER_ADMIN', N'Super admin', N'Can do anything on the platform; still never approves their own work or changes their own access'),
    (N'BACKOFFICE_CEO', N'CEO', N'Sees every area, its dashboards and reports, and the audit log; changes nothing'),
    (N'BACKOFFICE_COO', N'COO', N'Runs daily operations: suspense, webhooks, providers and paybills, routes, and preparing payouts'),
    (N'BACKOFFICE_CBO', N'CBO', N'Runs the business side: merchants and KYB, PSP features, fee plans and charges, enabling payouts'),
    (N'BACKOFFICE_FINANCE', N'Finance', N'Heads financial operations: approves payouts, reviews screening hits, posts adjustments and funds float'),
    (N'BACKOFFICE_ADMIN', N'Admin', N'Manages users and roles and reads the audit log; never changes their own access'),
    (N'BACKOFFICE_PAYOUT', N'Payouts', N'Prepares payouts and bulk files, manages beneficiaries and checks payout status; Finance approves'),
    (N'BACKOFFICE_COLLECTIONS', N'Collections', N'Works collection suspense and resends collection webhooks'),
    (N'BACKOFFICE_ONBOARDING', N'Onboarding', N'Captures merchants and reviews their KYB; approval stays with the CBO'),
    (N'FINANCE_TEAM', N'Finance team', N'Finance team membership within the assignment scope; Finance wallets check it, it grants no permissions by itself'),
    (N'MERCHANT_VIEWER', N'Merchant viewer', N'Sees the merchant''s dashboard, collections, payouts and statements'),
    (N'MERCHANT_MAKER', N'Merchant maker', N'Prepares payouts and bulk files, manages beneficiaries, flags suspense'),
    (N'MERCHANT_CHECKER', N'Merchant checker', N'Approves or rejects payouts and batches made by someone else'),
    (N'MERCHANT_ADMIN', N'Merchant administrator', N'Manages the merchant''s users, webhooks and API keys, and can also initiate payouts');

    INSERT INTO dbo.role (code, name, description, is_deleted, created_at, updated_at)
    SELECT s.code, s.name, s.description, 0, @now, @now FROM @role s
    WHERE NOT EXISTS (SELECT 1 FROM dbo.role r WHERE r.code = s.code);
    UPDATE r SET is_deleted = 0, updated_at = @now
    FROM dbo.role r JOIN @role s ON s.code = r.code WHERE r.is_deleted = 1;

    DECLARE @grant TABLE (role_code nvarchar(60) NOT NULL, permission_code nvarchar(80) NOT NULL,
                          PRIMARY KEY (role_code, permission_code));
    INSERT INTO @grant (role_code, permission_code) VALUES
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.merchant.view'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.collection.view'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.payout.view'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.ledger.view'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.report.view'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.merchant.edit'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.kyb.review'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.kyb.approve'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.merchant.sync'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.feature.manage'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.fee.manage'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.payout.fee_manage'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.payout.enable'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.suspense.work'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.suspense.resolve'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.webhook.resend'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.webhook.bulk_resend'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.provider.manage'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.route.manage'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.payout.upload'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.payout.status_query'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.beneficiary.manage'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.payout.webhook_resend'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.payout.webhook_bulk_resend'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.refund.propose'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.platform.propose'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.payout.approve'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.screening.review'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.ledger.adjust'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.float.fund'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.refund.approve'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.platform.approve'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.staff.manage'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.role.manage'),
    (N'BACKOFFICE_SUPER_ADMIN', N'backoffice.audit.view'),
    (N'BACKOFFICE_SUPER_ADMIN', N'REFERENCE_SYNC'),
    (N'BACKOFFICE_CEO', N'backoffice.merchant.view'),
    (N'BACKOFFICE_CEO', N'backoffice.collection.view'),
    (N'BACKOFFICE_CEO', N'backoffice.payout.view'),
    (N'BACKOFFICE_CEO', N'backoffice.ledger.view'),
    (N'BACKOFFICE_CEO', N'backoffice.report.view'),
    (N'BACKOFFICE_CEO', N'backoffice.audit.view'),
    (N'BACKOFFICE_COO', N'backoffice.merchant.view'),
    (N'BACKOFFICE_COO', N'backoffice.collection.view'),
    (N'BACKOFFICE_COO', N'backoffice.payout.view'),
    (N'BACKOFFICE_COO', N'backoffice.ledger.view'),
    (N'BACKOFFICE_COO', N'backoffice.report.view'),
    (N'BACKOFFICE_COO', N'backoffice.suspense.work'),
    (N'BACKOFFICE_COO', N'backoffice.suspense.resolve'),
    (N'BACKOFFICE_COO', N'backoffice.webhook.resend'),
    (N'BACKOFFICE_COO', N'backoffice.webhook.bulk_resend'),
    (N'BACKOFFICE_COO', N'backoffice.provider.manage'),
    (N'BACKOFFICE_COO', N'backoffice.route.manage'),
    (N'BACKOFFICE_COO', N'backoffice.payout.upload'),
    (N'BACKOFFICE_COO', N'backoffice.payout.status_query'),
    (N'BACKOFFICE_COO', N'backoffice.beneficiary.manage'),
    (N'BACKOFFICE_COO', N'backoffice.payout.webhook_resend'),
    (N'BACKOFFICE_COO', N'backoffice.payout.webhook_bulk_resend'),
    (N'BACKOFFICE_COO', N'backoffice.refund.propose'),
    (N'BACKOFFICE_COO', N'backoffice.platform.propose'),
    (N'BACKOFFICE_CBO', N'backoffice.merchant.view'),
    (N'BACKOFFICE_CBO', N'backoffice.collection.view'),
    (N'BACKOFFICE_CBO', N'backoffice.payout.view'),
    (N'BACKOFFICE_CBO', N'backoffice.ledger.view'),
    (N'BACKOFFICE_CBO', N'backoffice.report.view'),
    (N'BACKOFFICE_CBO', N'backoffice.merchant.edit'),
    (N'BACKOFFICE_CBO', N'backoffice.kyb.review'),
    (N'BACKOFFICE_CBO', N'backoffice.kyb.approve'),
    (N'BACKOFFICE_CBO', N'backoffice.merchant.sync'),
    (N'BACKOFFICE_CBO', N'backoffice.feature.manage'),
    (N'BACKOFFICE_CBO', N'backoffice.fee.manage'),
    (N'BACKOFFICE_CBO', N'backoffice.payout.fee_manage'),
    (N'BACKOFFICE_CBO', N'backoffice.payout.enable'),
    (N'BACKOFFICE_FINANCE', N'backoffice.merchant.view'),
    (N'BACKOFFICE_FINANCE', N'backoffice.collection.view'),
    (N'BACKOFFICE_FINANCE', N'backoffice.payout.view'),
    (N'BACKOFFICE_FINANCE', N'backoffice.ledger.view'),
    (N'BACKOFFICE_FINANCE', N'backoffice.report.view'),
    (N'BACKOFFICE_FINANCE', N'backoffice.payout.approve'),
    (N'BACKOFFICE_FINANCE', N'backoffice.screening.review'),
    (N'BACKOFFICE_FINANCE', N'backoffice.ledger.adjust'),
    (N'BACKOFFICE_FINANCE', N'backoffice.float.fund'),
    (N'BACKOFFICE_FINANCE', N'backoffice.refund.approve'),
    (N'BACKOFFICE_FINANCE', N'backoffice.platform.propose'),
    (N'BACKOFFICE_FINANCE', N'backoffice.platform.approve'),
    (N'BACKOFFICE_ADMIN', N'backoffice.staff.manage'),
    (N'BACKOFFICE_ADMIN', N'backoffice.role.manage'),
    (N'BACKOFFICE_ADMIN', N'backoffice.audit.view'),
    (N'BACKOFFICE_PAYOUT', N'backoffice.merchant.view'),
    (N'BACKOFFICE_PAYOUT', N'backoffice.collection.view'),
    (N'BACKOFFICE_PAYOUT', N'backoffice.payout.view'),
    (N'BACKOFFICE_PAYOUT', N'backoffice.ledger.view'),
    (N'BACKOFFICE_PAYOUT', N'backoffice.report.view'),
    (N'BACKOFFICE_PAYOUT', N'backoffice.payout.upload'),
    (N'BACKOFFICE_PAYOUT', N'backoffice.payout.status_query'),
    (N'BACKOFFICE_PAYOUT', N'backoffice.beneficiary.manage'),
    (N'BACKOFFICE_COLLECTIONS', N'backoffice.merchant.view'),
    (N'BACKOFFICE_COLLECTIONS', N'backoffice.collection.view'),
    (N'BACKOFFICE_COLLECTIONS', N'backoffice.payout.view'),
    (N'BACKOFFICE_COLLECTIONS', N'backoffice.ledger.view'),
    (N'BACKOFFICE_COLLECTIONS', N'backoffice.report.view'),
    (N'BACKOFFICE_COLLECTIONS', N'backoffice.suspense.work'),
    (N'BACKOFFICE_COLLECTIONS', N'backoffice.suspense.resolve'),
    (N'BACKOFFICE_COLLECTIONS', N'backoffice.webhook.resend'),
    (N'BACKOFFICE_ONBOARDING', N'backoffice.merchant.view'),
    (N'BACKOFFICE_ONBOARDING', N'backoffice.collection.view'),
    (N'BACKOFFICE_ONBOARDING', N'backoffice.payout.view'),
    (N'BACKOFFICE_ONBOARDING', N'backoffice.ledger.view'),
    (N'BACKOFFICE_ONBOARDING', N'backoffice.report.view'),
    (N'BACKOFFICE_ONBOARDING', N'backoffice.merchant.edit'),
    (N'BACKOFFICE_ONBOARDING', N'backoffice.kyb.review'),
    (N'BACKOFFICE_ONBOARDING', N'backoffice.merchant.sync'),
    (N'MERCHANT_VIEWER', N'merchant.dashboard.view'),
    (N'MERCHANT_VIEWER', N'merchant.collection.view'),
    (N'MERCHANT_VIEWER', N'merchant.payout.view'),
    (N'MERCHANT_VIEWER', N'merchant.statement.view'),
    (N'MERCHANT_MAKER', N'merchant.dashboard.view'),
    (N'MERCHANT_MAKER', N'merchant.collection.view'),
    (N'MERCHANT_MAKER', N'merchant.payout.view'),
    (N'MERCHANT_MAKER', N'merchant.statement.view'),
    (N'MERCHANT_MAKER', N'merchant.payout.create'),
    (N'MERCHANT_MAKER', N'merchant.payout.upload'),
    (N'MERCHANT_MAKER', N'merchant.beneficiary.manage'),
    (N'MERCHANT_MAKER', N'merchant.suspense.flag'),
    (N'MERCHANT_CHECKER', N'merchant.dashboard.view'),
    (N'MERCHANT_CHECKER', N'merchant.collection.view'),
    (N'MERCHANT_CHECKER', N'merchant.payout.view'),
    (N'MERCHANT_CHECKER', N'merchant.statement.view'),
    (N'MERCHANT_CHECKER', N'merchant.payout.approve'),
    (N'MERCHANT_ADMIN', N'merchant.dashboard.view'),
    (N'MERCHANT_ADMIN', N'merchant.collection.view'),
    (N'MERCHANT_ADMIN', N'merchant.payout.view'),
    (N'MERCHANT_ADMIN', N'merchant.statement.view'),
    (N'MERCHANT_ADMIN', N'merchant.user.manage'),
    (N'MERCHANT_ADMIN', N'merchant.webhook.manage'),
    (N'MERCHANT_ADMIN', N'merchant.apikey.manage'),
    (N'MERCHANT_ADMIN', N'merchant.suspense.flag');

    INSERT INTO dbo.role_permission (role_id, permission_id, is_deleted, created_at, updated_at)
    SELECT r.id, p.id, 0, @now, @now
    FROM @grant g
    JOIN dbo.role r ON r.code = g.role_code
    JOIN dbo.permission p ON p.code = g.permission_code
    WHERE NOT EXISTS (SELECT 1 FROM dbo.role_permission rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);
    UPDATE rp SET is_deleted = 0, updated_at = @now
    FROM dbo.role_permission rp
    JOIN dbo.role r ON r.id = rp.role_id
    JOIN dbo.permission p ON p.id = rp.permission_id
    JOIN @grant g ON g.role_code = r.code AND g.permission_code = p.code
    WHERE rp.is_deleted = 1;

    ------------------------------------------------------------------------------------------------------
    -- Products: psp is the KYB row; PSP_COLLECTION and PSP_PAYOUT are a merchant's features
    ------------------------------------------------------------------------------------------------------
    INSERT INTO dbo.product (code, name, status, is_deleted, created_at, updated_at)
    SELECT s.code, s.name, N'ACTIVE', 0, @now, @now
    FROM (VALUES (N'psp', N'PSP merchant'), (N'PSP_COLLECTION', N'PSP Collection'), (N'PSP_PAYOUT', N'PSP Payout')) s (code, name)
    WHERE NOT EXISTS (SELECT 1 FROM dbo.product p WHERE p.code = s.code);

    ------------------------------------------------------------------------------------------------------
    -- Back-office users (user_type STAFF), each with one platform-wide role. Dummy names: change them later.
    ------------------------------------------------------------------------------------------------------
    DECLARE @staff TABLE (username nvarchar(60) PRIMARY KEY, first_name nvarchar(80), last_name nvarchar(80),
                          email nvarchar(254), phone_number nvarchar(15), role_code nvarchar(60));
    INSERT INTO @staff (username, first_name, last_name, email, phone_number, role_code) VALUES
    (N'super.admin',  N'Super',       N'Admin',   N'super.admin@stride.example',  N'254700000101', N'BACKOFFICE_SUPER_ADMIN'),
    (N'super.admin2', N'Super',       N'Admin2',  N'super.admin2@stride.example', N'254700000102', N'BACKOFFICE_SUPER_ADMIN'),
    (N'ceo',          N'Chief',       N'Exec',    N'ceo@stride.example',          N'254700000103', N'BACKOFFICE_CEO'),
    (N'coo',          N'Chief',       N'Ops',     N'coo@stride.example',          N'254700000104', N'BACKOFFICE_COO'),
    (N'cbo',          N'Chief',       N'Business',N'cbo@stride.example',          N'254700000105', N'BACKOFFICE_CBO'),
    (N'finance',      N'Finance',     N'Lead',    N'finance@stride.example',      N'254700000106', N'BACKOFFICE_FINANCE'),
    (N'admin',        N'System',      N'Admin',   N'admin@stride.example',        N'254700000107', N'BACKOFFICE_ADMIN'),
    (N'payouts',      N'Payouts',     N'Officer', N'payouts@stride.example',      N'254700000108', N'BACKOFFICE_PAYOUT'),
    (N'collections',  N'Collections', N'Officer', N'collections@stride.example',  N'254700000109', N'BACKOFFICE_COLLECTIONS'),
    (N'onboarding',   N'Onboarding',  N'Officer', N'onboarding@stride.example',   N'254700000110', N'BACKOFFICE_ONBOARDING');

    INSERT INTO dbo.person (first_name, last_name, phone_number, email, is_deleted, is_email_verified)
    SELECT s.first_name, s.last_name, s.phone_number, s.email, 0, 1 FROM @staff s
    WHERE NOT EXISTS (SELECT 1 FROM dbo.person p WHERE p.email = s.email);

    INSERT INTO dbo.user_account (person_id, username, password_hash, password_change_required, mfa_enabled,
                                  status, user_type, is_deleted, created_at, updated_at)
    SELECT p.id, s.username, @password_hash, 1, 0, N'ACTIVE', N'STAFF', 0, @now, @now
    FROM @staff s JOIN dbo.person p ON p.email = s.email
    WHERE NOT EXISTS (SELECT 1 FROM dbo.user_account a WHERE a.username = s.username);

    INSERT INTO dbo.role_assignment (role_id, user_account_id, organisation_id, is_deleted, created_at, updated_at)
    SELECT r.id, a.id, NULL, 0, @now, @now
    FROM @staff s
    JOIN dbo.user_account a ON a.username = s.username
    JOIN dbo.role r ON r.code = s.role_code
    WHERE NOT EXISTS (SELECT 1 FROM dbo.role_assignment ra
                      WHERE ra.role_id = r.id AND ra.user_account_id = a.id AND ra.organisation_id IS NULL
                        AND ra.is_deleted = 0);

    -- Finance checks the signed FINANCE_TEAM role (GLOBAL scope), not BACKOFFICE_FINANCE. Three users hold it, so
    -- the person who proposes (an adjustment, a platform payment, a refund) is never the only one who can approve.
    INSERT INTO dbo.role_assignment (role_id, user_account_id, organisation_id, is_deleted, created_at, updated_at)
    SELECT r.id, a.id, NULL, 0, @now, @now
    FROM dbo.user_account a
    JOIN dbo.role r ON r.code = N'FINANCE_TEAM'
    WHERE a.username IN (N'finance', N'super.admin', N'super.admin2')
      AND NOT EXISTS (SELECT 1 FROM dbo.role_assignment ra
                      WHERE ra.role_id = r.id AND ra.user_account_id = a.id AND ra.organisation_id IS NULL
                        AND ra.is_deleted = 0);

    ------------------------------------------------------------------------------------------------------
    -- Organisations, at fixed ids: 1 Stride (the platform), 2 Buysimu (the first merchant)
    ------------------------------------------------------------------------------------------------------
    DECLARE @org TABLE (id bigint PRIMARY KEY, trading_name nvarchar(150), legal_name nvarchar(150),
                        organisation_type nvarchar(30), registration_number nvarchar(40), tax_number nvarchar(20),
                        email nvarchar(254), phone_number nvarchar(15), website nvarchar(255),
                        address_line1 nvarchar(150), city nvarchar(80));
    INSERT INTO @org VALUES
    (1, N'Stride',  N'Stride Payments Limited', N'PRIVATE_COMPANY', N'PVT-STRIDE0001',  N'P000000001A',
        N'info@stride.example',  N'254700000001', NULL, N'Nairobi', N'Nairobi'),
    (2, N'Buysimu', N'Buysimu Limited',         N'PRIVATE_COMPANY', N'PVT-BUYSIMU0001', N'P000000002B',
        N'info@buysimu.example', N'254700000002', NULL, N'Nairobi', N'Nairobi');

    IF EXISTS (SELECT 1 FROM dbo.organisation o JOIN @org s ON s.id = o.id
               WHERE o.registration_number <> s.registration_number)
        THROW 50003, N'Organisation id 1 or 2 already belongs to another organisation. The prod seeds need them for Stride and Buysimu: stop and check the database.', 1;
    IF EXISTS (SELECT 1 FROM dbo.organisation o JOIN @org s ON s.registration_number = o.registration_number
               WHERE o.country_id = @ke_country_id AND o.id <> s.id)
        THROW 50004, N'Stride''s or Buysimu''s registration number is already used by an organisation with a different id.', 1;

    SET IDENTITY_INSERT dbo.organisation ON;
    INSERT INTO dbo.organisation (id, legal_name, trading_name, organisation_type, registration_number, tax_number,
                                  email, phone_number, website, country_id, status, is_deleted, created_at, updated_at)
    SELECT s.id, s.legal_name, s.trading_name, s.organisation_type, s.registration_number, s.tax_number,
           s.email, s.phone_number, s.website, @ke_country_id, N'ACTIVE', 0, @now, @now
    FROM @org s
    WHERE NOT EXISTS (SELECT 1 FROM dbo.organisation o WHERE o.id = s.id);
    SET IDENTITY_INSERT dbo.organisation OFF;

    INSERT INTO dbo.organisation_address (organisation_id, address_type, address_line1, city, country_id,
                                          is_deleted, created_at, updated_at)
    SELECT s.id, N'REGISTERED', s.address_line1, s.city, @ke_country_id, 0, @now, @now
    FROM @org s
    WHERE NOT EXISTS (SELECT 1 FROM dbo.organisation_address oa
                      WHERE oa.organisation_id = s.id AND oa.address_type = N'REGISTERED');

    -- Buysimu only: KYB approved (psp/MERCHANT) and both features on. A live API client needs an ACTIVE psp row
    -- and at least one ACTIVE feature (ClientCredentialService). Stride gets no product rows: it isn't a merchant.
    INSERT INTO dbo.organisation_product (organisation_id, product_id, product_role, status, status_description,
                                          is_deleted, created_at, updated_at)
    SELECT 2, p.id, N'MERCHANT', N'ACTIVE', NULL, 0, @now, @now
    FROM dbo.product p
    WHERE p.code IN (N'psp', N'PSP_COLLECTION', N'PSP_PAYOUT')
      AND NOT EXISTS (SELECT 1 FROM dbo.organisation_product op
                      WHERE op.organisation_id = 2 AND op.product_id = p.id);

    -- Who captured Buysimu. A later KYB decision needs this row for its maker-checker rule.
    INSERT INTO dbo.audit_log (user_account_id, organisation_id, action, entity_type, entity_id, new_values, created_at)
    SELECT a.id, 2, N'MERCHANT_CREATED', N'organisation', 2, N'{"id":2,"status":"PENDING"}', @now
    FROM dbo.user_account a
    WHERE a.username = N'onboarding'
      AND NOT EXISTS (SELECT 1 FROM dbo.audit_log l
                      WHERE l.entity_type = N'organisation' AND l.entity_id = 2 AND l.action = N'MERCHANT_CREATED');

    -- Buysimu's director (dummy).
    INSERT INTO dbo.person (first_name, last_name, id_type, id_number, id_country_code, id_country_id,
                            phone_number, email, is_deleted)
    SELECT N'Buysimu', N'Director', N'NATIONAL_ID', N'00000001', N'KE', @ke_country_id,
           N'254700000201', N'director@buysimu.example', 0
    WHERE NOT EXISTS (SELECT 1 FROM dbo.person p WHERE p.email = N'director@buysimu.example');

    INSERT INTO dbo.organisation_person (organisation_id, person_id, relationship, position_title,
                                         is_deleted, created_at, updated_at)
    SELECT 2, p.id, N'DIRECTOR', N'Director', 0, @now, @now
    FROM dbo.person p
    WHERE p.email = N'director@buysimu.example'
      AND NOT EXISTS (SELECT 1 FROM dbo.organisation_person op
                      WHERE op.organisation_id = 2 AND op.person_id = p.id AND op.relationship = N'DIRECTOR');

    ------------------------------------------------------------------------------------------------------
    -- Buysimu's users (user_type MERCHANT): an ACTIVE link to Buysimu and a role scoped to it. Dummy names.
    ------------------------------------------------------------------------------------------------------
    DECLARE @merchant_user TABLE (username nvarchar(60) PRIMARY KEY, first_name nvarchar(80), last_name nvarchar(80),
                                  email nvarchar(254), phone_number nvarchar(15), job_title nvarchar(80),
                                  role_code nvarchar(60));
    INSERT INTO @merchant_user VALUES
    (N'buysimu.admin',   N'Buysimu', N'Admin',   N'admin@buysimu.example',   N'254700000301', N'Director',        N'MERCHANT_ADMIN'),
    (N'buysimu.maker',   N'Buysimu', N'Maker',   N'maker@buysimu.example',   N'254700000302', N'Finance officer', N'MERCHANT_MAKER'),
    (N'buysimu.checker', N'Buysimu', N'Checker', N'checker@buysimu.example', N'254700000303', N'Finance manager', N'MERCHANT_CHECKER'),
    (N'buysimu.viewer',  N'Buysimu', N'Viewer',  N'viewer@buysimu.example',  N'254700000304', N'Accountant',      N'MERCHANT_VIEWER');

    INSERT INTO dbo.person (first_name, last_name, phone_number, email, is_deleted, is_email_verified)
    SELECT u.first_name, u.last_name, u.phone_number, u.email, 0, 1 FROM @merchant_user u
    WHERE NOT EXISTS (SELECT 1 FROM dbo.person p WHERE p.email = u.email);

    INSERT INTO dbo.user_account (person_id, username, password_hash, password_change_required, mfa_enabled,
                                  status, user_type, is_deleted, created_at, updated_at)
    SELECT p.id, u.username, @password_hash, 1, 0, N'ACTIVE', N'MERCHANT', 0, @now, @now
    FROM @merchant_user u JOIN dbo.person p ON p.email = u.email
    WHERE NOT EXISTS (SELECT 1 FROM dbo.user_account a WHERE a.username = u.username);

    INSERT INTO dbo.organisation_user (organisation_id, user_account_id, job_title, status,
                                       is_deleted, created_at, updated_at)
    SELECT 2, a.id, u.job_title, N'ACTIVE', 0, @now, @now
    FROM @merchant_user u
    JOIN dbo.user_account a ON a.username = u.username
    WHERE NOT EXISTS (SELECT 1 FROM dbo.organisation_user ou
                      WHERE ou.organisation_id = 2 AND ou.user_account_id = a.id);

    INSERT INTO dbo.role_assignment (role_id, user_account_id, organisation_id, is_deleted, created_at, updated_at)
    SELECT r.id, a.id, 2, 0, @now, @now
    FROM @merchant_user u
    JOIN dbo.user_account a ON a.username = u.username
    JOIN dbo.role r ON r.code = u.role_code
    WHERE NOT EXISTS (SELECT 1 FROM dbo.role_assignment ra
                      WHERE ra.role_id = r.id AND ra.user_account_id = a.id AND ra.organisation_id = 2
                        AND ra.is_deleted = 0);

    COMMIT TRANSACTION;
    PRINT N'Identity prod seed applied.';
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO

-- Copy these two values into the Collection and Payout prod seeds (@KesCurrencyId, @KeCountryId).
SELECT (SELECT id FROM dbo.currency WHERE currency_code = N'KES') AS KesCurrencyId,
       (SELECT id FROM dbo.country WHERE country_code = N'KE' AND is_deleted = 0) AS KeCountryId;

SELECT o.id AS organisation_id, o.trading_name, o.status,
       STRING_AGG(CONCAT(p.code, N'=', op.status), N', ') AS products
FROM dbo.organisation o
LEFT JOIN dbo.organisation_product op ON op.organisation_id = o.id AND op.is_deleted = 0
LEFT JOIN dbo.product p ON p.id = op.product_id
WHERE o.id IN (1, 2)
GROUP BY o.id, o.trading_name, o.status;
GO
