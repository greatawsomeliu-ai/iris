# iris-front

IRIS 智能文档审核系统前端（Vue 3 + Vite + TypeScript + Element Plus）。

## 开发

```sh
npm install
npm run dev
```

默认开发服务器见终端输出。API 基路径通过 `VITE_API_BASE_URL` 配置（本地可指向网关或使用 Vite 代理）。

## 构建

```sh
# 类型检查 + 构建
npm run build

# 仅 Vite 构建（Docker 打包脚本使用）
VITE_API_BASE_URL=/iris npm run build-only
```

## 脚本

| 命令 | 说明 |
|------|------|
| `npm run dev` | 开发 |
| `npm run build` | 生产构建 |
| `npm run build-only` | 跳过类型检查的构建 |
| `npm run lint` | ESLint |
| `npm run type-check` | `vue-tsc` |

## 目录

- `src/views`：页面（登录、工作台、文档 / 工单 / 用户等）
- `src/api`：后端接口
- `src/stores`：Pinia
- `src/router`：路由与鉴权守卫

整体架构与部署见仓库根目录 [README.md](../README.md)。
