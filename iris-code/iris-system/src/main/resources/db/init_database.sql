-- 初始化 system 服务数据库（按 Nacos shard-mysql.yml 中的库名调整）
CREATE DATABASE IF NOT EXISTS `iris-system` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE `iris-system`;

-- RBAC 表结构见 rbac.sql
