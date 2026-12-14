# PPL ERP Web

Vue 3、TypeScript、Vite 和 Element Plus。登录入口为 `/login`，管理员可在 `/security` 管理权限配置。

## 本地运行

前端需要 Node.js 20.19+（20.x）或 22.12+。

1. 按同级 `ppl-erp` 项目的 README 启动 MySQL 和后端。首次启动时设置 `ERP_BOOTSTRAP_PASSWORD` 初始化管理员。
2. 在前端目录执行 `npm ci` 和 `npm run dev`，访问 Vite 输出的地址。

开发代理默认将 `/api` 转到 `http://localhost:8080`。可在 `.env.local` 中使用 `ERP_API_TARGET` 指定后端地址。

`npm run build` 会检查 Vue 和 TypeScript 类型，产物位于 `dist/`。部署时将 `/api/` 转发到后端，并将前端路由回退到 `index.html`。
