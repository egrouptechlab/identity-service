/*
 * Grants backoffice.merchant.sync (PERMISSIONS.merchantSync) to the staff roles the spec already says
 * should hold it - BACKOFFICE_SUPER_ADMIN, BACKOFFICE_CBO and BACKOFFICE_ONBOARDING - on whichever identity database
 * this runs against. Mirrors the same block already in database/identity_mssql_patch.sql; written
 * standalone because that patch covers a lot more than this one permission and may already be
 * applied everywhere except this environment (e.g. the Resync button not showing even for
 * BACKOFFICE_SUPER_ADMIN on a given sandbox).
 *
 * Idempotent: creates the permission row if missing, re-activates a soft-deleted grant
 * (role_permission.is_deleted = 1 -> 0), and only inserts a new grant if neither exists. Skips any
 * of the three roles that doesn't exist here rather than failing. Safe to run more than once.
 *
 * Run against the target identity database:
 *   sqlcmd -S <server> -d <identity_db> -i database/grant_backoffice.merchant.sync.sql
 */
SET NOCOUNT ON;
SET XACT_ABORT ON;
GO

BEGIN TRANSACTION;

IF NOT EXISTS (SELECT 1 FROM dbo.permission WHERE code = N'backoffice.merchant.sync')
    INSERT INTO dbo.permission(code, name, description)
    VALUES (N'backoffice.merchant.sync', N'Resend a merchant to the services',
            N'Force an on-demand resend of one merchant to Collection, Payout and Finance.');

DECLARE @role TABLE (code nvarchar(60));
INSERT INTO @role (code) VALUES (N'BACKOFFICE_SUPER_ADMIN'), (N'BACKOFFICE_CBO'), (N'BACKOFFICE_ONBOARDING');

DECLARE @role_code nvarchar(60);
DECLARE role_cursor CURSOR LOCAL FAST_FORWARD FOR SELECT code FROM @role;
OPEN role_cursor;
FETCH NEXT FROM role_cursor INTO @role_code;
WHILE @@FETCH_STATUS = 0
BEGIN
    IF EXISTS (SELECT 1 FROM dbo.role WHERE code = @role_code)
    BEGIN
        UPDATE rp SET is_deleted = 0 FROM dbo.role_permission rp
        JOIN dbo.role r ON r.id = rp.role_id JOIN dbo.permission p ON p.id = rp.permission_id
        WHERE r.code = @role_code AND p.code = N'backoffice.merchant.sync' AND rp.is_deleted = 1;

        IF NOT EXISTS (SELECT 1 FROM dbo.role_permission rp
                       JOIN dbo.role r ON r.id = rp.role_id
                       JOIN dbo.permission p ON p.id = rp.permission_id
                       WHERE r.code = @role_code AND p.code = N'backoffice.merchant.sync' AND rp.is_deleted = 0)
            INSERT INTO dbo.role_permission(role_id, permission_id, is_deleted)
            SELECT r.id, p.id, 0 FROM dbo.role r CROSS JOIN dbo.permission p
            WHERE r.code = @role_code AND p.code = N'backoffice.merchant.sync';
    END
    FETCH NEXT FROM role_cursor INTO @role_code;
END
CLOSE role_cursor;
DEALLOCATE role_cursor;

COMMIT TRANSACTION;
GO

SELECT r.code AS role_code, p.code AS permission_code, rp.is_deleted
FROM dbo.role_permission rp
JOIN dbo.role r ON r.id = rp.role_id
JOIN dbo.permission p ON p.id = rp.permission_id
WHERE p.code = N'backoffice.merchant.sync'
ORDER BY r.code;
