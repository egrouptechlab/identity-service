INSERT INTO `permission` (`code`, `module`, `name`, `description`)
VALUES ('REFERENCE_SYNC', 'REFERENCE', 'Synchronize reference data',
        'Deliver Identity country and currency copies to peer services.')
AS new ON DUPLICATE KEY UPDATE `name` = new.`name`, `description` = new.`description`;
