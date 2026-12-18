# fk-vue —— 方块商城前端（Vue 3 分离模式）

仿京东全栈练习项目的**前端**。原来所有页面由 `fkmall` 后端用 Thymeleaf 渲染，
现在逐页迁移到这里：后端只负责给 JSON，页面结构/样式/交互全在 Vue 里。

- 旧版（只读参照，不要改）：`../templates版本/`
- 后端（只改前端相关代码，不动 service/business）：`../fkmall/`

## 快速开始

```bash
npm install          # 首次
npm run dev          # http://localhost:5173
npm run build        # 类型检查 + 打包到 dist/
```

> **本机注意**：PowerShell 执行策略会拦 `npm.ps1`。用 `npm.cmd run dev`，或在
> `cmd /c` 里执行。
> **给 AI/沙箱环境**：装依赖时全局缓存目录可能不可写，加
> `--cache .npm-cache`（该目录已在 .gitignore 里）。

后端没启动也能开发：首页分类会依次尝试
`/api/product/web/index/catalog` → `/index/catalog.json` → `/mock/catalog.json`（本地真实数据快照）。

## 目录约定

```
src/
├── api/            # 接口层，一个业务域一个文件
│   ├── http.ts     # axios 实例（baseURL=/api、withCredentials）
│   └── home.ts     # 首页分类
├── components/
│   ├── common/     # 跨页面复用（暂无）
│   └── home/       # 首页专用组件，一屏一个文件
├── layouts/        # 页面骨架（顶部通栏 + 头部 + 导航 + 页脚 + 悬浮条）
├── mock/           # 本地数据：既当开发兜底，也当"接接口前的契约文档"
├── router/         # 路由表 + 未迁移页面的占位
├── stores/         # pinia：category（分类树缓存）、user（登录态）
├── styles/         # base.css：设计变量 + reset + 工具类
├── types/          # 与 Java VO 对齐的 TS 接口
└── views/          # 页面
```

## 接口对照表

| 用途 | 新（Vue 用） | 旧（Thymeleaf 用） | 状态 |
|---|---|---|---|
| 二/三级分类 | `GET /api/product/web/index/catalog` | `GET /index/catalog.json` | 待补；已用老接口 + 本地快照兜底 |
| 一级分类 | `GET /api/product/web/index/categories` | 服务端塞 `model.Categories` | 待补；未就绪时从 catalog 的 key 推导 |
| 秒杀场次 | `GET /api/seckill/getCurrentSeckillSkus` | 同名老接口 | ✅ 已接（没预热 / 当前时段无场次时回退 `mock/home.ts` 并标注「演示数据」） |

补接口的唯一要求：**不要动 service / dao / entity**，只在 `fkmall-product` 里加薄控制器，
路径挂在 `/product/web/**` 下（网关 `/api/product/**` 会剥掉 `/api`）：

```java
@RestController
@RequestMapping("/product/web/index")
@RequiredArgsConstructor
public class WebHomeController {
    private final CategoryService categoryService;

    @GetMapping("/categories")
    public List<CategoryEntity> categories() { return categoryService.getLevel1Categories(); }

    @GetMapping("/catalog")
    public Map<String, List<Catelog2Vo>> catalog() { return categoryService.getCatelogJson(); }
}
```

## 页面迁移清单

> 上面「旧模板」这一列里的 `templates/*.html` 已经**从后端删掉**了（迁移完成后清理，
> 老版本在根目录 `templates版本/` 有一份完整快照，必要时可以从那里翻）。
> 删模板时后端 Java 一行没动，所以**老地址改由这个 SPA 接管**，见下面「老地址兼容」。

