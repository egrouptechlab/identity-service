-- Adds the common columns every business table has (BaseEntity): created_at, updated_at, status and
-- status_description. Run it after identity_mssql_patch.sql, which creates two of these tables, and
-- before deploying the code that maps the columns.
--
-- Safe to rerun: it only adds columns that are missing, and never changes an existing value.
-- Existing rows become ACTIVE. Where a table never had timestamps, existing rows get the time this
-- script ran, as their real dates were not recorded. Defaults keep other writers' inserts working.
--
-- Not included: audit_log and identity_outbox_event (log and queue rows have no status), and
-- customer_profile (keyed by user_account_id).
USE [identity];
GO
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET XACT_ABORT ON;
GO
BEGIN TRY
    BEGIN TRANSACTION;

    DECLARE @table sysname, @sql nvarchar(max), @message nvarchar(400);
    DECLARE common_tables CURSOR LOCAL FAST_FORWARD FOR
        SELECT name FROM (VALUES (N'person'), (N'role'), (N'permission'), (N'role_assignment'), (N'country'),
                                 (N'currency'), (N'organisation_address'), (N'organisation_person'), (N'kyc_check'),
                                 (N'staff_channel_access'), (N'customer_email_verification')) AS common(name);
    OPEN common_tables;
    FETCH NEXT FROM common_tables INTO @table;
    WHILE @@FETCH_STATUS = 0
    BEGIN
        IF OBJECT_ID(N'dbo.' + @table, N'U') IS NULL
        BEGIN
            SET @message = N'Table dbo.' + @table + N' is missing. Check the database name and run identity_mssql_patch.sql first.';
            THROW 50001, @message, 1;
        END;

        SET @sql = N'';
        IF COL_LENGTH(N'dbo.' + @table, N'created_at') IS NULL
            SET @sql += N'ALTER TABLE dbo.' + QUOTENAME(@table) + N' ADD created_at datetime2(0) NOT NULL CONSTRAINT '
                + QUOTENAME(N'df_' + @table + N'_created_at') + N' DEFAULT SYSUTCDATETIME();';
        IF COL_LENGTH(N'dbo.' + @table, N'updated_at') IS NULL
            SET @sql += N'ALTER TABLE dbo.' + QUOTENAME(@table) + N' ADD updated_at datetime2(0) NOT NULL CONSTRAINT '
                + QUOTENAME(N'df_' + @table + N'_updated_at') + N' DEFAULT SYSUTCDATETIME();';
        IF COL_LENGTH(N'dbo.' + @table, N'status') IS NULL
            SET @sql += N'ALTER TABLE dbo.' + QUOTENAME(@table) + N' ADD status nvarchar(30) NOT NULL CONSTRAINT '
                + QUOTENAME(N'df_' + @table + N'_status') + N' DEFAULT N''ACTIVE'';';
        IF COL_LENGTH(N'dbo.' + @table, N'status_description') IS NULL
            SET @sql += N'ALTER TABLE dbo.' + QUOTENAME(@table) + N' ADD status_description nvarchar(255) NULL;';
        IF @sql <> N''
            EXEC sp_executesql @sql;

        FETCH NEXT FROM common_tables INTO @table;
    END;
    CLOSE common_tables;
    DEALLOCATE common_tables;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO

-- Check: every table BaseEntity maps, with any common column it still lacks. No rows means it worked.
SELECT expected.table_name, needed.column_name AS missing_column
FROM (VALUES (N'person'), (N'role'), (N'permission'), (N'role_assignment'), (N'country'), (N'currency'),
             (N'organisation_address'), (N'organisation_person'), (N'kyc_check'), (N'staff_channel_access'),
             (N'customer_email_verification'), (N'organisation'), (N'organisation_user'), (N'organisation_product'),
             (N'api_client'), (N'user_account'), (N'product'), (N'kyc_document')) AS expected(table_name)
CROSS JOIN (VALUES (N'id'), (N'created_at'), (N'updated_at'), (N'status'), (N'status_description')) AS needed(column_name)
WHERE COL_LENGTH(N'dbo.' + expected.table_name, needed.column_name) IS NULL
ORDER BY expected.table_name, needed.column_name;
GO
