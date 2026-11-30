-- CampusEvent 初始化数据（MVP）
-- 对应 docs/data-model.md §7：预置 2 个组织者，密码均为 123456
--
-- 下方哈希由 BCrypt(rounds=10) 现场生成并校验通过，不是手写值：
--   raw = 123456
--   两个账号使用不同 salt，因此哈希不同，属正常现象。
-- 如需重置密码，用同样方式重新生成后替换，不要手工拼哈希。
--
-- 必须显式声明字符集，原因同 schema.sql：容器内 mysql 客户端默认 latin1 会写坏中文。

SET NAMES utf8mb4;

USE campusevent;

INSERT INTO tb_user (phone, password, nickname, role) VALUES
('13800000001', '$2a$10$60BQiZK/mooVRJt31uAMz.O/g3fj62LCswZ6tWILnmaby0v8UkLNi', '社团管理员A', 1),
('13800000002', '$2a$10$V7T/7VlWt3PMlAYBFApN.u6wZSJbBE2PhQ32pmDGYaXmMtvZkN8Wi', '社团管理员B', 1);
