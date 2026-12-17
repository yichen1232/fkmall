-- =============================================================
-- 方块商城管理后台：业务菜单权限初始化脚本
-- 说明：RuoYi 的菜单权限 = 用户 -> 角色 -> 菜单(sys_menu)/按钮(perms)
--   1. 先执行本脚本，把 商品/订单/营销/会员/库存/内容 六个模块的菜单写进 sys_menu
--   2. 再用 admin 登录 -> 系统管理/角色管理 -> 新增角色 -> 菜单权限勾选这些菜单
--   3. 系统管理/用户管理 -> 新增用户 -> 分配该角色，该用户登录后即可看到对应菜单
-- 菜单 id 段：2000~2999 目录与页面，21000+ 按钮；重复执行安全（先按 id 段清理）
-- =============================================================

-- 1) 清理旧的商城菜单（可重复执行）
delete from sys_role_menu where menu_id between 2000 and 29999;
delete from sys_menu where menu_id between 2000 and 29999;

-- 2) 一级目录
insert into sys_menu values(2000, '商品管理', 0, 1, 'product', null, '', '', 1, 0, 'M', '0', '0', '', 'shopping', 'admin', sysdate(), '', null, '商品管理目录');
insert into sys_menu values(2001, '订单管理', 0, 2, 'order', null, '', '', 1, 0, 'M', '0', '0', '', 'form', 'admin', sysdate(), '', null, '订单管理目录');
insert into sys_menu values(2002, '营销管理', 0, 3, 'coupon', null, '', '', 1, 0, 'M', '0', '0', '', 'money', 'admin', sysdate(), '', null, '营销管理目录');
insert into sys_menu values(2003, '会员管理', 0, 4, 'member', null, '', '', 1, 0, 'M', '0', '0', '', 'people', 'admin', sysdate(), '', null, '会员管理目录');
insert into sys_menu values(2004, '库存管理', 0, 5, 'ware', null, '', '', 1, 0, 'M', '0', '0', '', 'build', 'admin', sysdate(), '', null, '库存管理目录');
insert into sys_menu values(2005, '内容管理', 0, 6, 'content', null, '', '', 1, 0, 'M', '0', '0', '', 'documentation', 'admin', sysdate(), '', null, '内容管理目录');

