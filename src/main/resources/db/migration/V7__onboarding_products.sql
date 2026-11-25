-- Required identities for the KYB row and the two merchant features.
INSERT INTO `product` (`code`, `name`, `status`)
VALUES ('psp', 'PSP merchant', 'ACTIVE'),
       ('PSP_COLLECTION', 'PSP Collection', 'ACTIVE'),
       ('PSP_PAYOUT', 'PSP Payout', 'ACTIVE')
ON DUPLICATE KEY UPDATE `code` = `code`;
