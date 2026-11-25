-- Sample callers for the Postman folder "24. Channel API" (#5). Test databases only.
--
-- Adds a separate QA API client, ck_channels_qa, for the channels-service account, with a secret committed to
-- this repo (qa-channels-secret-not-for-real-use). It never touches the real ck_channels client, and it is
-- created only while ck_channels still has its placeholder secret ('!unset'): on a database where the real
-- secret has been set (dev, prod) it creates nothing and folder 24's sign-in answers 403. If it ever ran on a
-- shared database, delete the row at once: DELETE FROM api_client WHERE client_key = 'ck_channels_qa';
-- Also adds invented participants, one for each identify answer:
--   C-99000001  adult, own phone 0799000101, ID "CH 100 001": a VAWG enrolment with a counselling session
--               10 days ago, and an approved SRHR group with a session they attended 5 days ago
--   C-99000002  adult sharing phone 0799000102 with C-99000003 (ID CH100002)
--   C-99000003  adult sharing phone 0799000102
--   C-99000004  minor (15), phone 0799000104, ID CH100004
--   C-99000005  no date of birth, only the 15-19 age bracket, phone 0799000105
-- The session and counselling rows carry notes that must never reach the channel API. Every value is invented.
-- Safe to run again: rows are matched on their unique keys, and earlier Postman submissions by these
-- participants are removed so the context lists the sessions again.
-- Run after docs/creaw.sql (or docs/sql/2026-11-08-channel-api.sql) and qa-accounts.sql.

START TRANSACTION;

INSERT INTO `api_client` (`client_key`, `secret_hash`, `user_id`, `name`)
SELECT 'ck_channels_qa', '$2a$10$ki4gZG4d0hty1gElHGwcTuuuWeJuSYOPeNP8psSTGxqRYROVkGBb6', u.`id`, 'Channels service (QA, test databases only)'
FROM `user` u
WHERE u.`username` = 'channels-service'
  AND NOT EXISTS (SELECT 1 FROM `api_client` real_client WHERE real_client.`client_key` = 'ck_channels' AND real_client.`secret_hash` <> '!unset')
ON DUPLICATE KEY UPDATE `status` = 'ACTIVE', `is_deleted` = 0;

SET @ward := (SELECT MIN(`id`) FROM `ward` WHERE `is_deleted` = 0);
SET @vawg := (SELECT `id` FROM `pillar` WHERE `code` = 'VAWG');
SET @srhr := (SELECT `id` FROM `pillar` WHERE `code` = 'SRHR');
SET @srhr_type := (SELECT MIN(`id`) FROM `activity_type` WHERE `pillar_id` = @srhr AND `is_deleted` = 0);
SET @srhr_topic := (SELECT MIN(`id`) FROM `activity_topic` WHERE `activity_type_id` = @srhr_type AND `is_deleted` = 0);

INSERT INTO `participant` (`creaw_id`, `first_name`, `last_name`, `id_number`, `id_number_type`, `date_of_birth`, `age_bracket`,
                           `phone_number`, `ward_id`, `is_consent_given`, `registered_at`) VALUES
  ('C-99000001', 'Channel', 'Adult', 'CH 100 001', 'NATIONAL_ID', '1990-03-01', NULL, '0799000101', @ward, 1, NOW()),
  ('C-99000002', 'Channel', 'Shared One', 'CH100002', 'NATIONAL_ID', '1985-06-01', NULL, '0799000102', @ward, 1, NOW()),
  ('C-99000003', 'Channel', 'Shared Two', 'CH100003', 'NATIONAL_ID', '1988-09-01', NULL, '0799000102', @ward, 1, NOW()),
  ('C-99000004', 'Channel', 'Minor', 'CH100004', 'NATIONAL_ID', CURDATE() - INTERVAL 15 YEAR, NULL, '0799000104', @ward, 1, NOW()),
  ('C-99000005', 'Channel', 'Bracket Only', 'CH100005', 'NATIONAL_ID', NULL, 'AGE_15_19', '0799000105', @ward, 1, NOW())
AS incoming ON DUPLICATE KEY UPDATE
  `id_number` = incoming.`id_number`, `date_of_birth` = incoming.`date_of_birth`, `age_bracket` = incoming.`age_bracket`,
  `phone_number` = incoming.`phone_number`, `status` = 'ACTIVE', `is_deleted` = 0;

SET @adult := (SELECT `id` FROM `participant` WHERE `creaw_id` = 'C-99000001');

DELETE FROM `feedback`
WHERE `source_ref` LIKE 'postman:%'
  AND (`participant_id` IN (SELECT `id` FROM `participant` WHERE `creaw_id` LIKE 'C-990000%') OR `participant_id` IS NULL);

INSERT INTO `enrollment` (`participant_id`, `pillar_id`, `entry_category`, `enrollment_status`, `enrolled_at`) VALUES
  (@adult, @vawg, 'Counselling', 'ACTIVE', NOW())
AS incoming ON DUPLICATE KEY UPDATE `status` = 'ACTIVE', `is_deleted` = 0;

SET @vawg_enrollment := (SELECT `id` FROM `enrollment` WHERE `participant_id` = @adult AND `pillar_id` = @vawg);

INSERT INTO `vawg_counselling_sessions` (`enrollment_id`, `session_no`, `session_date`, `session_type`, `notes`) VALUES
  (@vawg_enrollment, 901, CURDATE() - INTERVAL 10 DAY, 'PSYCHOLOGICAL_FIRST_AID', 'QA private counselling note')
AS incoming ON DUPLICATE KEY UPDATE `session_date` = incoming.`session_date`, `status` = 'ACTIVE', `is_deleted` = 0;

INSERT INTO `programme_group` (`client_id`, `pillar_id`, `name`, `type_code`, `ward_id`, `approval_status`) VALUES
  ('c4a77e15-0000-4000-8000-000000000001', @srhr, 'QA Channel Mentorship Circle', 'MENTORSHIP', @ward, 'APPROVED')
AS incoming ON DUPLICATE KEY UPDATE `approval_status` = 'APPROVED', `status` = 'ACTIVE', `is_deleted` = 0;

SET @group := (SELECT `id` FROM `programme_group` WHERE `client_id` = 'c4a77e15-0000-4000-8000-000000000001');

INSERT INTO `programme_group_member` (`group_id`, `participant_id`, `member_name`, `joined_on`) VALUES
  (@group, @adult, 'Channel Adult', CURDATE() - INTERVAL 90 DAY)
AS incoming ON DUPLICATE KEY UPDATE `left_on` = NULL, `status` = 'ACTIVE', `is_deleted` = 0;

INSERT INTO `activity_session` (`client_id`, `pillar_id`, `activity_type_id`, `activity_topic_id`, `session_date`, `venue`, `notes`, `group_id`) VALUES
  ('c4a77e15-0000-4000-8000-000000000002', @srhr, @srhr_type, @srhr_topic, CURDATE() - INTERVAL 5 DAY, 'QA hall', 'QA private session note', @group)
AS incoming ON DUPLICATE KEY UPDATE `session_date` = incoming.`session_date`, `status` = 'ACTIVE', `is_deleted` = 0;

SET @session := (SELECT `id` FROM `activity_session` WHERE `client_id` = 'c4a77e15-0000-4000-8000-000000000002');

INSERT INTO `activity_attendance` (`session_id`, `participant_id`) VALUES (@session, @adult)
AS incoming ON DUPLICATE KEY UPDATE `status` = 'ACTIVE', `is_deleted` = 0;

COMMIT;
