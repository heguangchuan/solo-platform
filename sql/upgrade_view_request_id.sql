-- MySQL / PostgreSQL，已有库升级一次。
ALTER TABLE gb_view_record ADD COLUMN request_id varchar(36);
CREATE INDEX idx_gb_view_request ON gb_view_record (request_id);
