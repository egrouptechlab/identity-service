-- Module brief 00-foundation, part 7. The spec (2026-11-12) requires all three of these for ONB-10
-- (secret rotation keeps the old secret valid 24h; the "unused for N days" hint), none of which
-- exist in identity.sql yet (references/schema.md -> Open questions, #1).
-- Not yet applied -- Flyway stays disabled (application.yml) until confirmed otherwise.

ALTER TABLE `api_client`
    ADD COLUMN `previous_secret_hash` VARCHAR(255) NULL AFTER `client_secret_hash`,
    ADD COLUMN `previous_secret_expires_at` DATETIME NULL AFTER `previous_secret_hash`,
    ADD COLUMN `last_used_at` DATETIME NULL AFTER `access_token_ttl_seconds`;