-- 3) 二级页面（visible=1 表示不在侧边栏显示，但可以访问）
insert into sys_menu values(2006, '分类维护', 2000, 1, 'category', 'product/category', '', '', 1, 0, 'C', '0', '0', 'product:category:list', 'tree', 'admin', sysdate(), '', null, '分类维护菜单');
insert into sys_menu values(2007, '品牌管理', 2000, 2, 'brand', 'product/brand', '', '', 1, 0, 'C', '0', '0', 'product:brand:list', 'star', 'admin', sysdate(), '', null, '品牌管理菜单');
insert into sys_menu values(2008, '属性分组', 2000, 3, 'attrgroup', 'product/attrgroup', '', '', 1, 0, 'C', '0', '0', 'product:attrgroup:list', 'component', 'admin', sysdate(), '', null, '属性分组菜单');
insert into sys_menu values(2009, '规格参数', 2000, 4, 'baseattr', 'product/baseattr', '', '', 1, 0, 'C', '0', '0', 'product:attr:list', 'list', 'admin', sysdate(), '', null, '规格参数菜单');
insert into sys_menu values(2010, '销售属性', 2000, 5, 'saleattr', 'product/saleattr', '', '', 1, 0, 'C', '0', '0', 'product:saleattr:list', 'list', 'admin', sysdate(), '', null, '销售属性菜单');
insert into sys_menu values(2011, '商品列表（SPU）', 2000, 6, 'spu', 'product/spu', '', '', 1, 0, 'C', '0', '0', 'product:spu:list', 'shopping', 'admin', sysdate(), '', null, '商品列表（SPU）菜单');
insert into sys_menu values(2012, '发布商品', 2000, 7, 'spuadd', 'product/spuadd', '', '', 1, 0, 'C', '1', '0', 'product:spuadd:list', 'edit', 'admin', sysdate(), '', null, '发布商品菜单');
insert into sys_menu values(2013, '商品详情', 2000, 8, 'spuinfo', 'product/spuinfo', '', '', 1, 0, 'C', '1', '0', 'product:spuinfo:list', 'documentation', 'admin', sysdate(), '', null, '商品详情菜单');
insert into sys_menu values(2014, '商品维护', 2000, 9, 'manager', 'product/manager', '', '', 1, 0, 'C', '0', '0', 'product:manager:list', 'edit', 'admin', sysdate(), '', null, '商品维护菜单');
insert into sys_menu values(2015, '属性修改', 2000, 10, 'attrupdate', 'product/attrupdate', '', '', 1, 0, 'C', '1', '0', 'product:attrupdate:list', 'edit', 'admin', sysdate(), '', null, '属性修改菜单');
insert into sys_menu values(2016, '分组关联属性', 2000, 11, 'attr-group-relation', 'product/attr-group-relation', '', '', 1, 0, 'C', '1', '0', 'product:attr-group-relation:list', 'tree', 'admin', sysdate(), '', null, '分组关联属性菜单');
insert into sys_menu values(2017, '订单列表', 2001, 1, 'order', 'order/order', '', '', 1, 0, 'C', '0', '0', 'order:order:list', 'form', 'admin', sysdate(), '', null, '订单列表菜单');
insert into sys_menu values(2018, '订单明细', 2001, 2, 'orderitem', 'order/orderitem', '', '', 1, 0, 'C', '1', '0', 'order:orderitem:list', 'list', 'admin', sysdate(), '', null, '订单明细菜单');
insert into sys_menu values(2019, '操作历史', 2001, 3, 'orderoperatehistory', 'order/orderoperatehistory', '', '', 1, 0, 'C', '1', '0', 'order:orderoperatehistory:list', 'log', 'admin', sysdate(), '', null, '操作历史菜单');
insert into sys_menu values(2020, '退货申请', 2001, 4, 'return', 'order/return', '', '', 1, 0, 'C', '1', '0', 'order:orderreturnapply:list', 'message', 'admin', sysdate(), '', null, '退货申请菜单');
insert into sys_menu values(2021, '退货原因', 2001, 5, 'orderreturnreason', 'order/orderreturnreason', '', '', 1, 0, 'C', '0', '0', 'order:orderreturnreason:list', 'question', 'admin', sysdate(), '', null, '退货原因菜单');
insert into sys_menu values(2022, '退款管理', 2001, 6, 'refund', 'order/refund', '', '', 1, 0, 'C', '0', '0', 'order:refundinfo:list', 'money', 'admin', sysdate(), '', null, '退款管理菜单');
insert into sys_menu values(2023, '支付信息', 2001, 7, 'payment', 'order/payment', '', '', 1, 0, 'C', '0', '0', 'order:paymentinfo:list', 'money', 'admin', sysdate(), '', null, '支付信息菜单');
insert into sys_menu values(2024, '订单设置', 2001, 8, 'settings', 'order/settings', '', '', 1, 0, 'C', '0', '0', 'order:ordersetting:list', 'tool', 'admin', sysdate(), '', null, '订单设置菜单');
insert into sys_menu values(2025, '优惠券', 2002, 1, 'coupon', 'coupon/coupon', '', '', 1, 0, 'C', '0', '0', 'coupon:coupon:list', 'money', 'admin', sysdate(), '', null, '优惠券菜单');
insert into sys_menu values(2026, '购物券', 2002, 2, 'bounds', 'coupon/bounds', '', '', 1, 0, 'C', '0', '0', 'coupon:spubounds:list', 'money', 'admin', sysdate(), '', null, '购物券菜单');
insert into sys_menu values(2027, '满减活动', 2002, 3, 'full', 'coupon/full', '', '', 1, 0, 'C', '0', '0', 'coupon:skufullreduction:list', 'money', 'admin', sysdate(), '', null, '满减活动菜单');
insert into sys_menu values(2028, '阶梯价格', 2002, 4, 'skuladder', 'coupon/skuladder', '', '', 1, 0, 'C', '0', '0', 'coupon:skuladder:list', 'list', 'admin', sysdate(), '', null, '阶梯价格菜单');
insert into sys_menu values(2029, '会员价格', 2002, 5, 'memberprice', 'coupon/memberprice', '', '', 1, 0, 'C', '0', '0', 'coupon:memberprice:list', 'people', 'admin', sysdate(), '', null, '会员价格菜单');
insert into sys_menu values(2030, '秒杀活动', 2002, 6, 'seckill', 'coupon/seckill', '', '', 1, 0, 'C', '0', '0', 'coupon:seckillpromotion:list', 'time', 'admin', sysdate(), '', null, '秒杀活动菜单');
insert into sys_menu values(2031, '秒杀场次', 2002, 7, 'seckillsession', 'coupon/seckillsession', '', '', 1, 0, 'C', '0', '0', 'coupon:seckillsession:list', 'time', 'admin', sysdate(), '', null, '秒杀场次菜单');
insert into sys_menu values(2032, '秒杀商品', 2002, 8, 'seckillskurelation', 'coupon/seckillskurelation', '', '', 1, 0, 'C', '0', '0', 'coupon:seckillskurelation:list', 'list', 'admin', sysdate(), '', null, '秒杀商品菜单');
insert into sys_menu values(2033, '秒杀通知', 2002, 9, 'seckillskunotice', 'coupon/seckillskunotice', '', '', 1, 0, 'C', '0', '0', 'coupon:seckillskunotice:list', 'message', 'admin', sysdate(), '', null, '秒杀通知菜单');
insert into sys_menu values(2034, '首页广告', 2002, 10, 'homeadv', 'coupon/homeadv', '', '', 1, 0, 'C', '0', '0', 'coupon:homeadv:list', 'chart', 'admin', sysdate(), '', null, '首页广告菜单');
insert into sys_menu values(2035, '首页专题', 2002, 11, 'homesubjectspu', 'coupon/homesubjectspu', '', '', 1, 0, 'C', '0', '0', 'coupon:homesubjectspu:list', 'chart', 'admin', sysdate(), '', null, '首页专题菜单');
insert into sys_menu values(2036, '专题管理', 2002, 12, 'subject', 'coupon/subject', '', '', 1, 0, 'C', '0', '0', 'coupon:homesubject:list', 'chart', 'admin', sysdate(), '', null, '专题管理菜单');
insert into sys_menu values(2037, '领取历史', 2002, 13, 'history', 'coupon/history', '', '', 1, 0, 'C', '0', '0', 'coupon:couponhistory:list', 'log', 'admin', sysdate(), '', null, '领取历史菜单');
insert into sys_menu values(2038, '优惠券分类关联', 2002, 14, 'couponspucategoryrelation', 'coupon/couponspucategoryrelation', '', '', 1, 0, 'C', '1', '0', 'coupon:couponspucategoryrelation:list', 'link', 'admin', sysdate(), '', null, '优惠券分类关联菜单');
insert into sys_menu values(2039, '优惠券商品关联', 2002, 15, 'couponspurelation', 'coupon/couponspurelation', '', '', 1, 0, 'C', '1', '0', 'coupon:couponspurelation:list', 'link', 'admin', sysdate(), '', null, '优惠券商品关联菜单');
insert into sys_menu values(2040, '会员列表', 2003, 1, 'member', 'member/member', '', '', 1, 0, 'C', '0', '0', 'member:member:list', 'people', 'admin', sysdate(), '', null, '会员列表菜单');
insert into sys_menu values(2041, '会员等级', 2003, 2, 'level', 'member/level', '', '', 1, 0, 'C', '0', '0', 'member:memberlevel:list', 'star', 'admin', sysdate(), '', null, '会员等级菜单');
insert into sys_menu values(2042, '成长值日志', 2003, 3, 'growth', 'member/growth', '', '', 1, 0, 'C', '0', '0', 'member:growth:list', 'log', 'admin', sysdate(), '', null, '成长值日志菜单');
insert into sys_menu values(2043, '会员统计', 2003, 4, 'statistics', 'member/statistics', '', '', 1, 0, 'C', '0', '0', 'member:statistics:list', 'chart', 'admin', sysdate(), '', null, '会员统计菜单');
insert into sys_menu values(2044, '仓库维护', 2004, 1, 'wareinfo', 'ware/wareinfo', '', '', 1, 0, 'C', '0', '0', 'ware:wareinfo:list', 'server', 'admin', sysdate(), '', null, '仓库维护菜单');
insert into sys_menu values(2045, '商品库存', 2004, 2, 'sku', 'ware/sku', '', '', 1, 0, 'C', '0', '0', 'ware:waresku:list', 'list', 'admin', sysdate(), '', null, '商品库存菜单');
insert into sys_menu values(2046, '采购单', 2004, 3, 'purchase', 'ware/purchase', '', '', 1, 0, 'C', '0', '0', 'ware:purchase:list', 'shopping', 'admin', sysdate(), '', null, '采购单菜单');
insert into sys_menu values(2047, '采购明细', 2004, 4, 'purchaseitem', 'ware/purchaseitem', '', '', 1, 0, 'C', '1', '0', 'ware:purchasedetail:list', 'list', 'admin', sysdate(), '', null, '采购明细菜单');
insert into sys_menu values(2048, '库存工作单', 2004, 5, 'task', 'ware/task', '', '', 1, 0, 'C', '0', '0', 'ware:wareordertask:list', 'job', 'admin', sysdate(), '', null, '库存工作单菜单');
insert into sys_menu values(2049, '工作单明细', 2004, 6, 'wareordertaskdetail', 'ware/wareordertaskdetail', '', '', 1, 0, 'C', '1', '0', 'ware:wareordertaskdetail:list', 'list', 'admin', sysdate(), '', null, '工作单明细菜单');
insert into sys_menu values(2050, '内容列表', 2005, 1, 'index', 'content/index', '', '', 1, 0, 'C', '0', '0', 'content:index:list', 'documentation', 'admin', sysdate(), '', null, '内容列表菜单');
insert into sys_menu values(2051, '内容分类', 2005, 2, 'category', 'content/category', '', '', 1, 0, 'C', '0', '0', 'content:category:list', 'tree', 'admin', sysdate(), '', null, '内容分类菜单');
insert into sys_menu values(2052, '评论管理', 2005, 3, 'comments', 'content/comments', '', '', 1, 0, 'C', '0', '0', 'content:comments:list', 'message', 'admin', sysdate(), '', null, '评论管理菜单');

