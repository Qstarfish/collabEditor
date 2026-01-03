# 编辑器技术原理解析与性能瓶颈分析

## 1. 文档保存机制 (Current Saving Mechanism)

目前编辑器的文档保存流程如下：

1.  **前端触发 (Frontend Trigger):**
    *   编辑器使用 `Tiptap` (基于 ProseMirror) 管理内容状态。
    *   通过 `lodash.debounce` 实现了自动保存机制，每当内容发生变化 (`onUpdate`)，会延迟 2 秒触发 `autoSave`。
    *   用户也可以点击 "Save Now" 手动触发。

2.  **格式转换 (Conversion):**
    *   `saveDocument` 或 `autoSave` 被调用时，前端首先调用 `editor.value.getHTML()` 获取当前文档的 HTML 结构。
    *   **关键点:** 接着使用 `turndownService.turndown(html)` 将整个 HTML 字符串同步转换为 Markdown 格式。

3.  **数据传输 (Data Transmission):**
    *   前端通过 `axios.put` 将生成的 **全量 Markdown 文本** 发送到后端 API `/documents/{id}`。

4.  **后端持久化 (Backend Persistence):**
    *   后端 `DocumentController` 接收请求，通过 `MyBatis Plus` 将新的内容覆盖写入 MySQL 数据库的 `content` 字段。

---

## 2. 大文件卡顿原因分析 (Why Lag Occurs)

当编辑较大文件（如数万字、包含大量图片或复杂格式）时，出现卡顿的主要原因包括：

### A. 前端转换开销 (Conversion Overhead)
*   **同步计算阻塞主线程:** `turndownService.turndown(html)` 是一个同步操作。对于大文件，遍历 DOM 树并生成 Markdown 字符串需要消耗大量 CPU 时间。由于 JavaScript 是单线程的，这个过程会阻塞 UI 渲染，导致用户感觉到“卡顿”或输入延迟。
*   **频率过高:** 即使有防抖 (Debounce)，如果用户持续输入，转换逻辑仍会频繁执行。

### B. 全量数据传输 (Full Payload Transfer)
*   每次保存都是上传**整个文档**。如果文档大小为 5MB，每 2 秒就会尝试上传 5MB 数据。这不仅占用网络带宽，还增加了浏览器的序列化和垃圾回收 (GC) 压力。

### C. DOM 渲染压力 (DOM Rendering)
*   `Tiptap`/`ProseMirror` 默认会渲染所有文档节点。浏览器在处理含有成千上万个 DOM 节点的页面时，排版 (Layout) 和重绘 (Paint) 的开销非常大。

---

## 3. 光标同步与 CPU 资源消耗 (Cursor Synchronization)

### 光标移动原理
光标同步依赖于 `Yjs` 的 **Awareness (感知)** 协议，而不是文档数据本身。

1.  **本地状态:** 当用户移动鼠标或输入时，编辑器会捕获当前的光标位置（`anchor` 锚点和 `head` 焦点）。
2.  **广播:** 这些位置信息被封装成轻量级的状态更新对象，通过 WebSocket 广播给所有连接的客户端。
3.  **远程渲染:** 其他客户端收到更新后，根据 User ID 在对应的坐标位置绘制一个 `div` 或 `span` 元素来模拟光标。

### 为什么消耗大量 CPU？
1.  **事件触发频率高:** 鼠标移动 (`mousemove`) 事件每秒可触发 60 次以上。如果未做节流 (Throttling)，前端会试图每秒发送 60 次 WebSocket 消息。
2.  **广播风暴:** 在多用户（如 10 人）场景下，如果每人每秒发送 60 条消息，每个客户端每秒需要处理 `9 * 60 = 540` 条消息。
3.  **重绘开销:** 每次收到光标更新，浏览器都需要重新计算光标 DOM 的位置并进行重绘。频繁的 DOM 操作是 CPU 杀手。

---

## 4. 优化建议 (Optimization Plan)

1.  **增量保存:** 不再全量转换 Markdown。利用 Yjs 的二进制状态进行增量同步，仅在特定时刻（如用户离开或每隔几分钟）异步生成 Markdown 快照。
2.  **Web Worker:** 将 HTML 到 Markdown 的转换逻辑放入 Web Worker 中运行，避免阻塞主线程。
3.  **光标节流:** 将光标位置的广播频率限制在每秒 10-20 次 (100ms/次)，人眼通常感觉不到差异，但能大幅降低 CPU 负荷。
4.  **虚拟滚动:** 对于超长文档，引入虚拟滚动技术，只渲染可视区域内的 DOM 节点。
