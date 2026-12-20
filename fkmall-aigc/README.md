# fkmall-aigc

方块商城 AIGC 微服务：接入**阿里云百炼（DashScope）**，提供文本对话与文生图能力。

- 技术栈：Spring Boot 3.3.5 / Spring Cloud 2023.0.3 / Spring AI 1.0.0 / Spring AI Alibaba 1.0.0.2
- 服务名：`fkmall-aigc`　端口：`32000`　Sentinel 客户端端口：`8730`
- 不连数据库：会话记忆先用进程内内存（`MessageWindowChatMemory`），重启清空
- 包名：`com.fangkuai.fk.aigc`
- 网关前缀：`/api/aigc/**`（网关剥掉 `/api` 后转发到本服务的 `/aigc/**`）

## 接口

| 方法 | 网关路径 | 说明 |
|---|---|---|
| GET | `/api/aigc/ping` | 冒烟测试/探针，返回当前加载的模型名，不调百炼 |
| POST | `/api/aigc/chat` | 文本对话，`{ "message": "你好", "conversationId": "可选" }` |
| POST | `/api/aigc/image` | 文生图，`{ "prompt": "一只橘猫，电商主图风格" }` |
| DELETE | `/api/aigc/chat/{conversationId}` | 清除某个会话的记忆 |

返回格式沿用 `com.fangkuai.common.utils.R`：`code=0` 成功，失败时 `code=400/500`、`msg` 为中文提示。

### 调用示例

```bash
# 健康检查
curl http://服务器地址:32000/aigc/ping
# 经网关
curl http://服务器地址:88/api/aigc/ping

# 对话（首次不传 conversationId，返回体里的 conversationId 下次带上）
curl -X POST http://服务器地址:88/api/aigc/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"帮我写一段春季连衣裙的商品卖点，100字以内"}'

# 文生图
curl -X POST http://服务器地址:88/api/aigc/image \
  -H "Content-Type: application/json" \
  -d '{"prompt":"白色连衣裙，春季，电商主图风格，浅色背景"}'
```

## Nacos 配置（重要配置都在这里）

- 命名空间：线上 `fkmall`；本地写你实际使用的命名空间（`application.yml` 默认 public）
- Data ID：`fkmall-aigc.yaml`
- Group：`DEFAULT_GROUP`
- 格式：YAML

完整内容见 [`nacos/fkmall-aigc.yaml`](./nacos/fkmall-aigc.yaml)，核心配置：

```yaml
spring:
  ai:
    dashscope:
      api-key: sk-请替换为阿里云百炼API-Key
      base-url: https://dashscope.aliyuncs.com
      chat:
        enabled: true
        options:
          model: qwen-plus
          temperature: 0.7
      image:
        enabled: true
        options:
          model: wanx2.1-t2i-turbo
          width: 1024
          height: 1024
          n: 1
fkmall:
  aigc:
    system-prompt: |
      你是方块商城的 AI 购物助手，请用简洁、友好的中文回答用户问题。
      不要编造不存在的商品、价格、订单或优惠信息。
    memory-max-messages: 20
```

> `api-key` 没配时服务会启动失败（Spring AI Alibaba 的 fail-fast 校验），所以**先建 Nacos 配置再启动服务**。
> 修改 Nacos 里的配置后，重新发布配置并 `kubectl -n fkmall rollout restart deploy/fkmall-aigc` 重启服务生效。

## 本地启动

1. 在本地 Nacos（`192.168.150.103:8848`）建好 `fkmall-aigc.yaml`（用上面的示例，填真实 Key；本地如需独立命名空间，把命名空间 ID 写到 `application.yml` 的 `spring.cloud.nacos.config.namespace` 与 `discovery.namespace`）。
2. 在仓库根目录执行：
   ```bash
   mvn -pl :fkmall-aigc -am -Dmaven.test.skip=true package
   java -jar fkmall-aigc/target/fkmall-aigc-0.0.1-SNAPSHOT.jar
   ```
3. 访问 `http://localhost:32000/aigc/ping`。

## 部署接入（已同步改好仓库内文件）

- 根 `pom.xml`：已加 `<module>fkmall-aigc</module>`
- `fkmall-gateway/src/main/resources/application.yml`：已加 `aigc_route`（`/api/aigc/**` → `lb://fkmall-aigc`）
- `Jenkinsfile`：`SERVICES` 已加 `fkmall-aigc`
- `ci/jenkins-create-jobs.groovy`：已加 `fkmall-aigc` 任务名
- 服务器 k8s：把 [`ci/k8s-fkmall-aigc.yaml`](../ci/k8s-fkmall-aigc.yaml) 里的 Deployment + Service 追加到 `/opt/fkmall/k8s/40-services.yaml` 并 `kubectl apply`
- 然后在 Jenkins 里执行一次 `fkmall-ci`（或手动建 `fkmall-aigc` 任务）构建镜像并滚动更新
- 商城前端开发期走 Vite 的 `/api` 兜底代理到网关，不需要额外加代理；线上经网关 `/api/aigc/**` 直接可用

## 下一步可扩展的点

- 会话记忆从内存换成 Redis/MySQL（实现 `ChatMemoryRepository` 即可，参考 `MessageWindowChatMemory` 用法）
- 把文生图返回的临时 URL 转存到 OSS（复用三方服务/OSS SDK）再入库
- 商品文案生成、商品图生成、AI 客服等业务接口，以及后台管理端接口
- 统一鉴权与 Sentinel 限流（AI 接口按次计费，上线前务必加）
