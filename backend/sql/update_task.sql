USE collab_db;

CREATE TABLE IF NOT EXISTS `tasks` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `document_id` bigint(20) NOT NULL COMMENT '关联文档ID',
  `content` varchar(500) NOT NULL COMMENT '任务描述',
  `creator_id` bigint(20) NOT NULL COMMENT '创建人ID',
  `assignee_id` bigint(20) DEFAULT NULL COMMENT '被指派人ID',
  `status` varchar(20) DEFAULT 'PENDING' COMMENT '状态: PENDING, COMPLETED',
  `due_date` datetime DEFAULT NULL COMMENT '截止日期',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_document_id` (`document_id`),
  KEY `idx_assignee_id` (`assignee_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务表';
