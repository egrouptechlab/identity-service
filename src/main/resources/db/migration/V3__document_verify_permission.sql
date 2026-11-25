INSERT INTO `permission` (`code`, `module`, `name`, `description`) VALUES
  ('DOCUMENT_VERIFY', 'DOCUMENT', 'Verify document', 'Mark an uploaded document as verified or rejected.')
AS new ON DUPLICATE KEY UPDATE `name` = new.`name`, `description` = new.`description`;
