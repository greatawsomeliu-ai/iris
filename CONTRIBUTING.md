# Contributing

感谢关注 IRIS。欢迎 Issue 与 Pull Request。

## 开发流程

1. Fork 本仓库并创建分支：`feature/xxx` 或 `fix/xxx`
2. 本地按 [docs/local-development.md](docs/local-development.md) 跑通最小链路（gateway + auth + system + front）
3. 保持改动聚焦；避免无关格式化大爆炸
4. 提交信息简洁说明「为什么」
5. 发起 PR，说明动机、测试方式与影响面

## 代码约定

- 后端：Java 17，跟随现有 Spring Boot / 分层风格
- 前端：Vue 3 + TypeScript，优先沿用现有 Element Plus 与样式变量
- 不要在 PR 中提交密钥、jar 包、`node_modules`、本地日志

## Issue

请尽量提供：

- 版本 / commit
- 复现步骤
- 相关日志（脱敏后）
- 部署方式（本地 / Docker profile）

## License

贡献代码默认同意以本仓库 [MIT License](LICENSE) 授权。