| 页面 | 旧模板 | Vue 组件 | 状态 |
|---|---|---|---|
| 首页 | `product/templates/index.html` | `views/home/HomeView.vue` | ✅ 已完成 |
| 分类页 | **原版有、老项目没做**（`html/分类/index.html`） | `views/home/CategoryView.vue` | ✅ 新增（`/category.html`） |
| 搜索页 | `search/templates/list.html` | `views/search/SearchView.vue` | ✅ 已完成 |
| 详情页 | `product/templates/item.html` | `views/item/ItemView.vue` | ✅ 已完成 |
| 购物车 | `cart/templates/cartList.html` | `views/cart/CartView.vue` | ✅ 已完成 |
| 结算页 | `order/templates/confirm.html` | `views/order/ConfirmView.vue` | ✅ 已完成 |
| 等待付款页 | **原版有、老项目没做**（`html/等待付款/index.html`） | `views/order/OrderWaitPayView.vue` | ✅ 新增（`/orderSuccess.html`） |
| 支付页 | `order/templates/pay.html` | `views/order/PayView.vue` | ✅ 已完成（**支付宝沙箱**，见下） |
| 支付结果页 | `order/templates/paySuccess.html` | `views/order/PayResultView.vue` | ✅ 已完成（路由 `/paySuccess`） |
| 我的订单 | `member/templates/orderList.html` | `views/order/OrderListView.vue` | ✅ 已完成（带状态 tab） |
| 订单详情 | —（老版没有独立页） | `views/order/OrderDetailView.vue` | ✅ 新增 |
| 登录/注册 | `auth-server/templates/login.html`、`reg.html` | `views/auth/LoginView.vue`、`RegisterView.vue` | ✅ 已完成 |
| 秒杀页 | —（老版只有秒杀楼层） | `views/seckill/SeckillView.vue` | ✅ 已完成 |
| 加购成功页 | `cart/templates/success.html` | `views/cart/AddToCartSuccessView.vue` | ✅ 已完成（`/addToCartSuccess.html?skuId=`） |
| 秒杀结果页 | `seckill/templates/success.html` | `views/seckill/SeckillResultView.vue` | ✅ 已完成（`/seckillSuccess.html?orderSn=`） |
| 退换货 / 后台管理 | 老版没有 C 端页面；后台是 RuoYi（它自带 Vue3） | — | 不在迁移范围 |

还留在后端的模板：**商城的模板已经全部删干净了**（6 个业务模块的 `src/main/resources/templates` 现在都是空目录）。
只剩 `fkmall-test-sso-client/templates/employees.html`、`fkmall-test-sso-server/templates/login.html` 两个——
那是 SSO 演示模块，跟商城无关，没动。

> 老版遗留的 `order/detail.html`（订单详情，无 Controller 引用）、
> `order/createForWxNative.html`（微信原生扫码支付，`BestPayConfig` 里已经写明本项目不做微信支付）、
> `order/list.html`（老 `/list.html` 跳「我的订单」的兼容壳）也一起删了：
> 前者被 `OrderDetailView` 取代，后两者没有可迁移的功能，`/list.html` 现在由 SPA 的搜索页接管。

导航里还有几个**老版本就没有实现**的入口（`/plus`、`/service`、`/enterprise`、`/member`、`/sitemap`、`/app`），
它们走 `views/PlaceholderView.vue`：不请求接口、不渲染业务内容，只保证不 404。

### 老地址兼容（Vue 路由里同时保留了老版 URL 形式）

后端模板删了以后，老地址由前端路由接管，**站内跳转也都改成老地址形式**，地址栏看起来和老版一致：

