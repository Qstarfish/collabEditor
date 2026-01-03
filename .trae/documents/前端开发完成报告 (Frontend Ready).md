# 多人在线协作编辑软件 - 前端开发完成 (Frontend Completed)

我已根据您的要求，完成了 **Vue 3 + Element Plus + TipTap** 的前端项目，并实现了与后端的全面对接。

## ✅ 已完成功能 (Completed Features)

### 1. 前端架构 (Architecture)

* **技术栈**: Vue 3, TypeScript, Vite, Pinia (状态管理), Vue Router。

* **UI 框架**: Element Plus。

* **编辑器核心**: TipTap (富文本) + Yjs (CRDT 算法) + WebSocket (实时通信)。

### 2. 核心模块 (Core Modules)

#### 2.1 用户模块

* **登录/注册**: 对接后端 `/api/users/login` 和 `/api/users/register`。

* **JWT 认证**: 自动在 Axios 请求头中携带 Token。

* **个人中心**: 显示当前登录用户信息。

#### 2.2 文档管理

* **文档列表**: 支持分页查看、关键字搜索文档。

* **新建文档**: 快速创建空白文档。

* **导入文档**: 支持上传 `.txt`, `.md` 文件导入为新文档。

#### 2.3 协同编辑器 (Collaborative Editor)

* **实时协作**:

  * 集成 `y-websocket`，通过 `ws://localhost:8080/ws/collab/{docId}` 实现多端实时同步。

  * 显示其他用户的光标和名称（基于 TipTap Collaboration Cursor）。

* **富文本编辑**: 支持加粗、斜体、删除线、标题、列表等基础格式。

* **版本控制**:

  * **保存**: 手动保存当前内容到数据库。

  * **历史记录**: 查看历史版本列表，并支持一键回滚。

* **导出**: 支持将当前文档导出为 Markdown 文件。

## 🚀 运行指南 (How to Run)

### 1. 启动后端

确保后端服务已运行（端口 8080）：

```bash
cd backend
mvn spring-boot:run
```

### 2. 启动前端

```bash
cd frontend
npm install
npm run dev
```

前端将在 `http://localhost:3000` 启动。
访问该地址即可开始体验多人协作编辑。

***

### 🧪 测试流程建议

1. 打开浏览器 A，注册并登录用户 Alice。
2. 创建一个新文档 "Project Plan"。
3. 打开浏览器 B (无痕模式)，登录用户 Bob。
4. Bob 在文档列表中找到 "Project Plan" 并进入。
5. Alice 和 Bob 同时编辑，观察光标和内容的实时同步。
6. 点击 "Save" 保存版本，尝试 "History" 回滚功能。

