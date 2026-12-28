-- Local and test seed for the identity database: the full role and permission catalogue, back-office
-- users (two super admins and one user for each other back-office role), and six merchants with users.
--
-- NEVER run this against production: every seeded account shares one known password.
--
--   Password for every seeded account: Stride#Local2026
--
-- Run it after the base identity schema and database/identity_mssql_patch.sql. It can be run
-- again: rows that already exist (matched by code, username, email or registration number) are left as they
-- are, and a soft-deleted role, permission or grant from this catalogue is restored.
--
-- Roles and grants mirror the portal's catalogue (payments-admin-dashboard src/lib/auth/catalog.ts), with one
-- addition: BACKOFFICE_SUPER_ADMIN also holds REFERENCE_SYNC, so a super admin can deliver countries and currencies.
-- Existing roles outside the catalogue (STAFF_ADMIN, the *_TEAM roles, legacy roles) are not touched.
--
-- Merchants, by state:
--   Buysimu, Test1, Test2 (Uganda), Test5  KYB approved (organisation and KYB ACTIVE)
--   Test3                                  captured, KYB pending
--   Test4                                  KYB rejected
-- Merchant features (Collection, Payout) are not switched on; do that from the portal so they sync.
-- Seeded merchants are not sent to Collection, Payout or Finance: deliver KE and UG from Administration ->
-- Reference data, then edit a merchant (or approve one) to send it.
USE [identity_dev];
GO
-- The filtered unique indexes on person, organisation and user_account need these options to accept writes.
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
BEGIN TRY
    BEGIN TRANSACTION;

    IF COL_LENGTH(N'dbo.user_account', N'user_type') IS NULL
       OR COL_LENGTH(N'dbo.role_assignment', N'organisation_id') IS NULL
       OR COL_LENGTH(N'dbo.organisation_product', N'product_role') IS NULL
        THROW 50001, N'Run database/identity_mssql_patch.sql before this seed.', 1;
    IF (SELECT COUNT(*) FROM dbo.country WHERE country_code IN (N'KE', N'UG') AND is_deleted = 0) < 2
        THROW 50002, N'Countries KE and UG are missing: run database/identity_mssql_patch.sql first.', 1;

    DECLARE @now datetime2(0) = SYSUTCDATETIME();
    DECLARE @password_hash nvarchar(255) = N'$2a$10$3GVJi1M2REi00VpJe/eYfuq72MALI4OfhtlROiz6cd.lLDBAP2tym';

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
    (N'MERCHANT_ADMIN', N'merchant.suspense.flag'),
    (N'MERCHANT_ADMIN', N'merchant.payout.create');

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
    -- Products a merchant needs (the patch normally adds them)
    ------------------------------------------------------------------------------------------------------
    INSERT INTO dbo.product (code, name, status, is_deleted, created_at, updated_at)
    SELECT s.code, s.name, N'ACTIVE', 0, @now, @now
    FROM (VALUES (N'psp', N'PSP merchant'), (N'PSP_COLLECTION', N'PSP Collection'), (N'PSP_PAYOUT', N'PSP Payout')) s (code, name)
    WHERE NOT EXISTS (SELECT 1 FROM dbo.product p WHERE p.code = s.code);

    ------------------------------------------------------------------------------------------------------
    -- Back-office users (user_type STAFF), each with one platform-wide role
    ------------------------------------------------------------------------------------------------------
    DECLARE @staff TABLE (username nvarchar(60) PRIMARY KEY, first_name nvarchar(80), last_name nvarchar(80),
                          email nvarchar(254), phone_number nvarchar(15), role_code nvarchar(60));
    INSERT INTO @staff (username, first_name, last_name, email, phone_number, role_code) VALUES
    (N'super.admin', N'Amina', N'Otieno', N'super.admin@stride.example', N'254790000101', N'BACKOFFICE_SUPER_ADMIN'),
    (N'super.admin2', N'Brian', N'Mutua', N'super.admin2@stride.example', N'254790000102', N'BACKOFFICE_SUPER_ADMIN'),
    (N'ceo', N'Grace', N'Wambui', N'ceo@stride.example', N'254790000103', N'BACKOFFICE_CEO'),
    (N'coo', N'Daniel', N'Kiprono', N'coo@stride.example', N'254790000104', N'BACKOFFICE_COO'),
    (N'cbo', N'Faith', N'Achieng', N'cbo@stride.example', N'254790000105', N'BACKOFFICE_CBO'),
    (N'finance', N'Peter', N'Njoroge', N'finance@stride.example', N'254790000106', N'BACKOFFICE_FINANCE'),
    (N'admin', N'Mercy', N'Chebet', N'admin@stride.example', N'254790000107', N'BACKOFFICE_ADMIN'),
    (N'payouts', N'Kevin', N'Omondi', N'payouts@stride.example', N'254790000108', N'BACKOFFICE_PAYOUT'),
    (N'collections', N'Ruth', N'Nyambura', N'collections@stride.example', N'254790000109', N'BACKOFFICE_COLLECTIONS'),
    (N'onboarding', N'James', N'Mwangi', N'onboarding@stride.example', N'254790000110', N'BACKOFFICE_ONBOARDING');

    INSERT INTO dbo.person (first_name, last_name, phone_number, email, is_deleted, is_email_verified)
    SELECT s.first_name, s.last_name, s.phone_number, s.email, 0, 1 FROM @staff s
    WHERE NOT EXISTS (SELECT 1 FROM dbo.person p WHERE p.email = s.email);

    INSERT INTO dbo.user_account (person_id, username, password_hash, password_change_required, mfa_enabled,
                                  status, user_type, is_deleted, created_at, updated_at)
    SELECT p.id, s.username, @password_hash, 0, 0, N'ACTIVE', N'STAFF', 0, @now, @now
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

    ------------------------------------------------------------------------------------------------------
    -- Finance wallets: Finance checks the signed FINANCE_TEAM role (GLOBAL scope), not BACKOFFICE_FINANCE.
    -- Two different users hold it, so one can propose an allocation and the other can approve it.
    ------------------------------------------------------------------------------------------------------
    INSERT INTO dbo.role_assignment (role_id, user_account_id, organisation_id, is_deleted, created_at, updated_at)
    SELECT r.id, a.id, NULL, 0, @now, @now
    FROM dbo.user_account a
    JOIN dbo.role r ON r.code = N'FINANCE_TEAM'
    WHERE a.username IN (N'finance', N'super.admin', N'super.admin2')
      AND NOT EXISTS (SELECT 1 FROM dbo.role_assignment ra
                      WHERE ra.role_id = r.id AND ra.user_account_id = a.id AND ra.organisation_id IS NULL
                        AND ra.is_deleted = 0);

    ------------------------------------------------------------------------------------------------------
    -- Merchants: organisation, registered address, director and the KYB row (product psp, role MERCHANT)
    ------------------------------------------------------------------------------------------------------
    DECLARE @merchant TABLE (seq int NOT NULL, trading_name nvarchar(150), legal_name nvarchar(150), organisation_type nvarchar(30),
                             registration_number nvarchar(40) PRIMARY KEY, tax_number nvarchar(20), email nvarchar(254),
                             phone_number nvarchar(15), website nvarchar(255), country_code nchar(2),
                             status nvarchar(30), kyb_status nvarchar(30), kyb_status_description nvarchar(255),
                             address_line1 nvarchar(150), city nvarchar(80));
    INSERT INTO @merchant (seq, trading_name, legal_name, organisation_type, registration_number, tax_number, email,
                           phone_number, website, country_code, status, kyb_status, kyb_status_description,
                           address_line1, city) VALUES
    (1, N'Buysimu', N'Buysimu Limited', N'PRIVATE_COMPANY', N'PVT-SEED0001', N'P051000001A', N'info@buysimu.example', N'254791000101', N'https://buysimu.example', N'KE', N'ACTIVE', N'ACTIVE', NULL, N'Westlands Road', N'Nairobi'),
    (2, N'Test1', N'Test1 Limited', N'PRIVATE_COMPANY', N'PVT-SEED0002', N'P051000002B', N'info@test1.example', N'254791000102', NULL, N'KE', N'ACTIVE', N'ACTIVE', NULL, N'Moi Avenue', N'Mombasa'),
    (3, N'Test2', N'Test2 Uganda Limited', N'PRIVATE_COMPANY', N'UG-SEED0003', N'1000000003', N'info@test2.example', N'256791000103', NULL, N'UG', N'ACTIVE', N'ACTIVE', NULL, N'Kampala Road', N'Kampala'),
    (4, N'Test3', N'Test3 Enterprises', N'SOLE_PROPRIETORSHIP', N'BN-SEED0004', N'A000000004C', N'info@test3.example', N'254791000104', NULL, N'KE', N'PENDING', N'PENDING', NULL, N'Kenyatta Avenue', N'Nakuru'),
    (5, N'Test4', N'Test4 Partners', N'PARTNERSHIP', N'BN-SEED0005', N'A000000005D', N'info@test4.example', N'254791000105', NULL, N'KE', N'PENDING', N'REJECTED', N'Registration certificate does not match the business name.', N'Oginga Odinga Street', N'Kisumu'),
    (6, N'Test5', N'Test5 Public Limited', N'PUBLIC_COMPANY', N'PLC-SEED0006', N'P051000006E', N'info@test5.example', N'254791000106', N'https://test5.example', N'KE', N'ACTIVE', N'ACTIVE', NULL, N'Uganda Road', N'Eldoret');

    INSERT INTO dbo.organisation (legal_name, trading_name, organisation_type, registration_number, tax_number,
                                  email, phone_number, website, country_id, status, is_deleted, created_at, updated_at)
    SELECT m.legal_name, m.trading_name, m.organisation_type, m.registration_number, m.tax_number, m.email,
           m.phone_number, m.website, c.id, m.status, 0, @now, @now
    FROM @merchant m JOIN dbo.country c ON c.country_code = m.country_code
    WHERE NOT EXISTS (SELECT 1 FROM dbo.organisation o
                      WHERE o.country_id = c.id AND o.registration_number = m.registration_number)
    ORDER BY m.seq;

    INSERT INTO dbo.organisation_address (organisation_id, address_type, address_line1, city, country_id,
                                          is_deleted, created_at, updated_at)
    SELECT o.id, N'REGISTERED', m.address_line1, m.city, o.country_id, 0, @now, @now
    FROM @merchant m
    JOIN dbo.country c ON c.country_code = m.country_code
    JOIN dbo.organisation o ON o.country_id = c.id AND o.registration_number = m.registration_number
    WHERE NOT EXISTS (SELECT 1 FROM dbo.organisation_address oa
                      WHERE oa.organisation_id = o.id AND oa.address_type = N'REGISTERED');

    INSERT INTO dbo.organisation_product (organisation_id, product_id, product_role, status, status_description,
                                          is_deleted, created_at, updated_at)
    SELECT o.id, p.id, N'MERCHANT', m.kyb_status, m.kyb_status_description, 0, @now, @now
    FROM @merchant m
    JOIN dbo.country c ON c.country_code = m.country_code
    JOIN dbo.organisation o ON o.country_id = c.id AND o.registration_number = m.registration_number
    JOIN dbo.product p ON p.code = N'psp'
    WHERE NOT EXISTS (SELECT 1 FROM dbo.organisation_product op
                      WHERE op.organisation_id = o.id AND op.product_id = p.id);

    -- Who captured each merchant. A KYB decision needs this row for its maker-checker rule; onboarding can't
    -- approve KYB, so any approver may decide a seeded merchant.
    INSERT INTO dbo.audit_log (user_account_id, organisation_id, action, entity_type, entity_id, new_values, created_at)
    SELECT a.id, o.id, N'MERCHANT_CREATED', N'organisation', o.id,
           CONCAT(N'{"id":', o.id, N',"status":"PENDING"}'), o.created_at
    FROM @merchant m
    JOIN dbo.country c ON c.country_code = m.country_code
    JOIN dbo.organisation o ON o.country_id = c.id AND o.registration_number = m.registration_number
    JOIN dbo.user_account a ON a.username = N'onboarding'
    WHERE NOT EXISTS (SELECT 1 FROM dbo.audit_log l
                      WHERE l.entity_type = N'organisation' AND l.entity_id = o.id AND l.action = N'MERCHANT_CREATED');

    DECLARE @director TABLE (registration_number nvarchar(40) PRIMARY KEY, country_code nchar(2),
                             first_name nvarchar(80), last_name nvarchar(80), email nvarchar(254),
                             phone_number nvarchar(15), id_type nvarchar(30), id_number nvarchar(30));
    INSERT INTO @director (registration_number, country_code, first_name, last_name, email, phone_number,
                           id_type, id_number) VALUES
    (N'PVT-SEED0001', N'KE', N'Esther', N'Kariuki', N'esther.kariuki@buysimu.example', N'254791000201', N'NATIONAL_ID', N'30000001'),
    (N'PVT-SEED0002', N'KE', N'Samuel', N'Kibet', N'samuel.kibet@test1.example', N'254791000202', N'NATIONAL_ID', N'30000002'),
    (N'UG-SEED0003', N'UG', N'Joseph', N'Okello', N'joseph.okello@test2.example', N'256791000203', N'PASSPORT', N'UGP0000003'),
    (N'BN-SEED0004', N'KE', N'Lucy', N'Wanjiku', N'lucy.wanjiku@test3.example', N'254791000204', N'NATIONAL_ID', N'30000004'),
    (N'BN-SEED0005', N'KE', N'Paul', N'Ouma', N'paul.ouma@test4.example', N'254791000205', N'NATIONAL_ID', N'30000005'),
    (N'PLC-SEED0006', N'KE', N'Ann', N'Jepkosgei', N'ann.jepkosgei@test5.example', N'254791000206', N'NATIONAL_ID', N'30000006');

    INSERT INTO dbo.person (first_name, last_name, id_type, id_number, id_country_code, id_country_id,
                            phone_number, email, is_deleted)
    SELECT d.first_name, d.last_name, d.id_type, d.id_number, d.country_code, c.id, d.phone_number, d.email, 0
    FROM @director d JOIN dbo.country c ON c.country_code = d.country_code
    WHERE NOT EXISTS (SELECT 1 FROM dbo.person p WHERE p.email = d.email);

    INSERT INTO dbo.organisation_person (organisation_id, person_id, relationship, position_title,
                                         is_deleted, created_at, updated_at)
    SELECT o.id, p.id, N'DIRECTOR', N'Director', 0, @now, @now
    FROM @director d
    JOIN dbo.country c ON c.country_code = d.country_code
    JOIN dbo.organisation o ON o.country_id = c.id AND o.registration_number = d.registration_number
    JOIN dbo.person p ON p.email = d.email
    WHERE NOT EXISTS (SELECT 1 FROM dbo.organisation_person op
                      WHERE op.organisation_id = o.id AND op.person_id = p.id AND op.relationship = N'DIRECTOR');

    ------------------------------------------------------------------------------------------------------
    -- Merchant users (user_type MERCHANT): an ACTIVE link to their merchant and a role scoped to it
    ------------------------------------------------------------------------------------------------------
    DECLARE @merchant_user TABLE (registration_number nvarchar(40), username nvarchar(60) PRIMARY KEY,
                                  first_name nvarchar(80), last_name nvarchar(80), email nvarchar(254),
                                  phone_number nvarchar(15), job_title nvarchar(80), role_code nvarchar(60));
    INSERT INTO @merchant_user (registration_number, username, first_name, last_name, email, phone_number,
                                job_title, role_code) VALUES
    (N'PVT-SEED0001', N'buysimu.admin', N'Esther', N'Kariuki', N'esther.kariuki@buysimu.example', N'254791000201', N'Director', N'MERCHANT_ADMIN'),
    (N'PVT-SEED0001', N'buysimu.maker', N'John', N'Maina', N'john.maina@buysimu.example', N'254791000301', N'Finance officer', N'MERCHANT_MAKER'),
    (N'PVT-SEED0001', N'buysimu.checker', N'Irene', N'Wairimu', N'irene.wairimu@buysimu.example', N'254791000302', N'Finance manager', N'MERCHANT_CHECKER'),
    (N'PVT-SEED0001', N'buysimu.viewer', N'Victor', N'Odhiambo', N'victor.odhiambo@buysimu.example', N'254791000303', N'Accountant', N'MERCHANT_VIEWER'),
    (N'PVT-SEED0002', N'test1.admin', N'Samuel', N'Kibet', N'samuel.kibet@test1.example', N'254791000202', N'Director', N'MERCHANT_ADMIN'),
    (N'UG-SEED0003', N'test2.admin', N'Joseph', N'Okello', N'joseph.okello@test2.example', N'256791000203', N'Director', N'MERCHANT_ADMIN'),
    (N'PLC-SEED0006', N'test5.admin', N'Ann', N'Jepkosgei', N'ann.jepkosgei@test5.example', N'254791000206', N'Director', N'MERCHANT_ADMIN');

    INSERT INTO dbo.person (first_name, last_name, phone_number, email, is_deleted, is_email_verified)
    SELECT u.first_name, u.last_name, u.phone_number, u.email, 0, 1 FROM @merchant_user u
    WHERE NOT EXISTS (SELECT 1 FROM dbo.person p WHERE p.email = u.email);

    INSERT INTO dbo.user_account (person_id, username, password_hash, password_change_required, mfa_enabled,
                                  status, user_type, is_deleted, created_at, updated_at)
    SELECT p.id, u.username, @password_hash, 0, 0, N'ACTIVE', N'MERCHANT', 0, @now, @now
    FROM @merchant_user u JOIN dbo.person p ON p.email = u.email
    WHERE NOT EXISTS (SELECT 1 FROM dbo.user_account a WHERE a.username = u.username);

    INSERT INTO dbo.organisation_user (organisation_id, user_account_id, job_title, status,
                                       is_deleted, created_at, updated_at)
    SELECT o.id, a.id, u.job_title, N'ACTIVE', 0, @now, @now
    FROM @merchant_user u
    JOIN dbo.organisation o ON o.registration_number = u.registration_number
    JOIN dbo.user_account a ON a.username = u.username
    WHERE NOT EXISTS (SELECT 1 FROM dbo.organisation_user ou
                      WHERE ou.organisation_id = o.id AND ou.user_account_id = a.id);

    INSERT INTO dbo.role_assignment (role_id, user_account_id, organisation_id, is_deleted, created_at, updated_at)
    SELECT r.id, a.id, o.id, 0, @now, @now
    FROM @merchant_user u
    JOIN dbo.organisation o ON o.registration_number = u.registration_number
    JOIN dbo.user_account a ON a.username = u.username
    JOIN dbo.role r ON r.code = u.role_code
    WHERE NOT EXISTS (SELECT 1 FROM dbo.role_assignment ra
                      WHERE ra.role_id = r.id AND ra.user_account_id = a.id AND ra.organisation_id = o.id
                        AND ra.is_deleted = 0);

    COMMIT TRANSACTION;
    PRINT N'Identity seed applied.';
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
