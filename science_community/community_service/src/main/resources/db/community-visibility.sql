SET @community_visibility_ddl = IF(
  EXISTS (SELECT 1 FROM information_schema.columns
          WHERE table_schema = DATABASE() AND table_name = 'tb_community' AND column_name = 'visibility'),
  'SELECT 1',
  'ALTER TABLE tb_community ADD COLUMN visibility ENUM(''public'', ''private'') NOT NULL DEFAULT ''public'''
);
PREPARE community_visibility_stmt FROM @community_visibility_ddl;
EXECUTE community_visibility_stmt;
DEALLOCATE PREPARE community_visibility_stmt;