-- 4) 按钮权限（F 类型，不生成路由，只用于 v-hasPermi / @PreAuthorize 校验）
--    权限字符与页面代码里的 v-hasPermi 完全一致，改代码时记得同步这里
-- 商品管理 / 品牌管理
insert into sys_menu values(21000, '删除', 2007, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'product:brand:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21001, '新增/修改', 2007, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'product:brand:save', '#', 'admin', sysdate(), '', null, '');
-- 商品管理 / 属性分组
insert into sys_menu values(21002, '删除', 2008, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'product:attrgroup:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21003, '新增/修改', 2008, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'product:attrgroup:save', '#', 'admin', sysdate(), '', null, '');
-- 商品管理 / 规格参数
insert into sys_menu values(21004, '删除', 2009, 5, '', '', '', '', 1, 0, 'F', '0', '0', 'product:attr:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21005, '新增/修改', 2009, 6, '', '', '', '', 1, 0, 'F', '0', '0', 'product:attr:save', '#', 'admin', sysdate(), '', null, '');
-- 订单管理 / 订单列表
insert into sys_menu values(21006, 'close', 2017, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'order:order:close', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21007, 'delivery', 2017, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'order:order:delivery', '#', 'admin', sysdate(), '', null, '');
-- 订单管理 / 订单明细
insert into sys_menu values(21008, '删除', 2018, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'order:orderitem:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21009, '新增/修改', 2018, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'order:orderitem:save', '#', 'admin', sysdate(), '', null, '');
-- 订单管理 / 操作历史
insert into sys_menu values(21010, '删除', 2019, 5, '', '', '', '', 1, 0, 'F', '0', '0', 'order:orderoperatehistory:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21011, '新增/修改', 2019, 6, '', '', '', '', 1, 0, 'F', '0', '0', 'order:orderoperatehistory:save', '#', 'admin', sysdate(), '', null, '');
-- 订单管理 / 退货申请
insert into sys_menu values(21012, 'audit', 2020, 7, '', '', '', '', 1, 0, 'F', '0', '0', 'order:orderreturnapply:audit', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21013, 'receive', 2020, 8, '', '', '', '', 1, 0, 'F', '0', '0', 'order:orderreturnapply:receive', '#', 'admin', sysdate(), '', null, '');
-- 订单管理 / 退货原因
insert into sys_menu values(21014, '删除', 2021, 9, '', '', '', '', 1, 0, 'F', '0', '0', 'order:orderreturnreason:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21015, '新增/修改', 2021, 10, '', '', '', '', 1, 0, 'F', '0', '0', 'order:orderreturnreason:save', '#', 'admin', sysdate(), '', null, '');
-- 订单管理 / 订单设置
insert into sys_menu values(21016, '删除', 2024, 11, '', '', '', '', 1, 0, 'F', '0', '0', 'order:ordersetting:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21017, '新增/修改', 2024, 12, '', '', '', '', 1, 0, 'F', '0', '0', 'order:ordersetting:save', '#', 'admin', sysdate(), '', null, '');
-- 营销管理 / 优惠券
insert into sys_menu values(21018, '删除', 2025, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:coupon:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21019, 'publish', 2025, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:coupon:publish', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21020, '新增/修改', 2025, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:coupon:save', '#', 'admin', sysdate(), '', null, '');
-- 营销管理 / 满减活动
insert into sys_menu values(21021, '删除', 2027, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:skufullreduction:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21022, '新增/修改', 2027, 5, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:skufullreduction:save', '#', 'admin', sysdate(), '', null, '');
-- 营销管理 / 阶梯价格
insert into sys_menu values(21023, '删除', 2028, 6, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:skuladder:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21024, '新增/修改', 2028, 7, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:skuladder:save', '#', 'admin', sysdate(), '', null, '');
-- 营销管理 / 会员价格
insert into sys_menu values(21025, '删除', 2029, 8, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:memberprice:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21026, '新增/修改', 2029, 9, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:memberprice:save', '#', 'admin', sysdate(), '', null, '');
-- 营销管理 / 秒杀活动
insert into sys_menu values(21027, '删除', 2030, 10, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:seckillpromotion:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21028, '新增/修改', 2030, 11, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:seckillpromotion:save', '#', 'admin', sysdate(), '', null, '');
-- 营销管理 / 秒杀场次
insert into sys_menu values(21029, '删除', 2031, 12, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:seckillsession:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21030, '新增/修改', 2031, 13, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:seckillsession:save', '#', 'admin', sysdate(), '', null, '');
-- 营销管理 / 秒杀商品
insert into sys_menu values(21031, '删除', 2032, 14, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:seckillskurelation:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21032, '新增/修改', 2032, 15, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:seckillskurelation:save', '#', 'admin', sysdate(), '', null, '');
-- 营销管理 / 秒杀通知
insert into sys_menu values(21033, '删除', 2033, 16, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:seckillskunotice:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21034, '新增/修改', 2033, 17, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:seckillskunotice:save', '#', 'admin', sysdate(), '', null, '');
-- 营销管理 / 首页广告
insert into sys_menu values(21035, '删除', 2034, 18, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:homeadv:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21036, '新增/修改', 2034, 19, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:homeadv:save', '#', 'admin', sysdate(), '', null, '');
-- 营销管理 / 首页专题
insert into sys_menu values(21037, '删除', 2035, 20, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:homesubjectspu:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21038, '新增/修改', 2035, 21, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:homesubjectspu:save', '#', 'admin', sysdate(), '', null, '');
-- 营销管理 / 专题管理
insert into sys_menu values(21039, '删除', 2036, 22, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:homesubject:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21040, '新增/修改', 2036, 23, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:homesubject:save', '#', 'admin', sysdate(), '', null, '');
-- 营销管理 / 优惠券分类关联
insert into sys_menu values(21041, '删除', 2038, 24, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:couponspucategoryrelation:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21042, '新增/修改', 2038, 25, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:couponspucategoryrelation:save', '#', 'admin', sysdate(), '', null, '');
-- 营销管理 / 优惠券商品关联
insert into sys_menu values(21043, '删除', 2039, 26, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:couponspurelation:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21044, '新增/修改', 2039, 27, '', '', '', '', 1, 0, 'F', '0', '0', 'coupon:couponspurelation:save', '#', 'admin', sysdate(), '', null, '');
-- 会员管理 / 会员列表
insert into sys_menu values(21045, '删除', 2040, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'member:member:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21046, '新增/修改', 2040, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'member:member:save', '#', 'admin', sysdate(), '', null, '');
-- 会员管理 / 会员等级
insert into sys_menu values(21047, '删除', 2041, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'member:memberlevel:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21048, '新增/修改', 2041, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'member:memberlevel:save', '#', 'admin', sysdate(), '', null, '');
-- 库存管理 / 仓库维护
insert into sys_menu values(21049, '删除', 2044, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'ware:wareinfo:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21050, '新增/修改', 2044, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'ware:wareinfo:save', '#', 'admin', sysdate(), '', null, '');
-- 库存管理 / 商品库存
insert into sys_menu values(21051, '删除', 2045, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'ware:waresku:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21052, '新增/修改', 2045, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'ware:waresku:save', '#', 'admin', sysdate(), '', null, '');
-- 库存管理 / 采购单
insert into sys_menu values(21053, '删除', 2046, 5, '', '', '', '', 1, 0, 'F', '0', '0', 'ware:purchase:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21054, '新增/修改', 2046, 6, '', '', '', '', 1, 0, 'F', '0', '0', 'ware:purchase:save', '#', 'admin', sysdate(), '', null, '');
-- 库存管理 / 采购明细
insert into sys_menu values(21055, '新增/修改', 2047, 7, '', '', '', '', 1, 0, 'F', '0', '0', 'ware:purchasedetail:save', '#', 'admin', sysdate(), '', null, '');
-- 库存管理 / 库存工作单
insert into sys_menu values(21056, '删除', 2048, 8, '', '', '', '', 1, 0, 'F', '0', '0', 'ware:wareordertask:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21057, '新增/修改', 2048, 9, '', '', '', '', 1, 0, 'F', '0', '0', 'ware:wareordertask:save', '#', 'admin', sysdate(), '', null, '');
-- 库存管理 / 工作单明细
insert into sys_menu values(21058, '删除', 2049, 10, '', '', '', '', 1, 0, 'F', '0', '0', 'ware:wareordertaskdetail:delete', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values(21059, '新增/修改', 2049, 11, '', '', '', '', 1, 0, 'F', '0', '0', 'ware:wareordertaskdetail:save', '#', 'admin', sysdate(), '', null, '');
-- 内容管理 / 评论管理
insert into sys_menu values(21060, 'audit', 2052, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'product:spucomment:audit', '#', 'admin', sysdate(), '', null, '');

-- 5) 可选：建一个「商城运营」角色并授予以上全部菜单（不想手工勾选时执行）
--    角色 id=100，权限字符 mall:ops；菜单授权用父菜单自动递归子菜单的写法
-- insert into sys_role values(100, '商城运营', 'mall:ops', 3, 3, 1, 1, '0', '0', 'admin', sysdate(), '', null, '只看商品/订单/营销/会员/库存/内容');
-- insert into sys_role_menu(role_id, menu_id) select 100, menu_id from sys_menu where menu_id between 2000 and 29999;
-- 然后用 admin 在「用户管理」新建用户并分配「商城运营」角色即可。
