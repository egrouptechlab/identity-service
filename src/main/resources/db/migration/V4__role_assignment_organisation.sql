-- Module brief 00-foundation, part 7. The spec (2026-11-12) decides merchant roles (ONB-09:
-- MERCHANT_VIEWER/MAKER/CHECKER/ADMIN) are scoped per merchant via role_assignment.organisation_id,
-- which does not exist in identity.sql yet (references/schema.md -> Open questions, #1).
-- Nullable: a platform/staff role assignment has no organisation; a merchant-role assignment does.
-- Not yet applied -- Flyway stays disabled (application.yml) until confirmed otherwise.

ALTER TABLE `role_assignment`
    ADD COLUMN `organisation_id` BIGINT UNSIGNED NULL AFTER `role_id`,
    ADD CONSTRAINT `fk_role_assignment_organisation` FOREIGN KEY (`organisation_id`) REFERENCES `organisation` (`id`);

CREATE INDEX `ix_role_assignment_organisation` ON `role_assignment` (`organisation_id`);
