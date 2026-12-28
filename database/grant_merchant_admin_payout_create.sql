-- Grants MERCHANT_ADMIN the merchant.payout.create permission, matching the update already made to
-- database/seed.sql and database/prod_seed_mssql.sql. Safe to run more than once: it only inserts
-- the one role_permission row if it's missing, and undeletes it if it was soft-deleted; it touches
-- nothing else. Applies to every user holding MERCHANT_ADMIN (buysimu.admin, test1.admin,
-- test2.admin, test5.admin in the local/test seed), not just one account.
--
-- This grants real payout-initiation and payment-request-push rights in whatever database you run
-- it against. Point it at a sandbox or your own local database, not production, unless that's
-- genuinely what you intend.

BEGIN TRY
    BEGIN TRANSACTION;

    DECLARE @now datetime2(0) = SYSUTCDATETIME();

    INSERT INTO dbo.role_permission (role_id, permission_id, is_deleted, created_at, updated_at)
    SELECT r.id, p.id, 0, @now, @now
    FROM dbo.role r
    CROSS JOIN dbo.permission p
    WHERE r.code = N'MERCHANT_ADMIN'
      AND p.code = N'merchant.payout.create'
      AND NOT EXISTS (
          SELECT 1 FROM dbo.role_permission rp WHERE rp.role_id = r.id AND rp.permission_id = p.id
      );

    UPDATE rp SET is_deleted = 0, updated_at = @now
    FROM dbo.role_permission rp
    JOIN dbo.role r ON r.id = rp.role_id
    JOIN dbo.permission p ON p.id = rp.permission_id
    WHERE r.code = N'MERCHANT_ADMIN'
      AND p.code = N'merchant.payout.create'
      AND rp.is_deleted = 1;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;

-- Verify: should return one row with is_deleted = 0.
SELECT r.code AS role_code, p.code AS permission_code, rp.is_deleted
FROM dbo.role_permission rp
JOIN dbo.role r ON r.id = rp.role_id
JOIN dbo.permission p ON p.id = rp.permission_id
WHERE r.code = N'MERCHANT_ADMIN' AND p.code = N'merchant.payout.create';
