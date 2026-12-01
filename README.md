# AI Mental Health Assistant

**English** | [简体中文](README.zh-CN.md)

An AI-powered mental health support backend for university students, built with **Spring Boot 3**, **Spring AI 1.0**, **Redis vector search**, and the **Model Context Protocol (MCP)**. It combines streaming psychological counseling, tool calling, retrieval-augmented generation (RAG) over personal knowledge bases, emotion journaling, AI-assisted emotion analysis, and an operations dashboard.

> This is an educational and portfolio project. It is **not** a medical device and must not be used as a substitute for professional mental health care.

---

## Table of Contents

- [Overview](#overview)
- [Features](#features)
- [Architecture](#architecture)
- [Tech Stack](#tech-stack)
- [Modules](#modules)
- [How It Works](#how-it-works)
- [Quick Start](#quick-start)
- [Configuration](#configuration)
- [API Overview](#api-overview)
- [Runtime Constants](#runtime-constants)
- [Design Notes](#design-notes)
- [Known Limitations](#known-limitations)
- [Security](#security)
- [Origin & Acknowledgements](#origin--acknowledgements)
- [License](#license)

---

## Overview

The system serves two roles:

- **Users** can open a counseling session, chat with an AI counselor over Server-Sent Events (SSE), attach a personal knowledge base to the conversation, record daily emotion diaries, and receive AI-generated emotion analysis.
- **Administrators** can manage knowledge articles and categories, review sessions and diaries, and inspect aggregated analytics.

This project started as a personal learning implementation following an online course and has been modified and extended by the repository owner. See [Origin & Acknowledgements](#origin--acknowledgements).

The backend is split into two independently deployable Spring Boot applications:

1. **`ai-Assistant`** — the main REST + AI service (default port `8888`). It owns authentication, business CRUD, chat orchestration, RAG, vector governance, recommendation, file storage, and analytics.
2. **`ai-Assistant-mcpserver`** — a standalone MCP server (dev `9060`, prod `9999`) that exposes tools over SSE. The main service consumes them as an MCP client and merges them with local tools.

The schema contains **8 tables**, and the main service exposes **36 REST endpoints**.

---

## Features

| Area | What it does |
| --- | --- |
| **Streaming counseling** | `Flux<ServerSentEvent>` over `text/event-stream`; `message` events carry content fragments, `done` marks completion. |
| **Agent memory** | `MessageWindowChatMemory` keeps the latest 30 messages; `conversationId = conversation_<sessionId>` isolates concurrent sessions. |
| **Tool calling** | Local `@Tool` methods (emotion diary, emotion analysis) receive `userId` / `sessionId` from a server-side `ToolContext`, never from model output. |
| **MCP integration** | The standalone MCP server registers its tools through `MethodToolCallbackProvider`; the main service aggregates every `ToolCallbackProvider` into one `ChatClient`. |
| **Personal knowledge base (RAG)** | Three-level text splitter, BGE embeddings, RediSearch vector index, knowledge-base-scoped retrieval with an `articleId` TAG filter, top-K = 5. |
| **Vector lifecycle governance** | Shared article-level vectors, reference counting via the relation table, a 30-day vectorized marker, delete-before-add, MySQL-before-Redis ordering. |
| **Emotion diary** | One entry per user per day, ownership checks, admin search with pagination and batch user lookups. |
| **AI recommendation** | Four-layer article recommendation: 48h cache → degraded fallback → hourly incremental → daily full run at 03:00. |
| **Analytics** | Seven aggregate SQL queries covering emotion trend, consultation trend, new users, daily/weekly active users, average mood, and average session duration. |
| **Auth & files** | Stateless JWT (HMAC256) + BCrypt, custom `OncePerRequestFilter`, extension whitelist + UUID rename + date-based directories for uploads. |

---

## Architecture

```text
                        HTTP + JWT (SSE for chat)
 Client (web / mobile) ─────────────────────────────┐
                                                    ▼
                                     ┌──────────────────────────────────┐
                                     │ ai-Assistant (Spring Boot)       │
                                     │ · Spring Security + JWT          │
                                     │ · ChatClient / ChatMemory        │
                                     │ · Local @Tool + MCP client       │
                                     │ · RAG + RedisVectorStore         │
                                     │ · Recommendation scheduler       │
                                     │ · MyBatis-Plus + analytics SQL   │
                                     └───────┬───────────────┬──────────┘
                                             │               │
                                 MySQL 8 ◄───┘               └───► Redis Stack
                              (business data)              (RediSearch vectors + cache)
                                             │
                                 MCP over SSE│
                                             ▼
                                     ┌──────────────────────────────────┐
                                     │ ai-Assistant-mcpserver           │
                                     │ · Spring AI MCP Server (WebFlux) │
                                     │ · @Tool implementations          │
                                     │ · dev :9060 / prod :9999         │
                                     └──────────────────────────────────┘
```

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language | Java 17 (main service), Java 21 (MCP server) |
| Framework | Spring Boot 3.5.16 |
| AI | Spring AI 1.0.0 — `ChatClient`, `ChatMemory`, Tool Calling, MCP, `VectorStore` |
| LLM provider | OpenAI-compatible API (SiliconFlow by default); chat model `deepseek-ai/DeepSeek-V4-Flash`, embedding model `BAAI/bge-large-zh-v1.5` (1024-dim) |
| Security | Spring Security 6, JWT (java-jwt 4.4.0, HMAC256), BCrypt |
| Persistence | MyBatis-Plus 3.5.7, MySQL 8.0 |
| Vector store | Redis Stack / RediSearch via `spring-ai-starter-vector-store-redis` + Jedis |
| Streaming | Reactor `Flux`, Spring MVC SSE (`ServerSentEvent`) |
| Build | Maven 3.9+ (wrapper included for the main module) |
| Other | Lombok, Hutool, Flexmark (MCP server), HikariCP |

---

## Modules

```text
.
├── ai-Assistant/                       # Main service (port 8888)
│   ├── src/main/java/com/at/study/aimentalhealthassistant/
│   │   ├── AiService/                  # Chat orchestration, RAG prompt assembly
│   │   ├── controller/                 # User, chat, diary, knowledge, file APIs
│   │   ├── controller/admin/           # Admin chat, diary, knowledge, analytics
│   │   ├── service/                    # Business logic + recommendation scheduler
│   │   ├── tools/                      # Local @Tool implementations
│   │   ├── config/                     # Security, ChatClient, RedisVectorStore, MyBatis-Plus
│   │   ├── mapper/                     # MyBatis-Plus mappers + analytics SQL
│   │   ├── util/                       # JWT, text splitter, response helpers
│   │   ├── entity/ · DTO/ · enums/
│   │   └── common/                     # Result, PageResult, ResultCode, exception handler
│   └── src/main/resources/application.yml
├── ai-Assistant-mcpserver/             # Standalone MCP server (dev 9060 / prod 9999)
│   ├── src/main/java/com/itzixi/
│   │   ├── Application.java            # Registers tools via MethodToolCallbackProvider
│   │   └── mcp/tool/DateTool.java
│   └── src/main/resources/application*.yml
├── sql/schema.sql                      # MySQL DDL for all 8 tables
├── docker-compose.yml                  # Optional MySQL + Redis Stack
├── .env.example                        # Environment variable template
└── README.md
```

The two modules keep their original package names (`com.at.study...` and `com.itzixi`). They are independent Maven projects and should be started separately.

---

## How It Works

### 1. Streaming chat pipeline

1. `POST /api/psychological-chat/session/start` creates a `consultation_session` row and returns its `sessionId`.
2. `POST /api/psychological-chat/stream` returns `Flux<ServerSentEvent<String>>` with `message` and `done` events.
3. The user message is persisted before generation; the assistant message and the chat memory entry are written when the stream completes.
4. Chat memory uses a 30-message window and `conversation_<sessionId>` as the conversation id, so multiple sessions do not share context.
5. Spring Security explicitly permits `ASYNC` and `ERROR` dispatcher types. Without this, the security filter chain runs again on the async dispatch of an SSE request without an authentication context and incorrectly returns `403`.

### 2. Tool calling and server-side identity

`EmotionDiaryTool` and `AnalyzeEmotionTool` are annotated with `@Tool`. The model only decides **when** to call a tool; `userId` and `sessionId` are injected through `ToolContext` by the server. A malicious or confused model cannot forge another user's id. Analysis results are written back to `emotion_diary` and `consultation_session.last_emotion_analysis`.

### 3. MCP integration

- The MCP server exposes `DateTool` (`getCurrentDate`, `getCurrentDateByTimeZone`) over SSE at `/sse`.
- The main service runs an **ASYNC MCP client** (`spring.ai.mcp.client.type=ASYNC`) and points at `http://localhost:9060`.
- `ChatClientConfig` collects every `ToolCallbackProvider`, flattens their callbacks, and registers them together with local tools. Local and remote tools therefore share one tool-calling surface.

Optional stdio transport is supported by Spring AI. To use it, add a `spring.ai.mcp.client.stdio.servers-configuration` property and a JSON server definition. It is intentionally not enabled by default because it requires a local `npx`/`node` installation.

### 4. RAG pipeline

```text
Article content
   │  CustomTextSplitter (paragraph → sentence → hard cut, max 500 chars)
   ▼
Chunks ──► BGE-large-zh-v1.5 embedding (1024-dim) ──► RedisVectorStore
                                                         index: mental-health-vectorstore
                                                         prefix: embedding:
                                                         metadata: articleId (TAG), Name (TEXT)

User question (with optional baseId)
   │  select article ids belonging to the knowledge base
   │  strip hyphens from ids (RediSearch TAG syntax)
   │  FilterExpressionBuilder.in("articleId", ids)
   ▼
SearchRequest(query, topK=5, filterExpression) ──► prompt context
   │
   └─► ChatClient.stream(); prompt instructs the model to answer "I don't know"
       when the retrieved context is empty
```

The three-level splitter exists because BGE has a 512-token input limit; a single oversized paragraph would otherwise cause request failures. The `articleId` TAG filter narrows retrieval to the selected knowledge base and avoids cross-topic noise. Article ids are normalized because an unescaped hyphen inside a RediSearch TAG expression can silently produce empty results.

### 5. Vector lifecycle

- **One shared vector per article.** A vector is created once per article, not once per knowledge base.
- **Reference counting.** `user_knowledge_base_article` is the source of truth. A vector is deleted only when the last association is removed.
- **30-day marker.** `article:vectorized:<articleId>` (TTL 30 days) makes vectorization idempotent and limits repeated embedding calls.
- **Write ordering.** MySQL is updated first, Redis second. Redis failures never roll back committed business data.
- **Delete-before-add.** Re-vectorizing an article removes old vectors first to avoid duplicates.
- **Cross-store cleanup is intentionally not `@Transactional`.** Each MySQL statement commits immediately so that a Redis failure leaves a recoverable, inspectable state rather than a long-running transaction.

### 6. Recommendation strategy

| Layer | Trigger | Behavior |
| --- | --- | --- |
| L1 cache | Every request | Redis cache, 48h TTL |
| L2 emergency | Cache miss | Analyze the latest 40 articles in batches of 10; cache degraded result for 1 minute |
| L3 incremental | `@Scheduled(cron = "0 */100 * * * ?")` | Incremental analysis for newly published articles |
| L4 full run | `@Scheduled(cron = "0 0 3 * * ?")` | Analyze up to 100 published articles by read count, batches of 10 |

### 7. Analytics

`DataAnalyticsMapper` contains seven read-only aggregate queries: emotion trend, consultation trend, daily new users, daily active users (a `UNION` over diary dates and session start dates), total active users, average mood score, and average session duration.

---

## Quick Start

### Prerequisites

- **JDK 17+** for the main service; **JDK 21** for the MCP server (its compiler target is 21)
- **Maven 3.9+** (the main module includes `mvnw`)
- **MySQL 8.0+**
- **Redis Stack 7+** — plain Redis does not provide the RediSearch commands used by `RedisVectorStore`
- Optional: Docker + Docker Compose
- An API key for an OpenAI-compatible chat + embedding provider

### 1. Get the code

```bash
git clone https://github.com/<your-account>/ai-mental-health-assistant.git
cd ai-mental-health-assistant
```

### 2. Start MySQL and Redis Stack

Using Docker:

```bash
docker compose up -d
```

This starts MySQL on `3306` (root password `root`, local development only) and Redis Stack on `6379`. On the **first** initialization of an empty MySQL volume, `sql/schema.sql` is executed automatically from `/docker-entrypoint-initdb.d`.

To initialize the schema manually:

```bash
# Bash / Git Bash
mysql -h 127.0.0.1 -u root -proot mental_health_assistant < sql/schema.sql

# PowerShell
Get-Content .\sql\schema.sql | mysql -h 127.0.0.1 -u root -proot mental_health_assistant
```

### 3. Configure environment variables

| Variable | Default | Required | Description |
| --- | --- | --- | --- |
| `DB_URL` | local MySQL URL | No | JDBC URL |
| `DB_USERNAME` | `root` | No | MySQL user |
| `DB_PASSWORD` | empty | **Yes** | MySQL password |
| `REDIS_HOST` | `127.0.0.1` | No | Redis host |
| `REDIS_PORT` | `6379` | No | Redis port |
| `REDIS_PASSWORD` | empty | No | Redis password |
| `OPENAI_API_KEY` | `not-configured` | **Yes** | API key for the LLM provider |
| `OPENAI_BASE_URL` | `https://api.siliconflow.cn` | No | OpenAI-compatible base URL |
| `CHAT_MODEL` | `deepseek-ai/DeepSeek-V4-Flash` | No | Chat model name |
| `EMBEDDING_MODEL` | `BAAI/bge-large-zh-v1.5` | No | Embedding model (must be 1024-dim) |
| `JWT_SECRET` | placeholder | **Yes** | HMAC256 secret, at least 32 characters |
| `SERVER_PORT` | `8888` | No | Main service port |
| `MCP_SERVER_PORT` | `9060` (dev profile) | No | MCP server port |
| `MCP_SERVER_URL` | `http://localhost:9060` | No | MCP SSE endpoint used by the client |
| `MCP_CLIENT_ENABLED` | `true` | No | Disable to run without MCP |
| `UPLOAD_DIR` | `./uploads` | No | Local file storage directory |

PowerShell:

```powershell
$env:DB_PASSWORD="your-db-password"
$env:OPENAI_API_KEY="sk-your-key"
$env:JWT_SECRET="replace-with-a-random-string-of-32-or-more-characters"
```

Bash:

```bash
export DB_PASSWORD="your-db-password"
export OPENAI_API_KEY="sk-your-key"
export JWT_SECRET="replace-with-a-random-string-of-32-or-more-characters"
```

`.env.example` lists every variable. Spring Boot does not load `.env` automatically — export the variables or set them in your IDE run configuration.

### 4. Start the MCP server (recommended)

```bash
cd ai-Assistant-mcpserver
mvn spring-boot:run
```

The default `dev` profile listens on `9060`. The SSE endpoint is `http://localhost:9060/sse`. Use `-Dspring-boot.run.profiles=prod` for port `9999`.

If you do not need MCP, set `MCP_CLIENT_ENABLED=false` and skip this step.

### 5. Start the main service

```bash
cd ai-Assistant
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

On startup, `RedisVectorStore` creates the `mental-health-vectorstore` index if it does not exist. Redis Stack must be reachable, otherwise the application fails fast.

### 6. Smoke test

Register a user:

```bash
curl -X POST http://localhost:8888/api/user/add \
  -H "Content-Type: application/json" \
  -d '{"username":"demo_user","email":"demo@example.com","password":"demo123","confirmPassword":"demo123","userType":1}'
```

Log in and copy `data.token` from the response:

```bash
curl -X POST http://localhost:8888/api/user/login \
  -H "Content-Type: application/json" \
  -d '{"username":"demo_user","password":"demo123"}'
```

Start a session:

```bash
curl -X POST http://localhost:8888/api/psychological-chat/session/start \
  -H "Content-Type: application/json" \
  -H "token: <YOUR_TOKEN>" \
  -d '{"sessionTitle":"First session","initialMessage":"I have felt anxious lately"}'
```

Then stream a message (replace `<SESSION_ID>`):

```bash
curl -N -X POST http://localhost:8888/api/psychological-chat/stream \
  -H "Content-Type: application/json" \
  -H "token: <YOUR_TOKEN>" \
  -d '{"sessionId":"<SESSION_ID>","userMessage":"I have trouble sleeping"}'
```

You should see `event:message` frames followed by `event:done`. Add `"baseId":"<KNOWLEDGE_BASE_ID>"` to enable RAG for that turn.

---

## API Overview

All endpoints require the header `token: <JWT>` unless they are public (`/api/user/login`, `/api/user/add`, `/api/user/logout`, `/uploads/**`).

<details>
<summary><strong>Authentication</strong></summary>

| Method | Path | Description |
| --- | --- | --- |
| POST | `/api/user/add` | Register |
| POST | `/api/user/login` | Log in (username or email) |
| POST | `/api/user/logout` | Log out (stateless; client discards token) |
| GET | `/api/user/current` | Current user profile |

</details>

<details>
<summary><strong>Counseling chat</strong></summary>

| Method | Path | Description |
| --- | --- | --- |
| POST | `/api/psychological-chat/session/start` | Create a session |
| POST | `/api/psychological-chat/stream` | SSE streaming chat |
| GET | `/api/psychological-chat/sessions` | Paged session list |
| GET | `/api/psychological-chat/sessions/{sessionId}/messages` | Session messages |
| DELETE | `/api/psychological-chat/sessions/{sessionId}` | Delete a session |
| GET | `/api/psychological-chat/session/{sessionId}/emotion` | Latest session emotion analysis |
| GET | `/api/psychological-chat/admin/sessions` | Admin: paged sessions |
| GET | `/api/psychological-chat/admin/sessions/{sessionId}/messages` | Admin: session messages |

</details>

<details>
<summary><strong>Emotion diary</strong></summary>

| Method | Path | Description |
| --- | --- | --- |
| POST | `/api/emotion-diary/add` | Create today's diary |
| GET | `/api/emotion-diary/page` | Current user's diaries |
| PUT | `/api/emotion-diary/{id}` | Update own diary |
| DELETE | `/api/emotion-diary/{id}` | Delete own diary |
| GET | `/api/emotion-diary/admin/page` | Admin: search all diaries |
| DELETE | `/api/emotion-diary/admin/{id}` | Admin: delete any diary |

</details>

<details>
<summary><strong>Knowledge articles</strong></summary>

| Method | Path | Description |
| --- | --- | --- |
| GET | `/api/knowledge/article/page` | Published articles (supports AI recommendation sorting) |
| GET | `/api/knowledge/article/{id}` | Article detail (increments read count) |
| GET | `/api/knowledge/category/tree` | Category tree |
| GET | `/api/knowledge/admin/article/page` | Admin: paged articles |
| GET | `/api/knowledge/admin/article/{id}` | Admin: article detail |
| POST | `/api/knowledge/article` | Admin: create article |
| PUT | `/api/knowledge/article/{id}` | Admin: update article |
| PUT | `/api/knowledge/article/{id}/status` | Admin: publish / unpublish |
| DELETE | `/api/knowledge/article/{id}` | Admin: delete article |

</details>

<details>
<summary><strong>Personal knowledge bases</strong></summary>

| Method | Path | Description |
| --- | --- | --- |
| POST | `/api/knowledge-base` | Create a knowledge base |
| GET | `/api/knowledge-base/page` | Paged knowledge bases |
| DELETE | `/api/knowledge-base/{baseId}` | Delete a knowledge base |
| GET | `/api/knowledge-base/article/page` | Articles available to add |
| POST | `/api/knowledge-base/{baseId}/articles` | Add article(s) to a base |
| GET | `/api/knowledge-base/{baseId}/articles` | List articles in a base |
| DELETE | `/api/knowledge-base/{baseId}/articles/{articleId}` | Remove an article from a base |

</details>

<details>
<summary><strong>Files and analytics</strong></summary>

| Method | Path | Description |
| --- | --- | --- |
| POST | `/api/file/upload` | Upload an image (10 MB limit, extension whitelist) |
| GET | `/api/data-analytics/overview` | Dashboard aggregates |

</details>

---

## Runtime Constants

| Constant | Value | Location |
| --- | --- | --- |
| Chat memory window | 30 messages | `ChatClientConfig` |
| RAG chunk size | 500 characters | `CustomTextSplitter` |
| RAG top-K | 5 | `PsychologicalSupportService` |
| Vector index / prefix | `mental-health-vectorstore` / `embedding:` | `RedisVectorStoreConfig` |
| Vector metadata | `articleId` (TAG), `Name` (TEXT) | `RedisVectorStoreConfig` |
| Vectorized marker TTL | 30 days | `KnowledgeBaseService` |
| Recommendation cache TTL | 48 hours | `UltimateAiRecommendService` |
| Degraded cache TTL | 1 minute | `UltimateAiRecommendService` |
| Emergency / batch / full limits | 40 / 10 / 100 articles | `UltimateAiRecommendService` |
| File limit | 10 MB | `application.yml` / `FileService` |

---

## Design Notes

- **Stateless authentication.** There is no server-side session. The JWT filter validates the token, re-checks the user's status from the database, and populates the `SecurityContext` on every request.
- **Identity is injected, not generated.** `ToolContext` carries `userId` and `sessionId`; the model never supplies them.
- **Retrieval is scoped.** The knowledge base id selects a set of article ids first, and the vector query is restricted by an `articleId` TAG filter rather than searching the entire index.
- **Consistency over atomicity across stores.** MySQL is the system of record; Redis is derived state. Business writes commit first, vector maintenance follows, and cleanup methods avoid `@Transactional` to keep failure domains small.
- **Failure-tolerant recommendation.** A degraded result is served from a short-lived cache instead of blocking the page on a slow LLM call; the scheduled full run refreshes quality in the background.
- **Admin APIs are separated by package and path** (`/admin/...`) and share the same authenticated filter chain.

---

## Known Limitations

- **Role-based authorization is not enforced yet.** Admin controllers are authenticated but currently have no `@PreAuthorize` / role checks. Do not expose the service publicly without adding them.
- **Vector cleanup is best effort.** There is no periodic reconciliation job. If a Redis delete fails after MySQL committed, an orphan vector can remain; the 30-day marker may also expire while a vector still exists. Re-vectorization is idempotent (delete-before-add), but it costs extra embedding calls.
- **MCP tool callbacks do not forward `ToolContext` in Spring AI 1.0.0.** Server-side identity injection is applied to local `@Tool` methods; remote MCP tools must not rely on `ToolContext`.
- **No similarity threshold** is applied to vector search (top-K only). Hallucination control relies on the prompt instruction to answer "I don't know" when context is missing.
- **Local file storage only.** `uploads/` is served through a static resource mapping; production deployments should use object storage.
- **Single-node scheduling.** The scheduled recommendation jobs have no distributed lock; running multiple instances would duplicate work.
- **No OpenAPI/Swagger** and minimal automated tests (one context-load test). The test requires reachable MySQL, Redis Stack, and a valid API key.
- **JWT logout is client-side.** Tokens remain valid until expiry; add a denylist/refresh-token store for production.

---

## Security

- All credentials are provided through environment variables. No real API key, database password, JWT secret, or local path is committed.
- If you fork or previously published a version containing credentials, **revoke and rotate them**. Removing a secret from the latest commit does not remove it from Git history; use `git filter-repo` or BFG Repo-Cleaner, then rotate the secret again.
- Change the default MySQL password in `docker-compose.yml` before using it anywhere beyond local development.
- Use HTTPS, a strong JWT secret, short token lifetimes, and role checks before any public deployment.

---

## Origin & Acknowledgements

This project was initially implemented by following the Bilibili course **“AI+Java项目+SpringBoot+SpringAI+Vue3项目实战AI全栈企业级心理健康助手项目”** by the channel **AI全栈项目**:

- Course video: <https://www.bilibili.com/video/BV1wHfmBDE4a/>

The repository owner has since modified and extended the course implementation for personal learning and portfolio purposes. All rights to the original course materials, design, and code belong to the course author. The course page states **“未经作者授权，禁止转载”** (unauthorized reproduction is prohibited), so this repository must not be treated as an authorized redistribution of the course code. If you are the author and would like attribution changes or removal, please open an issue.

If you are learning from the same course, please obtain the course through official channels and respect the author's terms.

## License

No open-source license is included yet. Because the project contains course-derived code, do not add a permissive license or redistribute it without the original author's permission.
