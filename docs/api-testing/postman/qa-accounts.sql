-- QA test accounts: one sign-in for every role, from System Super Administrator down to External.
-- Accounts and roles are listed in docs/api-testing/postman/README.md.
--
-- For test databases. Every account gets the same published password, and system.superadmin can
-- read sensitive survivor records. It was run on the shared dev/prod database on 2026-11-02 by
-- decision of the project owner, for QA; retire these accounts before real users rely on it.
--
-- Run it after docs/creaw.sql. It is safe to run again. It only adds users and role assignments and
-- sets passwords; the seed's retired-role assignments stay, but they grant nothing.

USE `creaw_merl_platform`;

START TRANSACTION;

-- The roles with no suitable seed user get their own account.
INSERT INTO `user` (`first_name`, `last_name`, `username`, `password_hash`, `phone_number`, `email`) VALUES
  ('System',    'Administrator', 'system.superadmin',      'set-below', '0700000001', 'system.superadmin@creaw.org'),
  ('QA',        'Executive',     'qa.executive.director',  'set-below', '0700000002', 'qa.executive.director@creaw.org'),
  ('QA',        'Deputy',        'qa.deputy.director',     'set-below', '0700000003', 'qa.deputy.director@creaw.org'),
  ('QA',        'Coordinator',   'qa.program.coordinator', 'set-below', '0700000004', 'qa.program.coordinator@creaw.org'),
  ('QA',        'Finance',       'qa.finance.lead',        'set-below', '0700000005', 'qa.finance.lead@creaw.org'),
  ('QA',        'Communications','qa.communications',      'set-below', '0700000006', 'qa.communications@creaw.org'),
  ('QA',        'People',        'qa.hr.lead',             'set-below', '0700000007', 'qa.hr.lead@creaw.org'),
  ('QA',        'External',      'qa.external',            'set-below', '0700000008', 'qa.external@creaw.org')
AS incoming ON DUPLICATE KEY UPDATE `status` = 'ACTIVE', `is_deleted` = 0;

-- Role assignments. An empty pillar means all pillars.
INSERT INTO `user_role` (`user_id`, `role_id`, `pillar_id`, `status`, `is_deleted`)
SELECT u.`id`, r.`id`, p.`id`, 'ACTIVE', 0
FROM (
  SELECT 'system.superadmin' AS username, 'SYSTEM_SUPER_ADMIN' AS role_code, NULL AS pillar_code
  UNION ALL SELECT 'qa.executive.director',  'EXECUTIVE_DIRECTOR',    NULL
  UNION ALL SELECT 'qa.deputy.director',     'DEPUTY_DIRECTOR',       NULL
  UNION ALL SELECT 'qa.program.coordinator', 'PROGRAM_COORDINATOR',   NULL
  UNION ALL SELECT 'grace.wanjiru',          'MERL_LEAD',             NULL
  UNION ALL SELECT 'cynthia.chelimo',        'PROGRAM_FIELD_OFFICER', 'VAWG'
  UNION ALL SELECT 'dennis.kiprono',         'PROGRAM_FIELD_OFFICER', 'WEE'
  UNION ALL SELECT 'mercy.chebet',           'PROGRAM_FIELD_OFFICER', 'SRHR'
  UNION ALL SELECT 'qa.finance.lead',        'FINANCE_ADMIN_LEAD',    NULL
  UNION ALL SELECT 'qa.communications',      'COMMUNICATIONS',        NULL
  UNION ALL SELECT 'qa.hr.lead',             'HR_LEAD',               NULL
  UNION ALL SELECT 'qa.external',            'EXTERNAL',              NULL
) a
JOIN `user` u ON u.`username` = a.username
JOIN `role` r ON r.`code` = a.role_code
LEFT JOIN `pillar` p ON p.`code` = a.pillar_code
ON DUPLICATE KEY UPDATE `status` = 'ACTIVE', `is_deleted` = 0;

-- BCrypt hash of Creaw#Test2026, the collection's adminPassword.
UPDATE `user`
SET `password_hash` = '$2a$10$ugl8Rac7uDQ96V/YxI4UGOaUlNmxE3/H2OGA85RZCfX9MRSAkC.w.'
WHERE `username` IN (
  'system.superadmin', 'judy.mwangi', 'qa.executive.director', 'qa.deputy.director',
  'qa.program.coordinator', 'grace.wanjiru', 'lilian.otieno', 'samuel.ndegwa', 'esther.mwangi',
  'otieno.were', 'cynthia.chelimo', 'dennis.kiprono', 'mercy.chebet', 'qa.finance.lead',
  'qa.communications', 'qa.hr.lead', 'qa.external', 'mary.njoroge', 'peter.mbugua');

COMMIT;
