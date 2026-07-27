# Architecture

## 总览

```text
Browser
   │
   ▼
Nginx (iris-front :80)
   ├─ static SPA
   └─ /iris/**  ──►  iris-gateway :8090
                         │
         ┌───────────────┼───────────────┐
         ▼               ▼               ▼
    iris-auth       iris-system     iris-file / document / …
         │               ▲
         └── Feign verify ┘

中间件：Nacos · MySQL · Redis · RabbitMQ · MinIO
```

前端统一请求前缀 `/iris`。网关 `StripPrefix=1` 后按路径转发到各服务，并对非白名单接口做 JWT 校验。

## 微服务

| 服务 | 默认端口 | 职责 |
|------|----------|------|
| iris-gateway | 8090 | 路由、鉴权、访问日志 |
| iris-auth | 8091 | 登录 / 注册 / 刷新 / 登出 / 验证码 |
| iris-system | 8092 | 用户、角色、权限、内部验密 |
| iris-file | 8096 | MinIO 上传、预览、元数据 |
| iris-document | 8097 | 文档业务与审核任务对接 |
| iris-review | 8094 | 工单业务与审核 |
| iris-agent | 8095 | AI 对话助手（可选 OCR） |
| iris-msg | — | 邮件等异步通知 |

端口以各模块 `application.yml` 为准；Docker 内除 gateway / front 外可不映射到宿主机。

## 框架模块（iris-framework）

| 模块 | 作用 |
|------|------|
| iris-framework-common | 统一结果、错误码、分页等 |
| iris-framework-web | 全局异常、访问日志、Knife4j |
| iris-framework-security | JWT、网关头、内部 Token |
| iris-framework-cache | Redis / Redisson 封装 |
| iris-framework-mybatis | MyBatis-Plus 约定 |
| iris-framework-minio | MinIO 客户端 |
| iris-framework-rabbitmq | 消息约定 |
| iris-framework-extract | 文档文本抽取 |
| iris-framework-ai | Agent 相关公共能力 |

## 配置与环境

- **dev**：`application-dev.yml` → 连开发机中间件 + Nacos 命名空间 `iris-dev`
- **prod**：`application-prod.yml` → 容器 DNS 名（`nacos`、`mysql_server`…）+ 命名空间 `iris-prod`

`spring.config.import` 放在 **profile 文件**中（与 Nacos `server-addr` / `namespace` 同文件），避免 Boot 在未加载 profile 前去拉空配置。

## 认证流（登录）

1. 前端 `POST /iris/auth/login`（验证码 + 账号密码）
2. gateway 放行 `/iris/auth/**`，转发到 iris-auth
3. auth 通过 Feign 调 `iris-system` 内部验密接口
4. 签发 access / refresh Token；后续请求由 gateway 校验 JWT 并注入用户头

## 内存与 Profile（部署）

| Compose profile | 包含 | 适用 |
|-----------------|------|------|
| `core` | gateway, auth, system, front | 登录；4G 机器首选 |
| `docs` | file, document | 文档上传 / 管理 |
| `all` | 再加 review, msg, agent | 内存 ≥ 8G 更稳妥 |

Agent、Nacos（默认堆较大）与多 JVM 同时启动时，4G 机器极易触发 cgroup OOM。
