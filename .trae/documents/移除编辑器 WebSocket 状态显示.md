# 移除 WebSocket 状态显示计划

既然 "Connected/Disconnected" 状态显示在当前阶段并不关键，且存在闪烁问题影响体验，我们将从 UI 中移除该状态指示器。

## 修改内容
### 前端修改
- **Editor.vue**:
  - 从模板中移除 `<span class="status">...</span>` 元素。
  - 从 `<script setup>` 中移除 `status` 响应式变量及其相关的 WebSocket 事件监听逻辑 (`provider.on('status', ...)`)。
  - 保留 `saveStatus`（保存状态），因为这对用户很重要。

## 执行步骤
1.  **编辑 `frontend/src/views/Editor.vue`**:
    - 删除 Header 中的状态显示代码。
    - 清理 Script 中的相关逻辑。