| 老地址（老版在哪个域名） | 落到哪个页面 |
|---|---|
| `/`、`/index.html`（fkmall.work） | 首页 `HomeView` |
| `/{skuId}.html`（item.fkmall.work） | 详情页 `ItemView` |
| `/list.html?keyword=…&catalog3Id=…`（search.fkmall.work） | 搜索页 `SearchView`（参数名沿用老页面） |
| `/category.html?catalog1Id=…`（原版「全部分类」页） | 全部分类页 `CategoryView`（老项目没做，这次补的） |
| `/cart.html`（cart.fkmall.work） | 购物车 `CartView` |
| `/addToCartSuccess.html?skuId=…`（cart.fkmall.work） | 加购成功页 `AddToCartSuccessView` |
| `/toTrade`（order.fkmall.work） | 确认订单 `ConfirmView` |
| `/orderSuccess.html?orderSn=…`（原版「等待付款」页） | 等待付款 `OrderWaitPayView`（提交订单后自动跳过来） |
| `/paySuccess?out_trade_no=…`（order.fkmall.work） | 支付结果 `PayResultView` |
| `/memberOrder.html`（member.fkmall.work） | 我的订单 `OrderListView` |
| `/login.html`、`/reg.html`（auth.fkmall.work） | 登录 / 注册 |
| `/seckillSuccess.html?orderSn=…` | 秒杀结果 `SeckillResultView`（老版是 `/kill` 直接渲染 success.html，没有独立地址） |
| `/pay/{orderSn}`、`/order/detail/{orderSn}`、`/seckill` | 老版没有对应地址，沿用新版路径 |

两种形式都能访问（`/cart` 和 `/cart.html` 都进购物车），只是站内链接统一指向老形式。

### 页面由谁返回：网关直接托管 `fk-vue/dist`（不用改 nginx）

模板删了以后，链路上没有 Thymeleaf 可渲染了，所以**网关加了一个 `SpaWebFilter`**（`fkmall-gateway/.../gateway/web/SpaWebFilter.java`）：

```
浏览器 http://fkmall.work/            ┐
       http://item.fkmall.work/3.html │  nginx:80 → 网关:88 ─┬─ GET 非 /api/** → 直接返回 fk-vue/dist（SPA）
       http://auth.fkmall.work/login.html                      └─ /api/**          → 照旧路由到各微服务
```

- dist 里存在的文件（`/assets/*.js`、`/img/**`、`/favicon.ico`）按真实文件返回，带正确 MIME；
- 不存在的路径若没有扩展名或 `*.html`，一律回 `index.html` 交给 vue-router（所以老地址全是 200）；
- `/api`、`/static`、`/error` 前缀和非 GET/HEAD 请求（比如支付宝异步通知 `/payed/notify`）原样放行；
- 找不到 `dist/index.html`（没 `npm run build`）时过滤器自动失效，网关行为跟以前一样，不会把网关搞挂。

dist 目录默认在启动目录附近自动找（`fk-vue/dist`、`../fk-vue/dist`、`../../fk-vue/dist`），
也可以在 `fkmall-gateway` 的 `application.yml` 里用 `fkmall.web.dist-dir` 写死绝对路径。
**前端改完只要 `npm run build` + 刷新浏览器，不用重启网关。**

顺带补了网关里原本缺的 `/api` 路由（以前只有 `/api/product|member|order|ware|coupon|thirdparty`，
登录、检索、购物车、秒杀、`/api/index/catalog.json` 都会落到 `/api/**` 兜底路由（RuoYi）上）：

| 新增路由 | 目标 | 重写 |
|---|---|---|
| `/api/index/**` | fkmall-product | 剥 `/api` |
| `/api/search/**` | fkmall-search | 剥 `/api` |
| `/api/auth/**` | fkmall-auth-server | 剥 `/api` |
| `/api/cart/**` | fkmall-cart | 剥 `/api` |
| `/api/seckill/**` | fkmall-seckill | **剥 `/api/seckill`**（秒杀两个 Controller 映射不对称，见 yml 注释） |

这些 `/api/**` 路由统一 `order: -100`，必须排在按 Host 分发的域名路由前面，
否则在 `search.fkmall.work`、`item.fkmall.work` 下打开前端时，页面里发的 `/api/**`
会被 Host 路由抢走（Host 路由不剥 `/api` 前缀）→ 404。


### 接口一览（Vue 实际调用的后端入口）

