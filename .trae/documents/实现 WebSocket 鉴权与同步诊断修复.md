经过代码排查，发现编辑器卡顿（甚至无法同步）的主要原因在于后端 WebSocket 的配置与前端 `y-websocket` 协议不匹配。

具体原因如下：

1. **协议不匹配 (Protocol Mismatch):** 前端 `y-websocket` 默认发送二进制数据 (Binary)，但后端 `CollabWebSocketHandler` 是 `TextWebSocketHandler`，这会导致消息被忽略或处理错误，造成同步失效。
2. **缓冲区过小 (Buffer Size):** Spring Boot 默认的 WebSocket 缓冲区仅为 8KB。Yjs 的初始化同步消息通常大于 8KB，导致连接因溢出被服务端断开，客户端不断尝试重连，表现为严重的“卡顿”或闪烁。
3. **同步阻塞:** 当前的消息广播是同步循环，如果某个用户网络差，会阻塞其他用户的消息发送。

***

### 实施计划

#### 1. 优化 WebSocket 配置 (`WebSocketConfig.java`)

* **操作:** 将文本和二进制消息的缓冲区大小从默认的 8KB 增加到 512KB。

* **目的:** 防止因同步数据包过大导致连接断开。

#### 2. 重构协作处理器 (`CollabWebSocketHandler.java`)

* **操作:** 将基类改为 `BinaryWebSocketHandler`。

* **操作:** 实现 `handleBinaryMessage` 方法，专门用于转发 Yjs 的二进制同步数据。

* **操作:** 优化广播逻辑，确保能正确分发二进制流。

#### 3. 验证

* **操作:** 重启后端，模拟多用户编辑，确认不再出现断连和卡顿。

