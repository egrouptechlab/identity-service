-- Platform team roles are assigned to users through role_assignment.
-- A null organisation_id makes an assignment GLOBAL; otherwise it is MERCHANT-scoped.
-- Endpoint permissions are configured separately; these catalogue rows grant none by themselves.
INSERT INTO `role` (`code`, `name`, `description`)
VALUES ('FINANCE_TEAM', 'Finance team', 'Finance team membership within the assignment scope'),
       ('COLLECTION_TEAM', 'Collection team', 'Collection team membership within the assignment scope'),
       ('PAYOUT_TEAM', 'Payout team', 'Payout team membership within the assignment scope')
ON DUPLICATE KEY UPDATE `code` = `code`;