| 前端调用 | 后端 | 服务端口 | 说明 |
|---|---|---|---|
| `GET /api/product/web/item/{skuId}` | `WebItemController` | 10000 | 详情页 |
| `GET /api/index/catalog.json` | 老 `IndexController` | 10000 | 首页分类（优先走 BFF 接口，失败回退） |
| `GET /api/search/web/list` | `WebSearchController` | 12000 | 检索 |
| `POST /api/auth/web/**` | `WebAuthController` | 20000 | 登录/注册/验证码/me/退出 |
| `GET/POST /api/member/web/address/**` | `WebMemberAddressController` | 8000 | 收货地址（memberId 取自 session） |
| `GET /api/member/web/account/check-phone?phone=` | `WebMemberAccountController` | 8000 | 注册前手机号查重（只 count，不改业务逻辑） |
| `/api/cart/web/**` | `WebCartController` | 40000 | 购物车 |
| `GET /api/order/web/confirm`、`POST /api/order/web/submit` | `WebOrderController` | 9010 | 结算 + 下单 |
| `GET /api/order/web/alipay/{sn}` | `WebOrderController` | 9010 | 生成支付宝沙箱收银台表单（整页跳转，不是 axios） |
| `GET /api/order/web/payResult` | `WebOrderController` | 9010 | 支付结果：主动查支付宝 + 改订单状态 |
| `GET /api/order/web/pay/{sn}`、`GET /api/order/web/detail/{sn}` | `WebOrderController` | 9010 | 收银台数据 / 订单详情（都校验归属） |
| `POST /api/seckill/seckill/web/kill`、`/warm` | `WebSeckillController` | 25000 | 抢购 / 手动预热 |
| `GET /api/order/order/listWithItem` | 老 `OrderController` | 9010 | 我的订单（支持可选 `status` 筛选，见下） |
| `GET /api/ware/wareinfo/fare` | 老 `WareInfoController` | 11000 | 运费（前端自己算应付金额） |

### 支付结果是怎么确认的

支付宝的**异步** `notify_url` 现在是 `http://127.0.0.1:9010/payed/notify`，公网服务器访问不到本机，
所以真正改订单状态靠的是「**同步跳回 + 主动查询**」这条兜底链路（支付宝推荐的异步+主动双保险）：

1. 收银台跳 `/api/order/web/alipay/{orderSn}`，后端生成支付宝表单，用户用沙箱买家账号付款；
2. 支付宝按 `alipay.return_url` 把浏览器跳回 `/pay/success?out_trade_no=...&trade_no=...`；
3. `PayResultView` 调 `GET /api/order/web/payResult`，后端用 `alipay.trade.query` 主动问一次，
   确认 `TRADE_SUCCESS` / `TRADE_FINISHED` 后走 `orderService.handlePayResult(...)`
   —— 和异步回调**同一个方法**（写 `oms_payment_info` 流水 + 订单状态改「已付款」）；
4. 沙箱回调有时慢几秒，页面没查到「已付款」时会自动重试 3 次。

`return_url` 已改到 Nacos（public 命名空间 `fkmall-order.yaml`）：
`http://localhost:5173/pay/success`。老 Thymeleaf 版要回去用，把它改回
`http://order.fkmall.work/paySuccess` 即可（那条路走 `PayWebController`，逻辑一样）。

想要真正的异步回调：用内网穿透把 9010 暴露到公网，再把 `notify_url` 换成公网地址。

### 我的订单状态筛选

`listWithItem` 走的是 `OrderServiceImpl.queryPageWithItem`，给它加了一个**可选**的 `status` 参数
（不传 = 查全部，行为和老版一致），所以 `OrderListView` 的 tab 是服务端过滤，不是前端假过滤。
另外该查询补了 `order by id desc`，避免分页顺序不稳定。

### 注册时手机号不能重复（三层）

