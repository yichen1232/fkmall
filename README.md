# 方块商城 · 管理端（RuoYi-Vue3）

仿京东全栈商城的**管理后台前端**：商品、订单、营销、会员、库存、内容六大模块 + 首页经营看板。
基于 [若依 v3.8.7](https://gitee.com/y_project/RuoYi-Vue) 的 Vue3 模板改造，接口全部对接方块商城的后端微服务（Spring Cloud Alibaba）。

| 仓库 | 分支 | 说明 |
|---|---|---|
| `fkmall` | `master` | 后端：网关 + 10 个业务微服务（商品/订单/会员/营销/库存/购物车/秒杀/检索/认证/第三方）+ 内置若依后端 `ruoyi-admin` |
| **`RuoYi-Vue3`** | **`fk-admin`** | **本仓库：管理端**（Vue3 + Element Plus + Vite） |
| `fk-vue` | `fk-vue` | C 端商城前台（Vue3 + TypeScript） |

三个目录是同一个 Gitee 仓库的不同分支。

---

## 一、功能模块

| 模块 | 菜单 / 页面 | 说明 |
|---|---|---|
| 首页看板 | `views/index.vue` | 订单数、销售额；管理员额外：用户数量、商家数量、增长柱状图、热门商品 Top10；商家视角额外：成本、利润、平台抽成、实际到手 + 本店 Top10 |
| 商品管理 | 分类维护、品牌管理、属性分组、规格参数、销售属性、商品列表(SPU)、商品维护(SKU) | SKU 列表支持预览/评论/更多（图片、营销、库存）、包邮开关与表头一键设置 |
| 订单管理 | 订单列表、退货处理、退货原因、退款管理、支付信息、订单设置 | 订单详情、发货（快递公司 + 自动运单号）、关闭、退货审核/收货 |
| 营销管理 | 优惠券、购物券、满减活动、阶梯价格、会员价格、秒杀活动/场次/商品/通知、首页广告、专题、领取历史 | 优惠券支持图片上传（OSS 直传）、发布/下架、发放记录 |
| 会员管理 | 会员列表、会员等级、成长值日志、会员统计 | 积分/成长值变化记录 + 会员增长趋势（ECharts） |
| 库存管理 | 仓库维护、商品库存、采购单、采购明细、库存工作单 | 采购单收货/完成、运费录入、按 SKU 查库存 |
| 内容管理 | 评论管理（已实现）、内容列表 / 内容分类（占位页） | 评论审核（显示/隐藏、批量）；内容模块后端尚未建模 |

系统管理（用户/角色/菜单/部门/字典/日志/监控/代码生成）沿用若依原生功能。

---

## 二、技术栈

Vue 3.4 · Element Plus 2.4.3 · Vite 5 · Pinia 2.1 · Vue Router 4 · Axios 0.27 · ECharts 5.4 · Sass

权限指令 `v-hasPermi`、字典、代码生成等均沿用若依 v3.8.7。

---

## 三、前后端如何对接

```
浏览器 :80  ──/api/**──▶  网关 :88  ──▶  product 10000 / order 9010 / member 8000 /
                                        coupon 7000 / ware 11000 / cart 40000 /
                                        search 12000 / seckill 25000 / auth 20000 /
                                        third-party 30000
                          └─兜底──▶  ruoyi-admin 8080（/api/system/**、登录、菜单等）
```

- 前端 `baseURL = /api`，由 Vite 代理到网关（见 `vite.config.js` 的 `server.proxy`）
- 备用通道 `/dev-api` 直连 `http://localhost:8080`（不经过网关）
- **响应契约**：业务接口统一返回 `R`，`code = 0` 表示成功；分页返回 `{ page: { totalCount, pageSize, totalPage, currPage, list } }`。
  若依的 `request` 会把 `code === 0` 兜底成 `200`，所以两套协议能共存
- **时间格式**：业务接口返回带时区的 ISO 字符串（`2026-01-07T16:00:00.000+00:00`），若依的 `parseTime` 解析不了，页面里用本地格式化函数
- **商户视角**：网关按登录账号向微服务注入 `X-Merchant-Id`（= `sys_dept.dept_id`），管理员不注入 → 看板/列表自动切换成"全平台 / 本店"

---

## 四、快速开始

前置：Node 18+；后端至少启动 `Nacos`、`网关 88`、`ruoyi-admin 8080` 和需要的业务微服务；MySQL / Redis / RabbitMQ 就绪。

```bash
# 安装依赖
npm install --registry=https://registry.npmmirror.com

# 启动（默认 http://localhost:80，被占用时 Vite 会自动换端口）
npm run dev

# 打包
npm run build:prod
```

**账号**

| 账号 | 密码 | 角色 | 看到的数据 |
|---|---|---|---|
| `admin` | `admin123` | 超级管理员 | 全平台 |
| `huawei` / `xiaomi` / `apple` | `123456` | 商户 | 各自店铺（演示数据，见 `docs/sql/merchant-users-hot-products.sql`） |

**菜单**：首次运行需执行 `fkmall/RuoYi/sql/mall_menu.sql`，否则侧边栏没有商城六大模块（含按钮权限标识）。

**图片上传**：走阿里云 OSS 直传，需要 `fkmall-third-party`（30000）在跑；前端调 `/thirdparty/oss/policy` 取凭证（见 `src/components/OssUpload`）。

---

## 五、环境变量

`.env.development`

```ini
VITE_APP_TITLE   = 方块商城管理后台
VITE_APP_BASE_API = '/api'            # 走网关
VITE_APP_MALL_URL = 'http://localhost:5173'   # 商品「预览」新窗口打开 C 端详情用
```

`.env.production`

```ini
VITE_APP_BASE_API = '/prod-api'
VITE_APP_MALL_URL = 'https://fkmall.work'
```

---

## 六、目录结构（商城相关）

```
src/
├── api/                     # 接口封装（含 thirdparty/oss）
├── components/
│   ├── OssUpload/           # 阿里云 OSS 直传组件
│   └── DevPlaceholder/      # 占位页组件（内容列表/内容分类在用）
├── views/
│   ├── index.vue            # 首页看板（管理员/商家双视角）
│   ├── product/             # 分类、品牌、属性、SPU、SKU 列表
│   ├── order/               # 订单、发货、退货、退款、支付、设置
│   ├── coupon/              # 优惠券、满减、阶梯价、会员价、秒杀、广告专题
│   ├── member/              # 会员、等级、积分/成长值、统计
│   ├── ware/                # 仓库、库存、采购、工作单
│   └── content/             # 评论管理（内容列表/分类为占位页）
├── utils/request.js         # axios 封装（401 清 token 回登录）
└── permission.js            # 路由守卫（拉取用户信息与菜单）
```

---

## 七、常见问题

1. **打开页面提示「系统接口 401 异常」或白屏**
   token 过期后 `/getInfo`、`/logout` 都返回 401，旧代码会卡在登录页。已修 `utils/request.js` + `permission.js`（清 token 并跳登录）。仍出现就清一下 localStorage 重新登录。
2. **侧边栏没有商城菜单**
   没执行 `fkmall/RuoYi/sql/mall_menu.sql`，或当前账号角色没有对应菜单权限。
3. **接口 503 Service Unavailable**
   网关找不到实例：对应微服务没启动或没注册到 Nacos。
4. **上传图片失败**
   `fkmall-third-party` 未启动，或后端 OSS 配置缺失。
5. **首页看板没有数字**
   `fkmall-order` 没启动，或时间段内没有订单数据（看板按 `oms_order.create_time` 统计）。
6. **列表里的时间显示 `Invalid Date`**
   接口返回带时区 ISO 字符串，用页面内的本地格式化，不要用若依 `parseTime`。

---

## 八、相关文档与数据

- 管理端接口与业务规则说明（工作区根目录）：`docs/管理端接口设计提示.md`
- 演示数据脚本：`docs/sql/*.sql`（优惠券、会员、订单、评论、采购成本、包邮等，可重复执行）
- 菜单与按钮权限 SQL：`fkmall/RuoYi/sql/mall_menu.sql`

---

## 九、版权

本项目基于 [RuoYi-Vue3](https://gitee.com/y_project/RuoYi-Vue)（MIT License）二次开发，保留若依原有版权声明与 `LICENSE`。
