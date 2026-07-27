# Configuration

## Spring Profile

| Profile | 用途 |
|---------|------|
| `dev`（默认） | 本地 / 开发；Nacos 命名空间通常为 `iris-dev` |
| `prod` | Docker；`server-addr: nacos:8848`，命名空间 `iris-prod` |

Docker 通过环境变量 `SPRING_PROFILES_ACTIVE=prod` 激活。

## Nacos 配置清单（建议）

| DataId | 用途 |
|--------|------|
| iris-self.yml | 安全、MinIO、MQ 业务交换机、邮件模板等公共业务配置 |
| shard-mysql.yml | 数据源 |
| shard-redis.yml | Redis |
| shard-mybatis-plus.yml | MyBatis-Plus |
| shard-spring.yml | 其它 Spring 公共项 |
| shard-rabbitMQ.yml | RabbitMQ |
| iris-system.yml / iris-file.yml / … | 各服务专有配置 |
| iris-agent-prompt-*.txt | Agent 系统提示词 |

Group 默认：`DEFAULT_GROUP`。

## iris-self.yml 关键字段

```yaml
iris:
  security:
    issuer: iris
    secret: <至少足够长的随机串>
    internal-token: <服务间内部调用令牌>
    access-token-expire: 30      # 分钟
    refresh-token-expire: 7     # 天
  minio:
    endpoint: http://minio:9000 # 勿用带下划线的主机名
    access-key: <ak>
    secret-key: <sk>
    bucket-name: iris
```

缺少 `access-token-expire` / `refresh-token-expire` 时，gateway / 相关服务会直接启动失败。

## import 位置

各服务的 `optional:nacos:...` 写在 **`application-dev.yml` / `application-prod.yml`**，与 Nacos 连接信息同文件，避免主 `application.yml` 过早 import 导致读到空配置。

## 环境变量（Docker）

| 变量 | 说明 |
|------|------|
| `SPRING_PROFILES_ACTIVE` | 通常为 `prod` |
| `JAVA_OPTS` | 堆与 GC；compose 已按 profile 给出默认值 |
| `IRIS_OCR_ENABLED` | agent OCR，4G 默认 `false` |
| `TESSDATA_PREFIX` | OCR 语言包目录 |
| `IRIS_NET` | compose 外部网络名（写在 `.env`） |

## 前端

| 变量 | 说明 |
|------|------|
| `VITE_API_BASE_URL` | 生产构建一般为 `/iris`（由 Nginx 反代） |

## 安全提醒

仓库中的 `application-*.yml` 若仍含示例口令，开源或分享前请改为占位符，并从 Nacos / 环境变量注入真实值。详见 [../SECURITY.md](../SECURITY.md)。
