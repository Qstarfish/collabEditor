经过排查，您遇到的“点击 Save Now 无反应”以及“自动保存冲突”问题，其根本原因在于前端 Worker 的调用方式存在 Bug，以及后端缺乏防止并发覆盖的锁机制。

**问题诊断：**
1.  **Save Now 失效:** 前端 `convertHtmlToMarkdown` 函数中使用了 `resolveWorker` 全局变量来处理 Promise。当连续快速触发（例如自动保存还在处理中，您又点了 Save Now）时，新的请求会覆盖旧的 `resolve` 回调，导致前一个 Promise 永远无法 resolve，从而卡死在 `await convertHtmlToMarkdown` 这一行，后续的 `axios.put` 请求自然无法发送。
2.  **保存冲突:** `autoSave` 和 `saveDocument` 都在竞争同一个 Worker 实例。且自动保存的防抖逻辑并未在手动保存时取消，可能导致手动保存后，旧的自动保存请求又覆盖了新内容。

---

### 修复计划

#### 1. 前端修复 (`Editor.vue` & `markdown.worker.js`)
*   **独立请求 ID:** 重构 Worker 通信机制。为每个转换请求生成唯一的 `requestId`，Worker 处理完后带回该 ID，主线程根据 ID 找到对应的 `resolve` 回调。这样可以支持并发调用，互不干扰。
*   **取消防抖:** 在点击 `saveDocument` (Save Now) 时，显式调用 `debouncedSave.cancel()`，取消所有待执行的自动保存任务，防止旧数据覆盖。

#### 2. 后端增强 (`DocumentController.java`)
*   **添加日志:** 在 `update` 接口中添加详细的 `System.out.println` 日志，打印接收到的参数，以便确认请求是否到达及参数是否正确。

#### 3. 验证
*   点击 Save Now，观察 Network 面板是否有请求发出，以及后端控制台是否有日志。
*   连续输入并点击保存，确认不会卡死。
