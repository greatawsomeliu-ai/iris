# IRIS

**IRIS**（Intelligent Review & Inspection System）是一套智能文档 / 工单审核系统：统一登录与 RBAC、文档与工单流转、文件存储，以及基于大模型的对话助手（可选 OCR）。

> 本仓库用于开源分享。上线前请务必替换所有默认密钥与中间件口令，参见 [SECURITY.md](SECURITY.md)。

## 功能概览

- 账号登录 / 注册、验证码、JWT 双 Token
- 用户 / 角色 / 权限（RBAC）
- 文档创建、提交、审核；工单创建、提交、审核
- MinIO 文件上传与预览
- 网关统一前缀 `/iris/**`、Nginx 反向代理与限流
- AI Agent（问答 / 文档助手 / 工单助手，可按内存选开）

## 技术栈

| 层级 | 技术 |
|------|------|
| 前端 | Vue 3 · Vite · TypeScript · Element Plus |
| 后端 | Java 17 · Spring Boot 3.4 · Spring Cloud Gateway · OpenFeign |
| 注册/配置 | Nacos |
| 数据 | MySQL 8 · Redis（Lettuce + Redisson）· RabbitMQ |
| 文件 | MinIO |
| AI | LangChain4j（`iris-agent`）· 可选 Tesseract OCR |

## 仓库结构

```text
IRIS/
├── iris-front/          # 前端
├── iris-code/           # 业务微服务
│   ├── iris-gateway/    # 8090  API 网关
│   ├── iris-auth/       # 8091  认证
│   ├── iris-system/     # 8092  用户权限
│   ├── iris-review/     # 工单审核
│   ├── iris-agent/      # AI 助手
│   ├── iris-file/       # 文件服务
│   ├── iris-document/   # 文档服务
│   ├── iris-msg/        # 消息通知
│   └── iris-api/        # 跨服务 API / Feign 契约
├── iris-framework/      # 公共框架模块
├── deploy/docker/       # Docker 部署（compose / nginx / Dockerfile）
├── scripts/             # 打包与 Nacos 同步脚本
└── docs/                # 详细文档
```

## 快速开始

### 前置依赖

- JDK 17+、Maven 3.9+
- Node.js 20+（前端）
- 已运行的中间件：MySQL、Redis、Nacos、RabbitMQ、MinIO  
  （本地可用 Docker，容器名与端口约定见 [docs/deployment.md](docs/deployment.md)）

### 本地开发（简版）

1. 在 Nacos 创建命名空间（如 `iris-dev`），导入配置（可参考现有 `shard-*.yml` / `iris-self.yml` 结构，**改掉口令**）。
2. 各服务默认 `spring.profiles.default=dev`，按本机环境修改 `application-dev.yml` 中的 Nacos 地址。
3. 后端：在 IDEA 中启动 `iris-gateway`、`iris-auth`、`iris-system`（再按需启动其它服务）。
4. 前端：

```bash
cd iris-front
npm install
npm run dev
```

更完整的步骤见 [docs/local-development.md](docs/local-development.md)。

### Docker 部署（简版）

```powershell
# 本机打包 fat jar + 前端
powershell -ExecutionPolicy Bypass -File .\scripts\pack-docker.ps1
```

将 `deploy/docker/` 上传到服务器后：

```bash
cd /opt/iris   # 或你的部署目录
echo 'IRIS_NET=你的中间件Docker网络名' > .env
docker compose --profile core up -d --build
```

- **`--profile core`**：登录链路（gateway / auth / system / front）—— **4G 内存机器推荐**
- **`--profile docs`**：再开 file / document
- **`--profile all`**：含 review / msg / agent —— 内存不足时极易 OOM

详见 [docs/deployment.md](docs/deployment.md) 与 [deploy/docker/README.md](deploy/docker/README.md)。

## 文档索引

| 文档 | 说明 |
|------|------|
| [docs/architecture.md](docs/architecture.md) | 架构与服务职责 |
| [docs/local-development.md](docs/local-development.md) | 本地开发 |
| [docs/deployment.md](docs/deployment.md) | 生产 / Docker 部署 |
| [docs/configuration.md](docs/configuration.md) | Nacos 与配置项 |
| [SECURITY.md](SECURITY.md) | 安全与密钥 |
| [docs/publishing-github.md](docs/publishing-github.md) | Gitee → GitHub 开源推送 |

## 默认账号（仅开发）

以你环境中初始化的数据为准。常见本地占位账号请在库表或初始化脚本中自行配置，**切勿把生产口令写进仓库**。

## License

本项目采用 [MIT License](LICENSE)。

## 致谢

Spring Cloud Alibaba · Element Plus · LangChain4j · MinIO 等开源社区。
