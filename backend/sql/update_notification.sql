USE collab_db;

-- Add is_deleted column to notifications table
ALTER TABLE notifications ADD COLUMN is_deleted TINYINT(1) DEFAULT 0 COMMENT '0: Normal, 1: Deleted';