| 层 | 做法 |
|---|---|
| 数据库 | `ums_member.mobile` 上加唯一索引 `uk_ums_member_mobile`（`mobile` 允许 NULL，社交登录用户没手机号不受影响） |
| 后端硬校验 | `MemberServiceImpl.checkPhoneUnique()`（原有）→ 撞号抛 `PhoneException`，接口返回「存在相同的手机号」；并发下被唯一索引拦住时，`MemberController.regist` 把 `DataIntegrityViolationException` 也翻译成同一句提示 |
| 前端预检 | 新增 `GET /api/member/web/account/check-phone?phone=`（`WebMemberAccountController`，只 count 一次）；`RegisterView` 在**获取验证码前**和**提交前**各查一次，重复就提示「该手机号已经注册过了，请直接登录」并给「去登录」链接，不用等 60 秒冷却才知道 |

前端预检失败时（member 服务没起、网络问题）一律放行，交给后端兜底，不因为一个体验优化把注册卡死。

未迁移的路由全部指向 `views/PlaceholderView.vue`（首页链接都能点，不会 404）。


## 首页结构

```
TopBar          顶部通栏（登录态 / 我的订单 / 客服）      components/home/TopBar.vue
SiteHeader      logo + 城市 + 搜索 + 购物车                components/home/SiteHeader.vue
NavStrip        全部商品分类 + 频道入口（sticky）           components/home/NavStrip.vue
HomeHero        190px 分类菜单 | 轮播 + 2 广告 | 右侧面板   components/home/HomeHero.vue
  CategoryMenu   一级分类 + hover 二级/三级面板
  HeroSwiper     自写轮播（淡入淡出 / 自动播放 / 圆点）
  UserPanel / NewsFlash / ServiceGrid
SeckillFloor    倒计时 + 5 卡一页 + 右侧广告                components/home/SeckillFloor.vue
RecommendFloor  10 卡 + 换一批                              components/home/RecommendFloor.vue
TrustBar        正品 / 物流 / 售后 / 价格                   components/home/TrustBar.vue
SiteFooter      页脚（旧版没有，新增）                      components/home/SiteFooter.vue
SideToolbar     右侧悬浮条（旧版左侧 left_floor 换成这个）   components/home/SideToolbar.vue
```

样式策略：**沿用京东版式，但不搬 647KB 的 `GL.css`**。
设计变量全部在 `src/styles/base.css` 的 `:root` 里（颜色/圆角/间距/阴影），
组件只写自己的布局，改主题改一处即可。

图片都在 `public/img/home/`（从 `../html/首页资源/index/img/` 挑选重命名而来），
引用方式 `/img/home/xxx.jpg`，不依赖后端 `/static/**`。

## 已知坑

1. **登录态**：Spring Session 的 `FKMSESSION` Cookie domain 是 `fkmall.work`，
   dev 跑在 `localhost:5173` 时浏览器不会带，所以首页只能显示未登录态。
   要么 dev 用 hosts 把 `fkmall.work` 指向本机 + 代理转发（保持 session 方案不变），
   要么后面统一改成 token（那要动 auth 服务，属于功能类改动，先别动）。
2. **一级分类名称必须以数据库为准**：`src/mock/home.ts` 的 `LEVEL1_NAMES` 是
   `fk_pms.pms_category`（`parent_cid = 0`）的真实名称，改动前先跑一遍：
   ```sql
   SELECT cat_id, sort, name FROM fk_pms.pms_category WHERE parent_cid = 0 ORDER BY cat_id;
   ```
   凭"看着像"猜名称会错（第一版就猜错了 13 个）。
3. **`public/mock/catalog.json` 是快照，不是实时数据**：它拷贝自参考页面，
   当前库里一级分类 1 有 13 个二级分类，快照里只有 12 个。
   商品服务起来后前端会优先走 `/index/catalog.json`（实时），快照只在离线时兜底。
4. **分类中文**：后端返回的 JSON 是 UTF-8，别用 PowerShell 的 `ConvertFrom-Json`
   预览（控制台是 GBK，会显示乱码，看起来像数据坏了）。
5. **不要在 Vue 里写死分类**：老首页是从 `pms_category` 读的，前端写死就变成"假首页"。
