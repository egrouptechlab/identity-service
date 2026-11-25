-- Sample participant feedback for the Postman folder "23. Feedback" (#4). Test databases only.
--
-- Feedback arrives only through the channel API (#5), so this puts one row of each type in place (and a
-- VAWG counselling rating, readable only by VAWG feedback readers) for
-- the portal routes to read and work. Every value is invented: the phone numbers are not real, and the
-- participant, pillar, session, enrolment and facility links point at whatever the seed already has.
-- Safe to run again: rows are matched on their reference, and the follow-ups go back to NEW.
-- Run after docs/creaw.sql (or docs/sql/2026-11-07-feedback.sql) and qa-accounts.sql.

START TRANSACTION;

SET @participant := (SELECT MIN(`id`) FROM `participant` WHERE `is_deleted` = 0);
SET @wee := (SELECT `id` FROM `pillar` WHERE `code` = 'WEE');
SET @srhr := (SELECT `id` FROM `pillar` WHERE `code` = 'SRHR');
SET @wee_enrollment := (SELECT MIN(`id`) FROM `enrollment` WHERE `pillar_id` = @wee AND `is_deleted` = 0);
SET @srhr_session := (SELECT MIN(`id`) FROM `activity_session` WHERE `pillar_id` = @srhr AND `is_deleted` = 0);
SET @facility := (SELECT MIN(`id`) FROM `partner_institution` WHERE `is_deleted` = 0);
SET @vawg := (SELECT `id` FROM `pillar` WHERE `code` = 'VAWG');
SET @counselling := (SELECT MIN(`id`) FROM `vawg_counselling_sessions` WHERE `is_deleted` = 0);

INSERT INTO `feedback` (`reference`, `feedback_type`, `source_channel`, `source_mode`, `source_ref`, `identified_by`,
                        `participant_id`, `enrollment_id`, `pillar_id`, `subject_type`, `subject_id`, `partner_institution_id`,
                        `rating`, `category_code`, `answers`, `comment`, `callback_phone`, `callback_time`, `language`, `submitted_at`)
VALUES
  ('FBSESS1', 'SESSION_RATING', 'USSD', NULL, 'sample:FBSESS1', 'PHONE', @participant, NULL, @srhr, IF(@srhr_session IS NULL, NULL, 'ACTIVITY_SESSION'), @srhr_session, NULL,
   4, NULL, JSON_OBJECT('USEFUL', 'YES'), NULL, NULL, NULL, 'en', '2026-11-03 07:00:00'),
  ('FBPROG1', 'PROGRAMME_FEEDBACK', 'WHATSAPP', 'CHAT', 'sample:FBPROG1', 'PHONE', @participant, @wee_enrollment, @wee, NULL, NULL, NULL,
   2, NULL, JSON_OBJECT('HELPING', 'YES'), 'The savings sessions are helping.', NULL, NULL, 'sw', '2026-11-03 08:00:00'),
  ('FBPROB1', 'ACCESS_CHALLENGE', 'USSD', NULL, 'sample:FBPROB1', 'NONE', NULL, NULL, NULL, NULL, NULL, @facility,
   NULL, 'WAITED_TOO_LONG', JSON_OBJECT('WHERE', 'FACILITY'), 'Waited all morning and went home.', '0700000001', 'MORNING', 'en', '2026-11-04 06:30:00'),
  ('FBCALL1', 'FOLLOW_UP_REQUEST', 'USSD', NULL, 'sample:FBCALL1', 'ID_NUMBER', @participant, NULL, NULL, NULL, NULL, NULL,
   NULL, 'NEED_HELP', NULL, NULL, '0700000002', 'EVENING', 'sw', '2026-11-05 15:00:00'),
  ('FBFAC01', 'FACILITY_EXPERIENCE', 'USSD', NULL, 'sample:FBFAC01', 'NONE', NULL, NULL, NULL, NULL, NULL, @facility,
   4, NULL, JSON_OBJECT('GOT_SERVICE', 'YES', 'RESPECTED', 'YES', 'PRIVACY_RESPECTED', 'YES'), NULL, NULL, NULL, 'en', '2026-11-05 10:00:00'),
  ('FBCOUN1', 'SESSION_RATING', 'USSD', NULL, 'sample:FBCOUN1', 'PHONE', @participant, NULL, @vawg, IF(@counselling IS NULL, NULL, 'COUNSELLING_SESSION'), @counselling, NULL,
   5, NULL, JSON_OBJECT('USEFUL', 'YES'), NULL, NULL, NULL, 'sw', '2026-11-06 09:00:00')
AS incoming ON DUPLICATE KEY UPDATE `status` = 'ACTIVE', `status_description` = NULL, `is_deleted` = 0;

INSERT INTO `feedback_follow_up` (`feedback_id`, `status`)
SELECT `id`, 'NEW' FROM `feedback` WHERE `reference` IN ('FBPROB1', 'FBCALL1')
ON DUPLICATE KEY UPDATE `status` = 'NEW', `assigned_to` = NULL, `notes` = NULL, `last_handled_by` = NULL,
  `last_handled_at` = NULL, `resolved_at` = NULL, `is_deleted` = 0;

COMMIT;

SELECT `reference`, `feedback_type`, `pillar_id` FROM `feedback` WHERE `source_ref` LIKE 'sample:%' ORDER BY `reference`;
