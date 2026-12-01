# AI Mental Health Assistant（AI 心理健康助手）

[English](README.md) | **简体中文**

面向大学生心理场景的 AI 心理健康助手后端，基于 **Spring Boot 3 + Spring AI 1.0 + Redis 向量检索 + MCP**，提供流式心理疏导、工具调用、个人知识库 RAG 问答、情绪日记与 AI 情绪分析、心理资讯智能推荐和运营数据看板。

> 本项目仅用于学习与技术展示，不是医疗器械，不能替代专业心理咨询或医疗诊断。

---

## 目录

- [项目简介](#项目简介)
- [功能特性](#功能特性)
- [系统架构](#系统架构)
- [技术栈](#技术栈)
- [模块说明](#模块说明)
- [核心实现](#核心实现)
- [快速开始](#快速开始)
- [环境变量](#环境变量)
- [API 概览](#api-概览)
- [关键常量](#关键常量)
- [已知限制](#已知限制)
- [安全说明](#安全说明)
- [来源与致谢](#来源与致谢)
- [许可证](#许可证)

---

## 项目简介

系统包含两类角色：

- **用户**：创建咨询会话并通过 SSE 与 AI 心理疏导师流式对话；可绑定个人知识库进行 RAG 问答；记录每日情绪日记并获得 AI 情绪分析。
- **管理员**：维护知识库文章与分类、查看会话与日记、浏览运营数据看板。

本项目最初是跟随线上课程完成的个人学习实现，之后由仓库作者进行了修改与扩展，详见[来源与致谢](#来源与致谢)。

后端由两个可独立部署的 Spring Boot 应用组成：

1. **`ai-Assistant`**：主服务（默认端口 `8888`），负责认证、业务 CRUD、对话编排、RAG、向量治理、推荐、文件存储和统计。
2. **`ai-Assistant-mcpserver`**：独立 MCP Server（dev `9060`、prod `9999`），通过 SSE 暴露工具；主服务作为 MCP Client 将其与本地工具合并注册。

数据库共 **8 张表**，主服务提供 **36 个 REST 接口**。

---

## 功能特性

| 模块 | 说明 |
| --- | --- |
| 流式对话 | `Flux<ServerSentEvent>` 输出 `text/event-stream`，`message` 事件传内容片段，`done` 表示结束 |
| Agent 记忆 | `MessageWindowChatMemory` 保留最近 30 条消息；`conversation_<sessionId>` 隔离多会话 |
| 工具调用 | 本地 `@Tool`（情绪日记、情绪分析）通过服务端注入的 `ToolContext` 获取 `userId` / `sessionId`，不信任模型输出 |
| MCP 集成 | 独立 MCP Server 通过 `MethodToolCallbackProvider` 注册工具；主服务汇总所有 `ToolCallbackProvider` 注册给 `ChatClient` |
| 个人知识库 RAG | 三级切分、BGE 向量、RediSearch 索引、按知识库范围 + `articleId` TAG 过滤，topK = 5 |
| 向量治理 | 文章级共享向量、关联表引用计数、30 天向量化标记、先删后加、先 MySQL 后 Redis |
| 情绪日记 | 每人每天一条、越权校验、管理端多条件分页与批量用户查询 |
| 智能推荐 | 四层推荐：48h 缓存 → 降级兜底 → 增量更新 → 每日 03:00 全量 |
| 数据统计 | 7 组聚合 SQL：情绪趋势、咨询趋势、新增用户、日活/总活跃、平均情绪分、平均会话时长 |
| 认证与文件 | 无状态 JWT（HMAC256）+ BCrypt；文件上传扩展名白名单、UUID 重命名、日期分目录 |

---

## 系统架构

```text
                         HTTP + JWT（对话走 SSE）
 客户端（Web / 移动端） ─────────────────────────────┐
                                                    ▼
                                     ┌──────────────────────────────────┐
                                     │ ai-Assistant（Spring Boot）      │
                                     │ · Spring Security + JWT          │
                                     │ · ChatClient / ChatMemory        │
                                     │ · 本地 @Tool + MCP Client        │
                                     │ · RAG + RedisVectorStore         │
                                     │ · 推荐定时任务                    │
                                     │ · MyBatis-Plus + 统计 SQL        │
                                     └───────┬───────────────┬──────────┘
                                             │               │
                                 MySQL 8 ◄───┘               └───► Redis Stack
                              （业务数据）                  （RediSearch 向量 + 缓存）
                                             │
                                  MCP over SSE│
                                             ▼
                                     ┌──────────────────────────────────┐
                                     │ ai-Assistant-mcpserver           │
                                     │ · Spring AI MCP Server（WebFlux）│
                                     │ · @Tool 实现                     │
                                     │ · dev :9060 / prod :9999         │
                                     └──────────────────────────────────┘
```

---

## 技术栈

| 层次 | 技术 |
| --- | --- |
| 语言 | Java 17（主服务）、Java 21（MCP Server） |
| 框架 | Spring Boot 3.5.16 |
| AI | Spring AI 1.0.0：`ChatClient`、`ChatMemory`、Tool Calling、MCP、`VectorStore` |
| 模型服务 | OpenAI 兼容接口（默认 SiliconFlow）；对话 `deepseek-ai/DeepSeek-V4-Flash`，向量 `BAAI/bge-large-zh-v1.5`（1024 维） |
| 安全 | Spring Security 6、JWT（java-jwt 4.4.0，HMAC256）、BCrypt |
| 持久层 | MyBatis-Plus 3.5.7、MySQL 8.0 |
| 向量库 | Redis Stack / RediSearch（Jedis） |
| 流式 | Reactor `Flux`、Spring MVC SSE |
| 构建 | Maven 3.9+（主模块自带 wrapper） |
| 其他 | Lombok、Hutool、Flexmark（MCP Server）、HikariCP |

---

## 模块说明

```text
.
├── ai-Assistant/                       # 主服务（8888）
│   ├── src/main/java/com/at/study/aimentalhealthassistant/
│   │   ├── AiService/                  # 对话编排、RAG 提示词组装
│   │   ├── controller/                 # 用户、对话、日记、知识库、文件接口
│   │   ├── controller/admin/           # 管理端对话、日记、知识库、统计接口
│   │   ├── service/                    # 业务逻辑 + 推荐定时任务
│   │   ├── tools/                      # 本地 @Tool
│   │   ├── config/                     # Security、ChatClient、RedisVectorStore、MyBatis-Plus
│   │   ├── mapper/                     # MyBatis-Plus Mapper + 统计 SQL
│   │   ├── util/                       # JWT、文本切分、响应工具
│   │   ├── entity/ · DTO/ · enums/
│   │   └── common/                     # Result、PageResult、ResultCode、全局异常
│   └── src/main/resources/application.yml
├── ai-Assistant-mcpserver/             # 独立 MCP Server（dev 9060 / prod 9999）
│   ├── src/main/java/com/itzixi/
│   │   ├── Application.java            # 通过 MethodToolCallbackProvider 注册工具
│   │   └── mcp/tool/DateTool.java
│   └── src/main/resources/application*.yml
├── sql/schema.sql                      # 8 张表的 MySQL 建表脚本
├── docker-compose.yml                  # 可选的 MySQL + Redis Stack
├── .env.example                        # 环境变量模板
└── README.md
```

两个模块保留原包名（`com.at.study...` 与 `com.itzixi`），是相互独立的 Maven 工程，需要分别启动。

---

## 核心实现

### 1. 流式对话

1. `POST /api/psychological-chat/session/start` 创建 `consultation_session`，返回 `sessionId`。
2. `POST /api/psychological-chat/stream` 返回 `Flux<ServerSentEvent<String>>`，包含 `message` 与 `done` 事件。
3. 用户消息先落库；流结束后再保存 AI 消息并回写 `ChatMemory`。
4. 记忆窗口 30 条，`conversationId = conversation_<sessionId>`，多会话上下文互不干扰。
5. Spring Security 放行 `ASYNC` / `ERROR` 派发。SSE 异步派发会再次经过安全过滤链，此时没有认证上下文，若不放行会被误判为 `403`。

### 2. 工具调用与服务端身份注入

`EmotionDiaryTool`、`AnalyzeEmotionTool` 使用 `@Tool` 声明。模型只决定“何时调用”，`userId` / `sessionId` 由服务端通过 `ToolContext` 注入，避免模型伪造身份。分析结果分别写回 `emotion_diary` 与 `consultation_session.last_emotion_analysis`。

### 3. MCP 集成

- MCP Server 通过 `/sse` 暴露 `DateTool`（`getCurrentDate`、`getCurrentDateByTimeZone`）。
- 主服务以 **ASYNC** 模式作为 MCP Client，默认连接 `http://localhost:9060`。
- `ChatClientConfig` 收集所有 `ToolCallbackProvider`，展平后与本地工具一起注册，本地工具和远程工具共用同一套工具调用能力。

如需 stdio 传输，可自行添加 `spring.ai.mcp.client.stdio.servers-configuration` 配置；默认未启用，因为它依赖本地 `npx` / `node` 环境。

### 4. RAG 链路

```text
文章正文
   │  CustomTextSplitter（段落 → 句子 → 硬切，单块最多 500 字）
   ▼
文本块 ──► BGE-large-zh-v1.5 向量（1024 维）──► RedisVectorStore
                                                  索引：mental-health-vectorstore
                                                  前缀：embedding:
                                                  元数据：articleId(TAG)、Name(TEXT)

用户问题（可带 baseId）
   │  查询该知识库关联的 articleId 列表
   │  去掉连字符（RediSearch TAG 语法要求）
   │  FilterExpressionBuilder.in("articleId", ids)
   ▼
SearchRequest(query, topK=5, filterExpression) ──► 拼入提示词
   │
   └─► ChatClient.stream()；未检索到上下文时提示模型回复“不知道”
```

- 三级切分用于规避 BGE 512 token 输入上限，超长单句会被硬切。
- `articleId` TAG 过滤将检索范围限定在所选知识库内，减少跨主题噪声。
- 文章 id 需要规范化：未转义的连字符会让 RediSearch TAG 过滤静默返回空结果。
- 检索未设置相似度阈值，只取 topK；幻觉控制依赖提示词在无上下文时回复“不知道”。

### 5. 向量生命周期

- **文章级共享向量**：一篇文章只生成一份向量，被多个知识库共享。
- **引用计数**：`user_knowledge_base_article` 作为引用来源，最后一条关联删除后才清理向量。
- **30 天标记**：`article:vectorized:<articleId>`（TTL 30 天）保证向量化的幂等性并限制重复 embedding。
- **写入顺序**：先 MySQL 后 Redis；Redis 失败不会回滚已提交的业务数据。
- **先删后加**：重新向量化前先删旧向量，避免重复。
- **跨存储清理刻意不加 `@Transactional`**：让 MySQL 每条写入即时提交，Redis 失败时留下可观测、可恢复的状态，而不是长时间持有事务。

### 6. 智能推荐

| 层级 | 触发条件 | 行为 |
| --- | --- | --- |
| L1 缓存 | 每次请求 | Redis 缓存，48 小时 TTL |
| L2 紧急兜底 | 缓存未命中 | 分析最新 40 篇，每批 10 篇；降级结果只缓存 1 分钟 |
| L3 增量 | `@Scheduled(cron = "0 */100 * * * ?")` | 分析新发布文章 |
| L4 全量 | `@Scheduled(cron = "0 0 3 * * ?")` | 按阅读量取前 100 篇，每批 10 篇 |

### 7. 数据统计

`DataAnalyticsMapper` 提供 7 组只读聚合 SQL：情绪趋势、咨询趋势、每日新增用户、每日活跃用户（对日记日期和会话开始日期做 `UNION`）、跨天活跃用户数、平均情绪分、平均会话时长。

---

## 快速开始

### 环境要求

- **JDK 17+**（主服务）；**JDK 21**（MCP Server，编译目标为 21）
- **Maven 3.9+**（主模块自带 `mvnw`）
- **MySQL 8.0+**
- **Redis Stack 7+**：必须是带 RediSearch 的版本，普通 Redis 不支持向量索引命令
- 可选：Docker + Docker Compose
- 一个 OpenAI 兼容服务的 API Key（需同时支持对话与向量模型）

### 1. 获取代码

```bash
git clone https://github.com/<your-account>/ai-mental-health-assistant.git
cd ai-mental-health-assistant
```

### 2. 启动 MySQL 与 Redis Stack

使用 Docker：

```bash
docker compose up -d
```

MySQL 监听 `3306`（root 密码 `root`，仅限本地开发），Redis Stack 监听 `6379`。首次初始化空数据卷时，会自动执行挂载到 `/docker-entrypoint-initdb.d` 的 `sql/schema.sql`。

手动初始化数据库：

```bash
# Bash / Git Bash
mysql -h 127.0.0.1 -u root -proot mental_health_assistant < sql/schema.sql

# PowerShell
Get-Content .\sql\schema.sql | mysql -h 127.0.0.1 -u root -proot mental_health_assistant
```

### 3. 配置环境变量

| 变量 | 默认值 | 必填 | 说明 |
| --- | --- | --- | --- |
| `DB_URL` | 本地 MySQL URL | 否 | JDBC 连接串 |
| `DB_USERNAME` | `root` | 否 | MySQL 用户名 |
| `DB_PASSWORD` | 空 | **是** | MySQL 密码 |
| `REDIS_HOST` | `127.0.0.1` | 否 | Redis 地址 |
| `REDIS_PORT` | `6379` | 否 | Redis 端口 |
| `REDIS_PASSWORD` | 空 | 否 | Redis 密码 |
| `OPENAI_API_KEY` | `not-configured` | **是** | 模型服务 API Key |
| `OPENAI_BASE_URL` | `https://api.siliconflow.cn` | 否 | OpenAI 兼容地址 |
| `CHAT_MODEL` | `deepseek-ai/DeepSeek-V4-Flash` | 否 | 对话模型 |
| `EMBEDDING_MODEL` | `BAAI/bge-large-zh-v1.5` | 否 | 向量模型（需 1024 维） |
| `JWT_SECRET` | 占位符 | **是** | HMAC256 密钥，至少 32 个字符 |
| `SERVER_PORT` | `8888` | 否 | 主服务端口 |
| `MCP_SERVER_PORT` | `9060`（dev） | 否 | MCP Server 端口 |
| `MCP_SERVER_URL` | `http://localhost:9060` | 否 | MCP SSE 地址 |
| `MCP_CLIENT_ENABLED` | `true` | 否 | 设为 false 可脱离 MCP 启动 |
| `UPLOAD_DIR` | `./uploads` | 否 | 本地文件存储目录 |

PowerShell：

```powershell
$env:DB_PASSWORD="你的数据库密码"
$env:OPENAI_API_KEY="sk-your-key"
$env:JWT_SECRET="至少32位的随机字符串"
```

Bash：

```bash
export DB_PASSWORD="你的数据库密码"
export OPENAI_API_KEY="sk-your-key"
export JWT_SECRET="至少32位的随机字符串"
```

`.env.example` 列出了全部变量。Spring Boot 不会自动读取 `.env`，需要在终端导出变量或在 IDE 运行配置中设置。

### 4. 启动 MCP Server（推荐）

```bash
cd ai-Assistant-mcpserver
mvn spring-boot:run
```

默认 `dev` profile 监听 `9060`，SSE 地址为 `http://localhost:9060/sse`；使用 `-Dspring-boot.run.profiles=prod` 可切换到 `9999`。

如果不需要 MCP，设置 `MCP_CLIENT_ENABLED=false` 并跳过该步骤。

### 5. 启动主服务

```bash
cd ai-Assistant
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

启动时 `RedisVectorStore` 会自动创建 `mental-health-vectorstore` 索引；Redis Stack 必须可连接，否则应用会快速失败。

### 6. 冒烟测试

注册：

```bash
curl -X POST http://localhost:8888/api/user/add \
  -H "Content-Type: application/json" \
  -d '{"username":"demo_user","email":"demo@example.com","password":"demo123","confirmPassword":"demo123","userType":1}'
```

登录并复制响应中的 `data.token`：

```bash
curl -X POST http://localhost:8888/api/user/login \
  -H "Content-Type: application/json" \
  -d '{"username":"demo_user","password":"demo123"}'
```

创建会话：

```bash
curl -X POST http://localhost:8888/api/psychological-chat/session/start \
  -H "Content-Type: application/json" \
  -H "token: <YOUR_TOKEN>" \
  -d '{"sessionTitle":"第一次咨询","initialMessage":"我最近有些焦虑"}'
```

流式对话（替换 `<SESSION_ID>`）：

```bash
curl -N -X POST http://localhost:8888/api/psychological-chat/stream \
  -H "Content-Type: application/json" \
  -H "token: <YOUR_TOKEN>" \
  -d '{"sessionId":"<SESSION_ID>","userMessage":"我最近睡眠不好"}'
```

应能看到 `event:message` 与最后的 `event:done`。在请求体中加入 `"baseId":"<KNOWLEDGE_BASE_ID>"` 即可为该轮开启 RAG。

---

## API 概览

除公开路径（`/api/user/login`、`/api/user/add`、`/api/user/logout`、`/uploads/**`）外，所有接口都需要请求头 `token: <JWT>`。

| 分组 | 主要接口 |
| --- | --- |
| 认证 | `POST /api/user/add`、`POST /api/user/login`、`POST /api/user/logout`、`GET /api/user/current` |
| 对话 | `POST /api/psychological-chat/session/start`、`POST /api/psychological-chat/stream`、`GET /sessions`、`GET /sessions/{id}/messages`、`DELETE /sessions/{id}`、`GET /session/{id}/emotion` |
| 管理端对话 | `GET /api/psychological-chat/admin/sessions`、`GET /api/psychological-chat/admin/sessions/{id}/messages` |
| 情绪日记 | `POST /api/emotion-diary/add`、`GET /page`、`PUT /{id}`、`DELETE /{id}`、`GET /admin/page`、`DELETE /admin/{id}` |
| 知识文章 | `GET /api/knowledge/article/page`、`GET /api/knowledge/article/{id}`、`GET /api/knowledge/category/tree`、管理端增删改查与上下架 |
| 个人知识库 | `POST /api/knowledge-base`、`GET /page`、`DELETE /{baseId}`、`POST /{baseId}/articles`、`GET /{baseId}/articles`、`DELETE /{baseId}/articles/{articleId}`、`GET /article/page` |
| 文件 | `POST /api/file/upload` |
| 统计 | `GET /api/data-analytics/overview` |

完整接口说明见 [README.md](README.md#api-overview)。

---

## 关键常量

| 常量 | 值 | 位置 |
| --- | --- | --- |
| 对话记忆窗口 | 30 条 | `ChatClientConfig` |
| RAG 切分大小 | 500 字 | `CustomTextSplitter` |
| RAG topK | 5 | `PsychologicalSupportService` |
| 向量索引 / 前缀 | `mental-health-vectorstore` / `embedding:` | `RedisVectorStoreConfig` |
| 向量元数据 | `articleId`(TAG)、`Name`(TEXT) | `RedisVectorStoreConfig` |
| 向量化标记 TTL | 30 天 | `KnowledgeBaseService` |
| 推荐缓存 TTL | 48 小时 | `UltimateAiRecommendService` |
| 降级缓存 TTL | 1 分钟 | `UltimateAiRecommendService` |
| 紧急 / 批量 / 全量 | 40 / 10 / 100 篇 | `UltimateAiRecommendService` |
| 文件大小上限 | 10 MB | `application.yml` / `FileService` |

---

## 已知限制

- **尚未启用角色鉴权**：管理端接口只校验登录，没有 `@PreAuthorize` / 角色判断。公开部署前必须补上。
- **向量清理是尽力而为**：没有定期对账任务。Redis 删除失败可能留下孤儿向量；30 天标记也可能在向量仍存在时过期。重新向量化通过“先删后加”保证幂等，但会增加 embedding 调用。
- **Spring AI 1.0.0 的 MCP 工具回调不会透传 `ToolContext`**：服务端身份注入只适用于本地 `@Tool`；远程 MCP 工具不能依赖 `ToolContext`。
- **向量检索未设置相似度阈值**：仅取 topK，幻觉控制依赖提示词；可按业务补充阈值。
- **仅支持本地文件存储**：`uploads/` 通过静态资源映射访问，生产环境建议改用对象存储。
- **定时任务为单机模式**：没有分布式锁，多实例部署会重复执行推荐任务。
- **没有 OpenAPI/Swagger，自动化测试很少**：只有一个上下文加载测试，且依赖可用的 MySQL、Redis Stack 和 API Key。
- **JWT 登出是客户端行为**：Token 在过期前仍然有效，生产环境应增加黑名单或刷新令牌机制。

---

## 安全说明

- 所有凭据均通过环境变量注入，仓库中不包含真实 API Key、数据库密码、JWT 密钥或本地路径。
- 如果曾经提交或公开过含密钥的版本，请**立即吊销并轮换**。仅删除最新提交中的文件不会清除 Git 历史，需要使用 `git filter-repo` 或 BFG Repo-Cleaner 后再轮换密钥。
- `docker-compose.yml` 中的 MySQL 密码仅用于本地开发，部署前请修改。
- 公网部署前请启用 HTTPS、使用高强度 JWT 密钥、缩短 Token 有效期并补充角色鉴权。

---

## 来源与致谢

本项目最初跟随 B 站课程 **《AI+Java项目+SpringBoot+SpringAI+Vue3项目实战AI全栈企业级心理健康助手项目》**（UP 主：**AI全栈项目**）实现：

- 课程视频：<https://www.bilibili.com/video/BV1wHfmBDE4a/>

仓库作者在其基础上进行了修改与扩展，用于个人学习和技术展示。课程原始资料、设计与代码的版权归课程作者所有。课程页面明确标注 **“未经作者授权，禁止转载”**，因此本仓库不应被视为课程代码的授权转载。如课程作者希望调整署名或删除仓库，请通过 Issue 联系。

如果你也在学习该课程，请通过官方渠道获取课程，并遵守作者的使用条款。

## 许可证

当前未附带开源许可证。由于项目包含课程衍生代码，在获得原作者授权前，请勿添加宽松许可证或对外再分发。
