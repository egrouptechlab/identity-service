-- Renames api_client.client_id to client_key: the public identifier an API client sends with its
-- secret to get an access token. Values, the unique index and everything else stay the same.
--
-- Run it after identity_mssql_patch.sql, together with deploying the code that maps client_key:
-- code from before the rename reads client_id, so API client sign-in and the API client screens
-- fail while the two don't match. Safe to rerun: it does nothing once the column is renamed.
--
-- To undo it: EXEC sp_rename N'dbo.api_client.client_key', N'client_id', N'COLUMN';
USE [identity];
GO
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET XACT_ABORT ON;
GO
BEGIN TRY
    BEGIN TRANSACTION;

    IF OBJECT_ID(N'dbo.api_client', N'U') IS NULL
        THROW 50001, N'Table dbo.api_client is missing. Check the database name.', 1;
    IF COL_LENGTH(N'dbo.api_client', N'client_id') IS NOT NULL AND COL_LENGTH(N'dbo.api_client', N'client_key') IS NOT NULL
        THROW 50002, N'dbo.api_client has both client_id and client_key. Resolve this by hand before renaming.', 1;

    IF COL_LENGTH(N'dbo.api_client', N'client_id') IS NOT NULL
        EXEC sp_rename N'dbo.api_client.client_id', N'client_key', N'COLUMN';

    -- The indexes follow the column by themselves; only their names are brought in line.
    IF EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'dbo.api_client') AND name = N'uq_api_client_client_id')
        EXEC sp_rename N'dbo.api_client.uq_api_client_client_id', N'uq_api_client_client_key', N'INDEX';
    IF EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'dbo.api_client') AND name = N'ix_api_client_client_id')
        EXEC sp_rename N'dbo.api_client.ix_api_client_client_id', N'ix_api_client_client_key', N'INDEX';

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO

-- Check: exactly one row, client_key, and is_unique = 1.
SELECT c.name AS column_name, i.name AS index_name, i.is_unique
FROM sys.columns c
LEFT JOIN sys.index_columns ic ON ic.object_id = c.object_id AND ic.column_id = c.column_id AND ic.key_ordinal = 1
LEFT JOIN sys.indexes i ON i.object_id = ic.object_id AND i.index_id = ic.index_id
WHERE c.object_id = OBJECT_ID(N'dbo.api_client') AND c.name IN (N'client_id', N'client_key');
GO
