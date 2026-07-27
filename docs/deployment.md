# Deployment

面向 Docker 部署。中间件与业务容器建议在**同一 Docker 网络**，业务用容器名访问中间件。

## 中间件（需事先存在）

常见容器名约定：

| 容器名 | 用途 | 常用端口 |
|--------|------|----------|
| mysql_server | MySQL 8 | 3306 |
| redis_server | Redis | 6379 |
| nacos | Nacos | 8848, 9848, 9849 |
| mq | RabbitMQ | 5672, 15672 |
| minio_server | MinIO | 9000, 9001 |

> MinIO Java SDK **不接受主机名中的下划线**。请为 MinIO 增加网络别名 `minio`，Nacos 中 endpoint 使用 `http://minio:9000`。

查询网络名：

```bash
docker inspect nacos --format '{{range $k,$v := .NetworkSettings.Networks}}{{println $k}}{{end}}'
```

## 打包

在开发机：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\pack-docker.ps1
```

产物在 `deploy/docker/`：`jars/*.jar`、`front-dist/`、`docker-compose.yml`、`nginx.conf`、Dockerfile 等。

可选：将 `iris-dev` 配置同步到 `iris-prod` 并改写主机名：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\publish-nacos-prod.ps1 `
  -NacosHost "你的Nacos:8848" -SrcTenant "iris-dev" -DstTenant "iris-prod"
```

抽查：`shard-mysql.yml` → `mysql_server`，`shard-redis.yml` → `redis_server`，`iris-self.yml` 中 MinIO → `http://minio:9000`。

## 上传与启动

1. 将 `deploy/docker/` 同步到服务器（如 `/opt/iris`）。**不要**把含密钥的本地笔记一并上传。
2. 写入网络名：

```bash
cd /opt/iris
echo 'IRIS_NET=你的网络名' > .env
```

3. 按内存选择 profile：

```bash
# 4G 推荐：仅登录链路
docker compose --profile core up -d --build

# 需要文档模块
docker compose --profile docs up -d

# 全量（含 agent，内存紧张时勿用）
docker compose --profile all up -d
```

4. 访问：`http://服务器IP/`（需安全组放行 **80**；Nacos 控制台一般为 **8848**）。

## Compose Profile

| Profile | 服务 |
|---------|------|
| `core` | iris-gateway, iris-auth, iris-system, iris-front |
| `docs` | iris-file, iris-document |
| `all` | 上述 + iris-review, iris-msg, iris-agent |

`core` 中登录相关 JVM 限制约 384MB；`docs`/`all` 中其它服务更紧。Nacos 建议在 4G 机器上将 `JVM_XMS`/`JVM_XMX` 降到 `256m`/`512m` 左右。

## 运维命令

```bash
docker compose ps
docker compose logs -f iris-gateway
docker compose restart iris-auth
docker compose --profile core down   # 只停业务，不停中间件
free -h
docker stats --no-stream
```

## 故障与内存

- **502**：上游 gateway 未就绪或崩溃。
- **登录 Feign `unexpected end of stream`**：多为 `iris-system` 被 cgroup OOM 杀掉；先停 `docs`/`all` 多余服务，保证 system 有余量。
- **机器卡死**：云控制台重启 → 先起中间件 → 再 `core`。

更细的操作记录见 [../deploy/docker/README.md](../deploy/docker/README.md)。
