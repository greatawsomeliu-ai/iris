# Security Policy

## 开源前必做

本项目在开发过程中可能在配置文件中留下**示例或真实环境口令**。公开到 GitHub 前请：

1. **轮换**所有已暴露的密码、JWT `secret`、`internal-token`、MinIO AK/SK、Nacos 密码、数据库密码。
2. 将仓库内明文密钥改为占位符（如 `${IRIS_DB_PASSWORD}`），真实值只放在：
   - Nacos 私有配置
   - 服务器环境变量 / Docker secrets
   - 本地未提交的 `application-*.yml` / `.env`
3. 检查历史提交：若密钥曾进过 Git，仅改当前文件不够，需视为已泄露并轮换。
4. 不要提交：
   - `deploy/docker/jars/`、`front-dist/` 构建产物
   - `.env`、私钥、`*.pem`、`login.json`、调试日志

## 报告漏洞

若发现安全问题，请不要公开提 Issue 贴出利用细节。优先通过仓库 Maintainer 的私信 / 邮件联系（请在 GitHub 个人主页或仓库 About 中留下联系方式）。

## 运行建议

- 生产关闭或限制 Nacos / RabbitMQ 管理台的公网暴露。
- Nginx 已对登录与 API 做基础限流，仍建议配合云安全组最小端口开放（通常仅 80/443）。
- 4G 等小规格机器勿盲目 `--profile all`，避免 OOM 导致鉴权服务间歇不可用。
