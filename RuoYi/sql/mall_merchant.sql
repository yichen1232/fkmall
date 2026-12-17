-- =============================================================
-- 方块商城管理后台：注册即商户 + 商户数据隔离（前置 SQL）
--
-- 配套代码：
--   RuoYi   SysRegisterService（注册时建商户部门 + 分配默认角色）
--   RuoYi   MerchantController（/merchant/context，给网关查商户身份）
--   gateway MerchantContextGatewayFilter（按 Authorization 注入 X-Merchant-Id）
--   common  MerchantTenantLineInterceptor（MyBatis-Plus 多租户插件，自动加 merchant_id 条件）
--
-- 执行顺序很重要：先跑本脚本，再重启 ruoyi-admin / fkmall-gateway / fkmall-product
-- 否则多租户插件会去查不存在的 merchant_id 列。
-- =============================================================

-- ------------------------------------------------------------
-- 1) 自助注册开关 + 注册即商户的三项配置
--    merchantEnabled        true  注册时自动建"XX的商户"部门
--    merchantParentDeptId   100   商户挂在哪个父部门下（默认"若依科技"）
--    defaultRoleId          3     注册后自动分配的角色 id（你建的「商户」）
-- ------------------------------------------------------------
delete from sys_config where config_key in ('sys.account.merchantEnabled', 'sys.account.merchantParentDeptId', 'sys.account.defaultRoleId');

insert into sys_config(config_name, config_key, config_value, config_type, create_by, create_time, remark)
values ('账号自助-注册即开通商户', 'sys.account.merchantEnabled', 'true', 'Y', 'admin', sysdate(),
        'true：注册时自动创建"商户"部门并把用户挂进去；false：走原生若依注册（不建部门）');

insert into sys_config(config_name, config_key, config_value, config_type, create_by, create_time, remark)
values ('账号自助-商户部门父级', 'sys.account.merchantParentDeptId', '100', 'Y', 'admin', sysdate(),
        '商户部门挂在这个部门下，可改成你新建的"商户中心"目录 id');

insert into sys_config(config_name, config_key, config_value, config_type, create_by, create_time, remark)
values ('账号自助-注册默认角色', 'sys.account.defaultRoleId', '3', 'Y', 'admin', sysdate(),
        '注册后自动分配的角色 id；换成角色管理里「商户」那条的 id');

-- 打开自助注册（SysRegisterController 会校验这一项，false 时直接返回"当前系统没有开启注册功能"）
update sys_config set config_value = 'true' where config_key = 'sys.account.registerUser';

-- ------------------------------------------------------------
-- 2) 商户归属列
--    约定：merchant_id = sys_dept.dept_id，NULL 表示平台自营数据
--    注意：MySQL 不支持 add column if not exists，这几句只执行一次（重复执行会报 Duplicate column）
-- ------------------------------------------------------------
alter table fk_pms.pms_spu_info
    add column merchant_id bigint(20) null comment '商户ID（sys_dept.dept_id，空=平台自营）',
    add index idx_merchant_id (merchant_id);

alter table fk_pms.pms_sku_info
    add column merchant_id bigint(20) null comment '商户ID（sys_dept.dept_id，空=平台自营）',
    add index idx_merchant_id (merchant_id);

-- ------------------------------------------------------------
-- 3) 订单 / 库存：先别打开！
--    这两类数据的 merchant_id 需要在"下单、入库"环节按 sku 的归属写入，
--    现在就加列并纳入隔离范围的话，商户会看到一片空数据。
--    等你在 fkmall-order / fkmall-ware 里补上写入逻辑后，
--    再取消注释，并把表名加进 MerchantTables.DEFAULT。
-- ------------------------------------------------------------
-- alter table fk_oms.oms_order          add column merchant_id bigint(20) null comment '商户ID', add index idx_merchant_id (merchant_id);
-- alter table fk_oms.oms_order_item     add column merchant_id bigint(20) null comment '商户ID', add index idx_merchant_id (merchant_id);
-- alter table fk_wms.wms_ware_sku       add column merchant_id bigint(20) null comment '商户ID', add index idx_merchant_id (merchant_id);
-- alter table fk_wms.wms_purchase       add column merchant_id bigint(20) null comment '商户ID', add index idx_merchant_id (merchant_id);

-- ------------------------------------------------------------
-- 4) 自查
-- ------------------------------------------------------------
select config_key, config_value from sys_config where config_key like 'sys.account%' order by config_id;
-- 历史数据归属：平台自营商品 merchant_id 保持 null；你可以在商品列表页用 admin 查看全部来确认没被误伤
select count(*) as spu_total, sum(merchant_id is null) as spu_platform, sum(merchant_id is not null) as spu_merchant
from fk_pms.pms_spu_info;

-- ------------------------------------------------------------
-- 回滚（需要时手动执行）
-- 1) alter table fk_pms.pms_spu_info drop index idx_merchant_id, drop column merchant_id;
-- 2) alter table fk_pms.pms_sku_info drop index idx_merchant_id, drop column merchant_id;
-- 3) update sys_config set config_value = 'false' where config_key in ('sys.account.registerUser', 'sys.account.merchantEnabled');
-- ------------------------------------------------------------
