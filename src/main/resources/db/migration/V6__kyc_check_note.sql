-- Manual KYB checks need the staff note in the owning record, not only in an audit snapshot.
ALTER TABLE `kyc_check`
    ADD COLUMN `note` VARCHAR(255) NULL AFTER `result`;
