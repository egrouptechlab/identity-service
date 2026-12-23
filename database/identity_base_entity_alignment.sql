-- Aligns the identity database with the entity model payout and collection use (2026-12-23).
-- Run it after identity_common_columns.sql and BEFORE deploying the build that maps status as an enum.
--
-- 1. Checks every status. Each table's status column now maps to an enum, and a row holding any other
--    value would fail to load. If any table holds an unexpected status, the script stops, lists each
--    table, value and row count, and changes nothing: fix those rows (or widen the enum), then re-run.
-- 2. Every table has both created_at and updated_at. Adds updated_at to audit_log and
--    identity_outbox_event (existing rows get their created_at), and created_at and updated_at to
--    customer_profile (existing rows get their registered_at).
--
-- version_number columns are left in place: the code no longer maps them, and their DEFAULT 0 keeps
-- inserts working. They can be dropped later.
--
-- No USE statement: connect to the intended identity database first (identity, identity_dev, ...).
-- It stops before changing anything if that database has no user_account table.
-- Safe to run more than once: each step checks whether it is already done. Everything happens in one
-- transaction, so an error changes nothing.
SET XACT_ABORT ON;
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET NOCOUNT ON;
GO

BEGIN TRY
    IF OBJECT_ID(N'dbo.user_account', N'U') IS NULL
        THROW 50001, 'dbo.user_account not found: connect to the identity database before running this script.', 1;

    BEGIN TRANSACTION;

    /* ---- 1. Every stored status must be one its entity's enum allows ---- */
    IF OBJECT_ID(N'tempdb..#allowed') IS NOT NULL DROP TABLE #allowed;
    IF OBJECT_ID(N'tempdb..#unexpected') IS NOT NULL DROP TABLE #unexpected;
    CREATE TABLE #allowed (table_name sysname NOT NULL, status nvarchar(30) NOT NULL);
    CREATE TABLE #unexpected (table_name sysname NOT NULL, status nvarchar(100) NULL, row_count bigint NOT NULL);

    INSERT INTO #allowed (table_name, status)
    SELECT t.name, s.status   -- ActiveStatus
    FROM (VALUES (N'person'), (N'role'), (N'permission'), (N'role_assignment'), (N'country'), (N'currency'),
                 (N'product'), (N'organisation_address'), (N'organisation_person'), (N'kyc_check'),
                 (N'customer_email_verification')) AS t(name)
    CROSS JOIN (VALUES (N'ACTIVE'), (N'INACTIVE')) AS s(status)
    UNION ALL SELECT N'user_account', s.status          -- AccountStatus
        FROM (VALUES (N'PENDING'), (N'ACTIVE'), (N'SUSPENDED')) AS s(status)
    UNION ALL SELECT N'organisation_user', s.status     -- MerchantUserStatus
        FROM (VALUES (N'ACTIVE'), (N'SUSPENDED')) AS s(status)
    UNION ALL SELECT N'organisation', s.status          -- OrganisationStatus
        FROM (VALUES (N'PENDING'), (N'ACTIVE'), (N'SUSPENDED'), (N'CLOSED')) AS s(status)
    UNION ALL SELECT N'organisation_product', s.status  -- OrganisationProductStatus
        FROM (VALUES (N'PENDING'), (N'ACTIVE'), (N'SUSPENDED'), (N'REJECTED')) AS s(status)
    UNION ALL SELECT N'api_client', s.status            -- ApiClientStatus
        FROM (VALUES (N'ACTIVE'), (N'SUSPENDED'), (N'REVOKED')) AS s(status)
    UNION ALL SELECT N'kyc_document', s.status          -- DocumentStatus
        FROM (VALUES (N'UPLOADED'), (N'ACCEPTED'), (N'REJECTED')) AS s(status)
    UNION ALL SELECT N'staff_channel_access', s.status  -- ChannelAccessStatus
        FROM (VALUES (N'ACTIVE'), (N'BLOCKED')) AS s(status);

    DECLARE @table sysname, @sql nvarchar(max), @message nvarchar(max);
    DECLARE status_tables CURSOR LOCAL FAST_FORWARD FOR SELECT DISTINCT table_name FROM #allowed;
    OPEN status_tables;
    FETCH NEXT FROM status_tables INTO @table;
    WHILE @@FETCH_STATUS = 0
    BEGIN
        IF OBJECT_ID(N'dbo.' + @table, N'U') IS NULL
        BEGIN
            SET @message = N'Table dbo.' + @table + N' is missing. Run identity_mssql_patch.sql and identity_common_columns.sql first.';
            THROW 50002, @message, 1;
        END;
        SET @sql = N'INSERT INTO #unexpected (table_name, status, row_count) '
            + N'SELECT @name, status, COUNT_BIG(*) FROM dbo.' + QUOTENAME(@table) + N' '
            + N'WHERE status IS NULL OR status NOT IN (SELECT a.status FROM #allowed AS a WHERE a.table_name = @name) '
            + N'GROUP BY status;';
        EXEC sys.sp_executesql @sql, N'@name sysname', @name = @table;
        FETCH NEXT FROM status_tables INTO @table;
    END;
    CLOSE status_tables;
    DEALLOCATE status_tables;

    IF EXISTS (SELECT 1 FROM #unexpected)
    BEGIN
        SELECT @message = N'Unexpected status values; nothing was changed. Fix these rows, then re-run: '
            + STRING_AGG(CONVERT(nvarchar(max), table_name + N'.status = ' + COALESCE(N'''' + status + N'''', N'NULL')
                + N' (' + CONVERT(nvarchar(20), row_count) + N' rows)'), N'; ')
        FROM #unexpected;
        THROW 50003, @message, 1;
    END;

    /* ---- 2. Both timestamps on every table ---- */
    IF COL_LENGTH(N'dbo.audit_log', N'updated_at') IS NULL
    BEGIN
        EXEC (N'ALTER TABLE dbo.audit_log ADD updated_at datetime2(0) NOT NULL CONSTRAINT df_audit_log_updated_at DEFAULT SYSUTCDATETIME();');
        EXEC (N'UPDATE dbo.audit_log SET updated_at = created_at;');
    END;

    IF COL_LENGTH(N'dbo.identity_outbox_event', N'updated_at') IS NULL
    BEGIN
        EXEC (N'ALTER TABLE dbo.identity_outbox_event ADD updated_at datetime2(3) NOT NULL CONSTRAINT df_identity_outbox_event_updated_at DEFAULT SYSUTCDATETIME();');
        EXEC (N'UPDATE dbo.identity_outbox_event SET updated_at = created_at;');
    END;

    IF COL_LENGTH(N'dbo.customer_profile', N'created_at') IS NULL
    BEGIN
        EXEC (N'ALTER TABLE dbo.customer_profile ADD created_at datetime2(0) NOT NULL CONSTRAINT df_customer_profile_created_at DEFAULT SYSUTCDATETIME();');
        EXEC (N'UPDATE dbo.customer_profile SET created_at = registered_at;');
    END;
    IF COL_LENGTH(N'dbo.customer_profile', N'updated_at') IS NULL
    BEGIN
        EXEC (N'ALTER TABLE dbo.customer_profile ADD updated_at datetime2(0) NOT NULL CONSTRAINT df_customer_profile_updated_at DEFAULT SYSUTCDATETIME();');
        EXEC (N'UPDATE dbo.customer_profile SET updated_at = created_at;');
    END;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO

PRINT N'identity_base_entity_alignment: OK';
GO
