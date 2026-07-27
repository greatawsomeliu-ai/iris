# Local Development

## 环境要求

- JDK 17+
- Maven 3.9+
- Node.js 20+ / npm
- 可访问的 MySQL 8、Redis、Nacos、RabbitMQ、MinIO

建议用 Docker 起中间件，并固定容器名，便于与 `prod` 配置对照。

## 1. 准备 Nacos

1. 创建命名空间，例如 `iris-dev`（namespaceId 可与名称相同，取决于你的 Nacos 版本习惯）。
2. 在 `DEFAULT_GROUP` 下准备至少：
   - `iris-self.yml`（含 `iris.security.*`、`iris.minio.*` 等）
   - `shard-mysql.yml` / `shard-redis.yml` / `shard-mybatis-plus.yml` / `shard-spring.yml`
   - 按服务需要：`shard-rabbitMQ.yml`、`iris-system.yml`、`iris-file.yml`…
3. **不要使用仓库示例中的真实口令**；本地自行生成。

关键字段说明见 [configuration.md](configuration.md)。

## 2. 后端

各服务使用 `spring.profiles.default=dev`。编辑对应模块的 `application-dev.yml`：

- `spring.cloud.nacos.server-addr`
- `username` / `password`
- `discovery.namespace` / `config.namespace` → `iris-dev`

构建公共依赖（首次或框架变更后）：

```bash
cd iris-framework/iris-framework-parent
mvn -DskipTests install

cd ../../iris-code/iris-api
mvn -DskipTests install
```

在 IDE 中启动顺序建议：

1. `iris-gateway`
2. `iris-auth`
3. `iris-system`
4. 按需：`iris-file` → `iris-document` / `iris-review` / `iris-agent` / `iris-msg`

健康检查：gateway `8090` 可访问；Nacos 控制台可见服务实例。

## 3. 前端

```bash
cd iris-front
npm install
# 开发代理或环境变量指向网关，例如 VITE_API_BASE_URL=/iris
npm run dev
```

生产构建：

```bash
# Docker 打包脚本会设置 VITE_API_BASE_URL=/iris
npm run build-only
```

更多前端说明见 [iris-front/README.md](../iris-front/README.md)。

## 4. 常见问题

| 现象 | 排查 |
|------|------|
| Redis 连 `localhost` | Nacos `shard-redis.yml` 未加载；看启动日志是否 `Load config ... success` |
| `access-token-expire 未配置` | `iris-self.yml` 缺失或 import 在错误 profile |
| 登录 500 / Feign EOF | `iris-system` 宕机或 OOM；先保证 system 稳定 |
| 前端 502 | 网关未起或 Nginx 上游错误 |

## 5. 日志

本地不要提交 `*.log`、`login.json` 等调试产物（已由 `.gitignore` 忽略）。
