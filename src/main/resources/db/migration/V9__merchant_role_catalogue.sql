-- Merchant-scoped role catalogue. Permission grants are managed separately by the platform.
INSERT INTO `role` (`code`, `name`, `description`)
VALUES ('MERCHANT_VIEWER', 'Merchant viewer', 'Views merchant transactions and settings'),
       ('MERCHANT_MAKER', 'Merchant maker', 'Creates merchant transactions'),
       ('MERCHANT_CHECKER', 'Merchant checker', 'Approves merchant transactions'),
       ('MERCHANT_ADMIN', 'Merchant admin', 'Manages merchant users, webhooks and API keys')
ON DUPLICATE KEY UPDATE `code` = `code`;
