# IRIS Docker 部署

业务容器加入与中间件**同一 Docker 网络**；Spring profile = `prod`（Nacos 命名空间 `iris-prod`）。

中间件需已存在（勿被 `docker compose down` 误删）：`mysql_server` / `redis_server` / `nacos` / `mq` / `minio_server`。

更完整说明见仓库 [docs/deployment.md](../../docs/deployment.md)。

## 1. 本机打包

```powershell
cd <仓库根目录>
powershell -ExecutionPolicy Bypass -File .\scripts\pack-docker.ps1
```

产物：本目录下的 `jars/`、`front-dist/`、compose、nginx、Dockerfile。

## 2. 同步 Nacos iris-prod（可选）

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\publish-nacos-prod.ps1 `
  -NacosHost "<host>:8848" -Username nacos -Password "<password>"
```

抽查：`shard-mysql.yml` → `mysql_server`，`shard-redis.yml` → `redis_server`，MinIO → `http://minio:9000`（需为 MinIO 容器配置别名 `minio`）。

## 3. 上传

将本目录同步到服务器，例如 `/opt/iris`。复制环境变量模板：

```bash
cp .env.example .env
# 编辑 IRIS_NET=中间件所在网络名
```

查网络名：

```bash
docker inspect nacos --format '{{range $k,$v := .NetworkSettings.Networks}}{{println $k}}{{end}}'
```

## 4. 启动

```bash
cd /opt/iris

# 4G 推荐：登录链路
docker compose --profile core up -d --build

# 文档模块（额外内存）
# docker compose --profile docs up -d

# 含 agent / review / msg（内存充足时）
# docker compose --profile all up -d

docker compose ps
free -h
```

## 5. 访问

- 前端：`http://<服务器IP>/`（安全组放行 **80**）
- API：`http://<服务器IP>/iris/...`
- Nginx 限流：登录约 2r/s，其它 API 约 10r/s

## 常用命令

```bash
docker compose logs -f iris-gateway
docker compose restart iris-auth
docker compose --profile core down   # 只停业务
```

## OCR（iris-agent）

仅 `--profile all` 时构建 `Dockerfile.agent`。默认 `IRIS_OCR_ENABLED=false`。验证：

```bash
docker compose --profile all up -d iris-agent
docker compose exec iris-agent tesseract --list-langs
```

## 4G 内存注意

中间件本身占用很高。不要一次拉起全部 Java 服务。

| Profile | 说明 |
|---------|------|
| `core` | gateway + auth + system + front |
| `docs` | + file + document |
| `all` | + review + msg + agent，4G 极易 OOM |

若机器卡死：云控制台重启 → 先起中间件 → 再 `core`。

登录出现 Feign `unexpected end of stream` 时，优先检查 `iris-system` 是否被 OOM 杀掉（`docker stats` / `dmesg`）。
