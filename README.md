# 方块商城（fkmall）

仿京东的微服务电商项目，采用 Spring Cloud 微服务 + Vue 3 前后端分离架构，已完成 Docker 化、Kubernetes（k3s）集群部署与 Jenkins CI/CD 自动化构建发布。

## 项目组成

| 模块 | 说明 |
|---|---|
| `fk-vue` | C 端商城前端（Vue 3 + Vite + Pinia + Vue Router），首页、商品详情、搜索、购物车、订单、会员、优惠券、秒杀等 |
| `fk-admin` | 管理后台前端（RuoYi-Vue3） |
| `fkmall-gateway` | 网关（Spring Cloud Gateway），统一 `/api` 路由、Host 路由与前端静态托管 |
| `fkmall-auth-server` | 认证登录服务 |
| `fkmall-product` | 商品服务（分类、品牌、属性、SKU） |
| `fkmall-search` | 检索服务（Elasticsearch + IK 分词） |
| `fkmall-cart` | 购物车服务（Redis） |
| `fkmall-order` | 订单服务（下单、支付、取消） |
| `fkmall-member` | 会员服务 |
| `fkmall-coupon` | 优惠券服务 |
| `fkmall-seckill` | 秒杀服务（Redis 预扣库存 + 分布式锁） |
| `fkmall-ware` | 仓储服务（库存） |
| `fkmall-third-party` | 第三方接口（OSS、短信、高德地图） |
| `fkmall-aigc` | AIGC 服务（阿里云百炼 DashScope：文本对话、文生图） |
| `fkmall-common` | 公共模块（ES 模型、工具类等） |
| `RuoYi` | 后台管理服务（ruoyi-admin） |

## 技术栈

- **后端**：Java 17、Spring Boot 3.3.5、Spring Cloud 2023.0.3、Spring Cloud Alibaba 2023.0.3.4、MyBatis-Plus 3.5.9、Sentinel、Seata（可启用）
- **AI**：Spring AI 1.0.0 + Spring AI Alibaba 1.0.0.2（阿里云百炼 DashScope，仅 `fkmall-aigc` 使用）
- **前端**：Vue 3、Vite、Pinia、Vue Router、Element Plus（管理后台）
- **中间件**：MySQL 8.0、Redis 7、Nacos 2.4.3、RabbitMQ 3.13、Elasticsearch 8.13.4（IK 分词）、xxl-job 2.4.2
- **部署**：Ubuntu 24.04、k3s（Kubernetes）、Traefik Ingress、cert-manager（Let's Encrypt HTTPS）、Docker Compose、私有镜像仓库 Registry
- **CI/CD**：Jenkins（Pipeline）+ GitHub + 私有镜像仓库

## 功能特性

- 商品浏览、分类、搜索（ES + IK 分词）、商品详情
- 用户注册登录（Spring Session + Cookie）
- 购物车、订单确认、提交、支付、取消
- 优惠券领取与使用
- 秒杀活动（Redis 库存预扣、分布式锁、MQ 异步下单）
- 后台管理：商品、优惠券、秒杀、订单、系统管理等（RuoYi）
- AIGC：文本对话（通义千问，带会话记忆）、文生图（通义万相），配置全部放 Nacos

## 部署与运维

完整的服务器部署架构、域名清单、HTTPS 证书、Jenkins 任务与常用运维命令见：

- [部署说明.md](./部署说明.md)

线上环境入口：

- 商城首页：https://fkmall.work
- 管理后台：https://admin.fkmall.work
- Jenkins：https://jenkins.fkmall.work

## 本地开发

1. 启动本地中间件（Nacos、MySQL、Redis、RabbitMQ、Elasticsearch 等）；
2. 在 Nacos 中导入各服务配置（每个服务一个 `<service>.yaml`）；
3. 依次启动 `fkmall-gateway` 与各微服务（默认读取 `application.yml` 中的本地环境配置）；
4. 前端在 `fk-vue` / `fk-admin` 目录执行 `npm install`、`npm run dev`。

## CI/CD 流程

```
本地修改代码 → 推送 GitHub 分支（master / fk-vue / fk-admin）
→ Jenkins 构建（Maven 打包 / npm 构建）
→ Docker build & push 到私有镜像仓库
→ kubectl set image 更新 Deployment 并等待滚动发布完成
```

- 全量构建任务：`fkmall-ci`
- 单服务任务：`fkmall-<服务名>`
- 前端任务：`fkmall-fk-vue`、`fkmall-fk-admin`

## 目录结构

```
fkmall/
├── fkmall-aigc/          # AIGC 服务（阿里云百炼）
├── fkmall-auth-server/   # 认证服务
├── fkmall-cart/          # 购物车服务
├── fkmall-common/        # 公共模块
├── fkmall-coupon/        # 优惠券服务
├── fkmall-gateway/       # 网关
├── fkmall-member/        # 会员服务
├── fkmall-order/         # 订单服务
├── fkmall-product/       # 商品服务
├── fkmall-search/        # 检索服务
├── fkmall-seckill/       # 秒杀服务
├── fkmall-third-party/   # 第三方服务
├── fkmall-ware/          # 仓储服务
├── RuoYi/                # 后台管理服务
├── ci/                   # 镜像构建 Dockerfile
├── Jenkinsfile           # CI/CD 流水线
├── pom.xml               # Maven 聚合 POM
├── 部署说明.md            # 部署文档
├── LICENSE               # MIT 许可证
└── README.md
```

## License

[MIT](./LICENSE) © 2026 yichen1232
