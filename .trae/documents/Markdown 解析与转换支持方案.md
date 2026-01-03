# Markdown 支持方案 (Markdown Support Plan)

目前编辑器无法正确加载 Markdown 文件，是因为 TipTap 编辑器默认将内容视为 HTML 或纯文本，而数据库中存储的是 Markdown 源码（如 `# 标题`），导致加载时被直接渲染为普通段落。

为了解决这个问题，并保持数据库中存储 Markdown 格式（以便导出功能正常工作），我将实施 **"Markdown <-> HTML 转换策略"**。

## 📅 实施步骤

### 1. 安装依赖
在前端项目中安装以下两个库：
- `markdown-it`: 用于将 Markdown 解析为 HTML（加载时使用）。
- `turndown`: 用于将 HTML 转换为 Markdown（保存时使用）。
- 以及对应的 TypeScript 类型定义。

### 2. 修改编辑器逻辑 (`frontend/src/views/Editor.vue`)
- **加载 (Load)**: 在 `onMounted` 获取到文档内容后，使用 `markdown-it` 将 Markdown 源码转换为 HTML，然后再设置到编辑器中 (`editor.commands.setContent(html)`)。
- **保存 (Save)**: 在 `saveDocument` 时，先获取编辑器的 HTML 内容，使用 `turndown` 将其转换回 Markdown 格式，再发送给后端保存。

### 3. 效果预期
- **导入**: 导入的 `.md` 文件将能正确显示格式（标题、列表、粗体等）。
- **导出**: 导出的文件依然是标准的 Markdown 格式。
- **兼容性**: 数据库中始终存储 Markdown 源码，与其他可能使用该数据的系统保持兼容。

## ⚠️ 注意事项
- **粘贴**: 该方案主要解决“加载”和“保存”问题。如果用户直接在编辑器中**粘贴** Markdown 源码，仍会被视为纯文本（除非使用 Input Rules 手动输入）。这是富文本编辑器的标准行为。
- **HTML 混排**: 如果文档中包含复杂的 HTML，转回 Markdown 时可能会丢失部分样式，但常用格式（标题、列表、引用、代码块）都能完美支持。
