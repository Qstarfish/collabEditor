-- ----------------------------
-- Table structure for contacts
-- ----------------------------
DROP TABLE IF EXISTS `contacts`;
CREATE TABLE `contacts` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `user_id` bigint(20) NOT NULL COMMENT 'Owner of the contact list',
  `contact_user_id` bigint(20) NOT NULL COMMENT 'The contact user',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_contact` (`user_id`,`contact_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- Update chat_messages for 1-on-1
-- ----------------------------
-- We are shifting from document-based to user-based chat.
-- We will add sender_id and receiver_id.
-- document_id will be nullable (for backward compatibility or document chat if needed later).

ALTER TABLE `chat_messages` 
ADD COLUMN `sender_id` bigint(20) NOT NULL DEFAULT 0 AFTER `id`,
ADD COLUMN `receiver_id` bigint(20) NOT NULL DEFAULT 0 AFTER `sender_id`,
MODIFY COLUMN `document_id` bigint(20) NULL,
MODIFY COLUMN `user_id` bigint(20) NULL COMMENT 'Legacy field, use sender_id';

-- Optional: Migrate existing data if needed, but for MVP we can start fresh or ignore old doc messages for IM.
