-- The onboarding contract records a subject and result but does not ask for a check type.
ALTER TABLE `kyc_check`
    MODIFY COLUMN `check_type` VARCHAR(40) NULL;
