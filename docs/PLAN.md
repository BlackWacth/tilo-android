# Tilo Android 开发总体规划

版本：v0.1（规划稿，待确认）
日期：2026-12-30
输入依据：
- `tilo-android` 现状：仅 `PRD.md` / `AGENT.md` / 空目录骨架（git `4398db9`），无 Gradle、无代码
- `tilo-server` 现状：M1–M4 全部 ✅（HEAD `ec70188`，代码基线 `1108ee1`），契约以 `tilo-server/docs/API.md` 为准
- 服务端产物实测：`content.db` 8,945,664 字节（words 7,298 / sentences 14,589 / lemma_index 9,128 / lessons 1,508）、发音 14,596 文件（126,122,090 字节）、`audio-pron.zip` 128,314,512 字节、manifest 2.7MB、version `2c215e0f4047`

---

## 1. 现状盘点

### 1.1 Android 仓库现状

| 项 | 状态 |
|---|---|
| 文档 | `AGENT.md`、`docs/PRD.md`（M1–M4 均 ⬜） |
| 代码 | 无：`app/src/main` 空，`core/{model,data,design}`、`feature/{flow,wordcard,readaloud,review}` 空目录（PRD 还列了 `feature/auth`，目录尚未建） |
| 构建 | 无 Gradle。本机无 JDK / Android SDK；根分区仅剩 ~4.6GB，`/vol1/1000` 有 ~288GB |
| 网络 | `dl.google.com`、`services.gradle.org` 本机可直连（200） |

### 1.2 服务端能力盘点（客户端可直接依赖）

所有 JSON 接口统一信封 `{ok, data}` / `{ok:false, error:{code,message,details}}`，**业务分支只认 `code`**。

| 能力 | 接口 / 资产 | 认证 | 客户端用途 |
|---|---|---|---|
| 账号 | `POST /api/v1/auth/register`、`/login`、`/refresh`、`/logout` | 无 | 游客模式外的可选账号；access 15min（900s），refresh 30 天一次一用轮转 |
| 内容查询 | `GET /api/v1/words/{id}`、`/lookup`、`/sentences`、`/lessons`、`/lessons/{code}/sentences` | JWT | **本地 content.db 可完全替代**（见 §1.3 发现 1） |
| 内容包 | `GET /api/v1/content/version`、`/content/manifest` | JWT | 内容更新检查与差量清单 |
| 内容静态资产 | `GET /content/db`、`/content/audio-pron.zip`、`/audio/{uk,us}/{word_id}.mp3` | **无** | 数据包 / 发音整包 / 单词语音（`immutable` 强缓存 + `ServeContent` 支持 Range） |
| 学情同步 | `POST/GET /api/v1/sync/progress` | JWT | rev 游标增量拉取 + ≤200 条批量推送 + 按条 LWW + tombstone |
| 健康检查 | `GET /healthz` | 无 | 服务器地址设置页连通性测试 |

服务端**不提供**：ASR 模型、TTS 模型、例句音频（`audio_ref` 恒为空串，例句朗读端侧 TTS）、服务端打分、服务端 FSRS 调度、推送通道。

### 1.3 阅读代码后发现的契约缺口 / 差异（需决策，见 §10）

1. **游客无法检查内容更新**：`content/version`、`content/manifest`、`lessons` 均要求 JWT，而 `/content/db`、`/audio/*` 是公开的。但 `content.db` 已含 `lessons` 表与 `sentences.lesson_id/lesson_order`，**课程、点词、句子流 100% 可本地离线完成**；只有「版本检查」对游客不可用。方案见 D2/D3。
2. **登录字段是 `username` 而非 email**：实际 `register/login` 只收 `username`（`^[A-Za-z0-9_]{3,32}$`）+ `password`（8–16），无 email 字段。规划按 API.md 执行；tilo-server PRD §4/§6 与 Android PRD 已按 API.md 修订对齐。
3. **ASR / TTS 模型没有服务端分发**：sherpa-onnx AAR 与模型需要另找来源（Maven/GitHub release），模型下载地址与校验方式需在 M3 开工前 spike 定案。
4. **`lesson` 无同步条目**：服务端只接受 `word` / `sentence` 两种 `item_type`；课程进度只能由 sentence 记录派生。
5. **`server_time` 只在 push 响应里**：`/healthz` 不带时间，客户端时钟校准只能依赖 `POST /sync/progress` 返回的 `server_time`（超前 5min 会被 `30001` 拒）。
6. **本机无 Java/SDK 且根分区紧张**：Android 构建必须走 Docker，Gradle/SDK 缓存要落在 `/vol1/1000/...`，不能落 `/`。
7. **服务端当前没有运行中的实例**：容器联调需要本地用 Docker 起 `tilo-server`（`data/` 已有 ETL 产物，可直接挂载，18080 端口）。

---

## 2. 总体架构与核心技术决策

### 2.1 架构总览

```mermaid
flowchart TB
    subgraph app["app 壳"]
        NAV["Navigation + 底部三栏<br/>学习 / 复习 / 我的"]
    end
    subgraph feature["feature 层（Compose + ViewModel MVI）"]
        AUTH["feature:auth<br/>登录 / 注册"]
        FLOW["feature:flow<br/>句子流"]
        CARD["feature:wordcard<br/>词卡 BottomSheet"]
        READ["feature:readaloud<br/>录音 + 评测 + 三色"]
        REVIEW["feature:review<br/>FSRS 复习"]
        PROFILE["feature:profile<br/>我的 / 设置 / 内容包 / 账号"]
    end
    subgraph core["core 层"]
        MODEL["core:model<br/>纯 Kotlin DTO / 领域 / 算法<br/>无 Android 依赖"]
        DESIGN["core:design<br/>Material3 主题 / 组件"]
        DATA["core:data<br/>Room（用户进度）· SQLDelight（content.db）<br/>Ktor Client · DataStore · 内容包管理<br/>sherpa-onnx · TTS · 播放器"]
    end
    app --> feature --> core
    DATA --> MODEL
    DESIGN --> MODEL
```

依赖方向不变：`feature → core/{model,data,design}`，`core/model` 只依赖 Kotlin 标准库 + `kotlinx-serialization` + `kotlinx-coroutines`（纯 JVM 可测）。

### 2.2 关键决策（编号供确认）

| # | 决策 | 推荐方案 | 理由 / 备选 |
|---|---|---|---|
| D1 | 内容查询路径 | **本地 `content.db` 优先**，服务端 `/lookup`、`/words`、`/sentences`、`/lessons` 仅在「本地包缺失且在线」时兜底 | 离线优先、零网络延迟、游客可用；服务端接口与本地表一一对应，冗余但保留不删 |
| D2 | 内容包访问层 | **SQLDelight 只读驱动读 `content.db`**（`app.cash.sqldelight`，JVM 驱动可在单测直接跑真库）；用户进度用 **Room** | Room 打开非 Room 生成的预置库要处理 identity hash 与整包替换，且换库后句柄失效难管理；SQLDelight 可直接连接外部文件并在替换时重开。PRD「Room 本地库」仍用于用户数据 |
| D3 | 首个内容包来源 | **APK assets 内置 `content.db` + 版本元数据**（约 8.5MB），首次启动复制到 `filesDir`；后续更新走网络 | 游客开箱即用、无网可玩；代价 APK +8.5MB。备选：游客首启强制下载 `/content/db`（但无版本可比对，更新仍缺端点） |
| D4 | 例句 TTS | MVP 用 **Android 系统 `TextToSpeech`**（en-US/en-GB、可调语速）；Piper/端侧模型留到 M3 后按需替换 | 零模型体积、零下载；引擎离线语音包在多数设备可用，不可用时提示。备选：sherpa-onnx Piper（+~60MB 模型） |
| D5 | ASR 模型 | **sherpa-onnx 离线识别器**，候选 `zipformer-en` int8 / `whisper tiny.en|base.en` int8；M3 先做 spike 实测（准确率/首字延迟/内存/包体）后定 | 模型由 App 设置页下载并做 sha256 校验，存 `filesDir/models/asr`（服务端不托管，M3 前确认固定 URL 与许可证） |
| D6 | DI | **M1 直接引入 Hilt** | PRD 写「手动或 Hilt（M2 引入）」，但 M2 再改会造成全模块构造函数重写；建议修订 PRD，M1 即 Hilt |
| D7 | 展示层模式 | 每屏 `MVI`：`ViewModel` + 不可变 `UiState` + `StateFlow` + 单次事件 `Channel`（自实现，不引 molecule） | 可测、状态单向 |
| D8 | Token 存储 | DataStore Preferences + **Android Keystore AES-GCM 加密**（自写小封装） | `security-crypto` 已弃用/仅 alpha；不把明文 token 写磁盘 |
| D9 | 模块增补 | 新增 **`feature:profile`**（我的：账号、内容包、音频包、模型、设置、关于、同步状态） | PRD 只列了 5 个 feature；底部导航第三栏需要落点 |
| D10 | 游客进度与登录 | 首次登录时弹窗询问「合并游客进度到账号」→ 复制为账号条目、`updatedAt=now`、`dirty=1` 后推送；游客库保留但不再展示 | 避免丢学习数据；也允许选择不合并 |
| D11 | 登出后的本地数据 | 保留账号维度数据（`accountId` 隔离），重新登录即恢复；不同账号互不可见 | 多账号隔离；清理由「我的 → 清除本账号数据」显式触发 |
| D12 | UI 默认语言/主题 | 中文文案、默认跟随系统深浅色（Material3 dynamic color 可选） | 目标用户中文母语 |

### 2.3 关键流程一句话

- **点词**：token 小写归一 → `words.id` 精确 → `lemma_index.word_id` → 未命中走**内置虚词/缺词词典**（本地 JSON）→ 仍未命中显示「未收录」。
- **跟读**：录音 16k mono PCM → 能量 VAD 自动断句 → sherpa-onnx 转写 → 文本归一 → 词级编辑距离对齐 → 绿(对)/黄(漏)/红(错) + 完成度分数 → 错词入 FSRS 队列、句子记录落本地。**音频不出设备、评测后删除。**
- **复习**：FSRS 本地调度（词条卡片）→ 在含该词的句子语境中复习 → 自评 4 档。
- **同步**：本地 Room 为唯一真相源；脏条目队列 push（按条 LWW）→ 按 `rev` 游标 pull（含 tombstone）→ 直到「队列空 且 `has_more=false`」。

---

## 3. 模块与包结构

```
tilo-android/
├── build-logic/                     # 约定插件：tilo.android.library / tilo.android.app / tilo.pure.kotlin
├── gradle/libs.versions.toml        # 版本目录（唯一版本源）
├── app/                             # 壳：MainActivity、TiloApp(Application)、导航、BottomBar、主题入口、Hilt 装配
├── core/
│   ├── model/                       # 纯 Kotlin：DTO、领域模型、错误码、tokenizer、对齐算法、FSRS 封装接口
│   ├── data/                        # Room / SQLDelight / Ktor / DataStore / 内容包管理 / 音频 / ASR / TTS / 仓库实现
│   └── design/                      # Material3 主题、Tokens、通用组件（ScoreRing、TokenSpan、Loading/Error 视图）
├── feature/
│   ├── auth/                        # 登录 / 注册
│   ├── flow/                        # 句子流（课程列表 + 一句一屏）
│   ├── wordcard/                    # 词卡 BottomSheet（含发音按钮、义项、例句、加入复习）
│   ├── readaloud/                   # 跟读：录音、识别中、三色结果、重录
│   ├── review/                      # 复习队列与自评
│   └── profile/                     # 我的：账号、内容包/音频包/模型管理、设置、同步状态、关于
└── docs/                            # PRD.md、PLAN.md（本文）
```

### 3.1 core:model 包（`com.tilo.model.*`）

- `api/ApiEnvelope.kt`：`ApiEnvelope<T>(ok, data?, error?)`、`ApiErrorBody(code, message, details)`、`ErrorCode` 常量对象（10001–10006 / 20001–20005 / 30001–30003 / 40000+ / 50000）
- `dto/AuthDtos.kt`：`UserDto`、`TokensDto`、`RegisterRequest`、`LoginRequest`、`RefreshRequest`、`LogoutRequest`
- `dto/ContentDtos.kt`：`WordDto`、`WordDetailDto`、`LookupData(exact, word)`、`SentenceDto`、`LessonDto`、`PageData<T>(items, nextCursor)`、`ContentVersionData`、`ManifestData{version, generatedAt, db, audio{files[],bytes}, packs[]}`、`LessonSentencesData`
- `dto/SyncDtos.kt`：`ProgressItemDto`、`SyncPushRequest`、`SyncPushData(results, serverTime)`、`SyncPushResult(itemType,itemId,status,rev,updatedAt,item?)`、`SyncPullData(items,nextCursor,hasMore)`
- `domain/Word.kt`、`Sentence.kt`、`Lesson.kt`、`LookupResult`、`WordSource(LOCAL_EXACT, LOCAL_LEMMA, FALLBACK_DICT, NOT_FOUND)`
- `text/Tokenizer.kt`：句子 → 可点击 token（保留原文区间、前后标点）；`normalizeToken()` 与 `normalizeSentenceForFingerprint()`、`normalizeForEval()`
- `eval/Alignment.kt`：`EvalResult(tokens: List<TokenEval>, score, matches, missing, wrong, extra)`，`TokenStatus(GREEN,YELLOW,RED)`；词级 DP 对齐纯函数
- `progress/SentenceKey.kt`：`sha256(normalizeSentence(en))` 前 16 位 hex
- `progress/ProgressPayload.kt`：`read_scores` JSON 结构（客户端自定义）与 FSRS 状态映射

### 3.2 core:data 包（`com.tilo.data.*`）

`net/`（TiloApi、Envelope 解包、TokenInterceptor、TokenRefresher、ApiException、BaseUrlProvider）、`store/`（TokenStore、SettingsStore）、`db/user/`（Room Database + DAO + Entity）、`db/content/`（SQLDelight DAO 封装 ContentRepository，含句柄热替换）、`content/`（ContentPackageManager、ManifestDiff、Downloader、BuiltinDictionary）、`audio/`（WordAudioPlayer、SentenceTts、AudioCache）、`asr/`（Recorder、Vad、SherpaAsrEngine、ModelManager）、`review/`（FsrsScheduler 适配、ReviewRepository）、`sync/`（SyncEngine、SyncWorker）、`di/`（Hilt modules）

### 3.3 关键文件/数据落盘

```
filesDir/
├── content/content.db              # 只读内容库（整包替换）
├── content/version.json            # {version, sha256, updatedAt}
├── audio/{uk,us}/{word_id}.mp3     # 单词发音缓存（按需/整包解压）
├── models/asr/**                   # sherpa-onnx 模型
├── models/tts/**                   # 预留（Piper）
└── databases/tilo-user.db          # Room 用户学习数据
datastore/settings.preferences_pb   # 设置 + token（Keystore 加密）
cacheDir/recordings/                # 临时录音（评测完即删）
```

---

## 4. 数据层设计

### 4.1 本地内容库（`content.db`，只读）

表结构（服务端 ETL 生成，客户端不改）：

| 表 | 关键列 | 行数 |
|---|---|---|
| `words` | `id`(PK, lemma) `w` `uk_ipa` `us_ipa` `senses_json` `collocations_json` `family_json` `tip` `cefr` `topic` | 7,298 |
| `sentences` | `id`(PK) `en`(UNIQUE) `zh` `source_word_id` `cefr` `topic` `len_words` `audio_ref`(恒空) `lesson_id` `lesson_order` | 14,589 |
| `lemma_index` | `surface`(PK) `word_id` | 9,128 |
| `lessons` | `id` `code`(UK) `title` `cefr` `topic` `order_idx` `sentence_count` | 1,508 |

客户端关键查询（等价于服务端接口，纯本地）：

```sql
-- 点词 1/2 级
SELECT ... FROM words WHERE id = :normalized;
SELECT word_id FROM lemma_index WHERE surface = :normalized;
-- 词条例句（= /words/{id} examples）
SELECT en, zh FROM sentences WHERE source_word_id = :wordId ORDER BY id LIMIT 3;
-- 课程列表（= /lessons?cefr=）
SELECT code,title,cefr,topic,order_idx,sentence_count FROM lessons
 WHERE cefr = :cefr AND order_idx > :after ORDER BY order_idx LIMIT :limit;
-- 按课句子（= /lessons/{code}/sentences）
SELECT s.* FROM sentences s JOIN lessons l ON s.lesson_id = l.id
 WHERE l.code = :code ORDER BY s.lesson_order;
-- 复习语境句：取含目标词的一句
SELECT en, zh FROM sentences WHERE source_word_id = :wordId
 ORDER BY ABS(len_words - 8), id LIMIT 1;
```

- JSON 列（`senses_json` 等）用 `kotlinx-serialization` 解析，解析失败按空列表处理（不崩）。
- **整包替换**：所有访问经 `ContentRepository`（互斥锁 + 版本号）；替换流程 = 关闭旧连接 → 原子重命名 → 重新打开 → 版本 Flow 更新；`lesson_id` 等不做跨版本缓存。
- 测试：SQLDelight `JdbcSqliteDriver` 直接挂真 `content.db` 跑 DAO/查询单测（JVM，无需设备）。

### 4.2 用户数据（Room，`tilo-user.db`）

```sql
CREATE TABLE progress_item (
  account_id   INTEGER NOT NULL,      -- 0 = 游客；>0 = 服务端 user.id
  item_type    TEXT    NOT NULL,      -- word | sentence
  item_id      TEXT    NOT NULL,      -- word: lemma；sentence: sha256(归一 en)[:16]
  fsrs_json    TEXT    NOT NULL DEFAULT '{}',  -- word 卡片状态（FSRS 库序列化）
  read_json    TEXT    NOT NULL DEFAULT '{}',  -- read_scores（跟读统计）
  due_at       INTEGER,               -- word 卡片到期（epoch millis，索引）
  deleted      INTEGER NOT NULL DEFAULT 0,
  updated_at   TEXT    NOT NULL,      -- 客户端修改时刻 RFC3339 UTC
  rev          INTEGER NOT NULL DEFAULT 0,     -- 服务端 rev（本地领先时为 0）
  dirty        INTEGER NOT NULL DEFAULT 0,     -- 1 = 待推送
  PRIMARY KEY (account_id, item_type, item_id)
);
CREATE INDEX idx_progress_due ON progress_item(account_id, deleted, due_at);
CREATE INDEX idx_progress_dirty ON progress_item(account_id, dirty);

CREATE TABLE sync_state (
  account_id   INTEGER PRIMARY KEY,
  cursor       INTEGER NOT NULL DEFAULT 0,   -- 已消费的最大 rev
  clock_offset_ms INTEGER NOT NULL DEFAULT 0,
  last_sync_at INTEGER
);
```

- `read_scores` 客户端 JSON（服务端 opaque，≤4KB）：`{"attempts":3,"best":92,"last":88,"lastAt":"...","missed":["word1"],"red":1,"yellow":1}`。
- `fsrs_state`：采用 fsrs 库字段（`due/stability/difficulty/elapsedDays/scheduledDays/reps/lapses/state/lastReview`），序列化后校验 ≤4KB。
- 待推队列 = `dirty=1` 查询，不另建队列表（避免双写不一致）。
- 单测：Room `inMemoryDatabaseBuilder`（Robolectric）验证 DAO 与冲突应用规则。

### 4.3 DataStore 键

`server_base_url`、`access_token`、`refresh_token`、`token_expires_at`、`user_id`、`username`、`guest_name`、`accent(uk|us)`、`tts_rate`、`wifi_only_download`、`cefr_level`、`bundle_version`（初始包版本）、`asr_model_id`、`last_known_app_version`。Token 写入前经 Keystore 加密封装。

---

## 5. 网络层与契约映射

### 5.1 端到端对应表

| 客户端调用 | 接口 | 认证 | 错误码处理 |
|---|---|---|---|
| 注册 | `POST /api/v1/auth/register` | 无 | `10003`→details 逐字段提示；`10001`→用户名占用；`40000`→通用 |
| 登录 | `POST /api/v1/auth/login` | 无 | `10002`→「用户名或密码错误」；`40000`→通用 |
| 刷新 | `POST /api/v1/auth/refresh` | 无 | `10004/10005/10006`→清 token 转未登录（不重试）；成功后**丢弃旧 refresh，保存新一对** |
| 登出 | `POST /api/v1/auth/logout` | 无 | 幂等；网络失败也清本地 token |
| 更新检查 | `GET /api/v1/content/version` | JWT | `20004`→「服务端内容未就绪」；仅已登录执行 |
| 差量清单 | `GET /api/v1/content/manifest` | JWT | `20004`；2.7MB 仅版本变化时拉 |
| 下载数据包 | `GET /content/db` | 无 | `40001/20005` 按失败处理；sha256 校验 |
| 单词语音 | `GET /audio/{uk|us}/{word_id}.mp3` | 无 | `20005`→本地兜底 TTS |
| 发音整包 | `GET /content/audio-pron.zip` | 无 | 设置页手动；支持 Range 续传 |
| 在线兜底查询 | `/lookup`、`/words/{id}` | JWT | `20002`→内置词典兜底；离线时不调用 |
| 同步 | `POST/GET /api/v1/sync/progress` | JWT | `30001`→记录+丢弃/修复该条；`30002`→不应出现（客户端参数 bug）；`30003`→拆分 ≤200；`30002/30003` 不重试死循环 |
| 连通性 | `GET /healthz` | 无 | 设置页「测试连接」 |

### 5.2 网络层要点

- Ktor Client + OkHttp engine + `ContentNegotiation(kotlinx-serialization)` + `Json { ignoreUnknownKeys = true; explicitNulls = false }`；超时 connect 10s / socket 30s（下载单独放宽）。
- **信封解包**：统一 `safeCall { }` 包装：非 2xx 也先尝试解析 `error.code`；成功但 `ok=false` 同样按 `code` 抛 `ApiException(code, message, details)`。**不用 HTTP 状态码做业务分支**。
- **401 刷新单飞**：拦截器检测 `10004`（access 缺失/无效）或 `10005`（access 过期）→ `Mutex` 内单次 `/auth/refresh` → 成功后重试原请求一次；并发请求等待同一刷新结果；刷新失败（`10004/10005/10006`）→ 清 token、`SessionState` 变 `LoggedOut`，UI 提示重新登录；游客请求不受影响。
- **广播/单次事件**：`SessionState`（`Guest` / `LoggedIn(user)`）`StateFlow` 供全局观察。
- **时钟校准**：每次 push 响应记录 `offset = parse(server_time) - now()`（取多次最小偏差/简单覆盖），存 `sync_state.clock_offset_ms`；推送的 `updated_at = now() + offset`（秒级 UTC），避免超前 5 分钟被判 `30001`。
- Base URL 可配置（`settings` 中默认值在构建时注入），联调指向 `http://<NAS-IP>:18080`，正式可走公网反代 HTTPS。

---

## 6. 关键流程详细设计

### 6.1 冷启动流程

```mermaid
flowchart TD
    A["Application 启动"] --> B{"filesDir/content/content.db 存在？"}
    B -->|否| C["从 assets 复制内置 content.db + version.json"]
    B -->|是| D["打开 ContentRepository"]
    C --> D
    D --> E["读 DataStore：登录态 / 设置"]
    E --> F{"已登录？"}
    F -->|是| G["后台触发：内容版本检查 + 同步 SyncEngine"]
    F -->|否| H["跳过网络检查，直接可用"]
    G --> I["进入主界面：学习 / 复习 / 我的"]
    H --> I
```

首启还需：显示一次「CC BY 4.0 署名」（About/首启欢迎页均可）；Wi-Fi-only 下载开关默认开。

### 6.2 内容包更新算法（已登录）

```
1. GET /content/version → 与本地 version.json 比对；相同 → 结束（零下载）
2. 不同 → GET /content/manifest（2.7MB）
3. 数据包：manifest.db.sha256 与本地不同 → 下载 /content/db 到 content.db.tmp（支持 Range 续传），校验 sha256+bytes → 关闭旧库 → 改名 → 重开（失败回滚旧文件）
4. 音频：对 manifest.audio.files 逐个比对本地文件（存在且大小相符先跳过；大小不符或抽样/全量 sha256 不符 → 入下载队列）→ 并发 ≤4 逐文件下载到 *.tmp → 校验 sha256 → 改名（失败保留旧缓存不清）
5. 全部完成后写 version.json（version/db.sha256/updatedAt），清理 tmp；失败则保留旧版本并提示可重试
6. 更新前检查可用空间（≥ 新增数据 + 20MB 余量）
```

- 默认 Wi-Fi-only；移动网络下提示确认。
- 进度：百分比 + 当前文件数/总数 + 已下字节；前台服务（`ForegroundService`/`WorkManager` 长任务）承载大包下载，通知进度；支持取消（已下载文件保留）。
- 整包 `audio-pron.zip`（设置页，可选）：下载 zip（Range 续传）→ 解压到 `audio/`（注意 zip 内部结构是 `audio/uk/*` 还是 `uk/*`，M2 第一步核对实际 zip 目录）→ 按目录结构落位 → 之后按需下载直接命中本地。

### 6.3 点词三级查找

```kotlin
suspend fun lookup(rawToken: String): LookupResult {
    val norm = Tokenizer.normalizeToken(rawToken)          // 小写 + 去首尾标点（与服务端 normalizeInput 一致）
    if (norm.isEmpty()) return NotFound(rawToken)
    content.wordById(norm)?.let { return Exact(it) }        // 1) words.id 精确
    content.lemmaWordId(norm)?.let { content.wordById(it)?.let { w -> return Lemma(w) } }  // 2) lemma_index
    builtinDict.lookup(norm)?.let { return Fallback(it) }   // 3) 内置缺词/虚词词典（JSON 资产）
    return NotFound(rawToken)
}
```

- **内置词典生成**：用脚本对 `content.db` 全部 `sentences.en` 分词、对 `words.id + lemma_index.surface` 求差集，按词频取前 300–500，人工/AI 起草简明释义（词性 + 中文 + 可选音标）；以 JSON 资产放 `core:data/src/main/assets/fallback_dict.json`，带生成脚本与覆盖率断言单测。
- 词卡内容：词条、uk/us 音标、发音按钮、义项（pos/zh/en）、搭配、词族、tip、CEFR/Topic 标签、例句（本地 `sentences` 前 3 条 + 中文）、「加入复习」按钮。
- 词卡以 `ModalBottomSheet` 展示；点词高亮 token（`AnnotatedString` + 字符偏移命中测试）。

### 6.4 单词发音播放

```
播放(wordId, accent):
  1) filesDir/audio/{accent}/{wordId}.mp3 存在 → 直接播放
  2) 否则在线 GET /audio/{accent}/{wordId}.mp3（网络允许）→ 落在 cacheDir/audio-tmp → 校验非空 → 原子移动到 filesDir/audio/... → 播放
  3) 下载失败（离线/无该词音频 20005）→ 系统 TTS 读单词（en-US/en-GB，标记降级）
```

- 使用 media3 ExoPlayer（或 MediaPlayer）单实例串行/可打断；词卡内 uk/us 两个按钮共享播放器，切换口音即打断重播。
- 音频文件名即 `word_id`（`^[a-z0-9-]+$`），无路径穿越风险，客户端仍需校验。

### 6.5 跟读评测（M3）

```mermaid
flowchart LR
    REC["AudioRecord 16k mono PCM16"] --> VAD["能量 VAD：静音自动停 + 最长 15s"]
    VAD --> WAV["写 tmp.wav"]
    WAV --> ASR["sherpa-onnx OfflineRecognizer"]
    ASR --> NORM["normalizeForEval：小写 / 去标点 / 缩略词归一"]
    TARGET["目标句 tokens"] --> NORM2["同样归一"]
    NORM --> DP["词级 Levenshtein DP + 回溯"]
    NORM2 --> DP
    DP --> R["每词：绿 = MATCH / 黄 = MISSING / 红 = WRONG<br/>extra = 多读词"]
    R --> SCORE["score = match / targetTokens × 100"]
    SCORE --> SAVE["写 sentence 记录 + read_scores<br/>错词入 FSRS 队列"]
    WAV -.->|评测完即删| DEL["删除临时音频"]
```

- **对齐算法**（core:model 纯函数，带单测表）：
  - token 归一：小写、去首尾标点、`n't → not`、`'re→are`、`'s→is`（或按词表配置），数字 `3 → three` 映射表；ASR 输出同样归一。
  - DP 代价：匹配 0，替换 1，插入 1，删除 1；回溯得到 target 每个 token 的状态：与 ASR 某 token 匹配 → GREEN；被删除（ASR 无对应）→ YELLOW；被替换 → RED。ASR 多余 token 计 `extra`（不单独标红，展示在识别原文里）。
  - 分数：`match / targetCount * 100`（四舍五入）；可附加 `extra` 提示但不扣分（MVP 从简，阈值可调）。
  - 错误词归并到 lemma：只对 GREEN 以外 token 走 `lookup()` 得 `word.id` 后入复习队列；查不到词条的 token（虚词等）只展示不建卡。
- **录音参数**：`AudioRecord(MIC, 16000, CHANNEL_IN_MONO, ENCODING_PCM_16BIT)`；读 buffer 3200 样本（100ms）计 RMS，连续静音 ≥900ms 且已有有效语音、或总长 ≥15s 自动结束；开始录音后 300ms 预热缓冲可丢弃；音频幅度值驱动麦克风动画。
- **权限**：`RECORD_AUDIO`；拒绝 → 说明原因 + 跳系统设置；未授权不展示录音按钮。评测失败（ASR 未加载/模型缺失）→ 明确提示去下载模型。
- **ASR 引擎**：`sherpa-onnx` Android AAR（建议 ABI `arm64-v8a` 起步，按需加 `armeabi-v7a`），`OfflineRecognizer` 每次 utterance 推理；模型放 `filesDir/models/asr/{modelId}/`，`ModelManager` 负责下载/校验/切换/删除。M3-T0 spike 先验证 AAR 接入方式与模型实测（延迟目标：10 词句子转写 <2s，中端机）。

### 6.6 FSRS 复习（M4）

- 调度：优先引入开源实现（如 `open-spaced-repetition/FSRS-Kotlin` 或 `FsrsKt`/`bee-fsrs`，M4-T0 评估许可证、Kotlin 2.x 兼容与可测性）；不合适则按 FSRS-5/6 公式自实现（调度纯函数，参数默认值）。
- 卡片来源：跟读中 RED/YELLOW 的词（lemma）自动建卡（state=New）；词卡手动「加入复习」也可建卡。
- 复习界面：显示含该词的例句（本地查询 `sentences.source_word_id=word`，按句长接近 8 词选一句），目标词高亮；先只显示句子 → 用户回想/点「显示答案」→ 展示释义 + 发音 → 自评 `重来(Again)/困难(Hard)/良好(Good)/简单(Easy)` → 写入 FSRS → 下一张。
- 复习队列：`due_at <= now` 的 word 卡片按 `due_at ASC`，每次会话上限可配（默认 20）；全部完成显示总结。
- 到期时间换算：`fsrs_state.due` ISO 时间 ↔ `due_at` epoch millis 同步维护，便于 SQL 排序/计数（底部导航角标）。
- 同步字段：word 条目 `fsrs_state` 存 FSRS 状态，`read_scores` 可存 `{"attempts":n,"best":score}`；sentence 条目 `read_scores` 存跟读记录，`fsrs_state` 留 `{}`。

### 6.7 同步协议客户端实现（M4）

**数据结构**：本地 `progress_item`（`dirty=1` 为待推）+ `sync_state(accountId, cursor, clockOffsetMs)`。

```
suspend fun sync(accountId): SyncResult {
  val api = apiFor(accountId)
  var rounds = 0
  while (rounds++ < 3) {
    // 1) 拉取：直到 has_more=false（每页 ≤200 消费完再推进游标，事务内完成）
    var hasMore = true
    while (hasMore) {
      val since = syncState.cursor
      val page = api.pull(since = since, limit = 200)          // GET /sync/progress
      db.transaction {
        page.items.forEach { remote -> applyRemote(remote) }   // 规则见下
        syncState.cursor = page.nextCursor
      }
      hasMore = page.hasMore
    }
    // 2) 推送：dirty 条目分批 ≤200
    var pushed = 0
    while (true) {
      val batch = db.dirtyBatch(accountId, 200)
      if (batch.isEmpty()) break
      val resp = api.push(batch.toRequests())                // POST /sync/progress
      saveClockOffset(resp.serverTime)                       // updated_at 校准
      db.transaction {
        resp.results.forEach { r -> applyPushResult(r) }
      }
      pushed += resp.results.size
    }
    // 3) 收敛：若本轮既无拉取新增又无推送 → 结束；否则再拉一轮拿回声/他端变更
    if (pushed == 0 && pulledNothing) break
  }
}
```

- `applyRemote(remote)`：
  - 本地无该条 → 插入（`dirty=0`，`rev=remote.rev`）。
  - 本地 `dirty=1` 且 `local.updatedAt > remote.updatedAt` → 保留本地（下一轮 push 赢）。
  - 否则（服务端不旧）→ 覆盖本地 `fsrs_json/read_json/deleted/updated_at/rev`，`dirty=0`；`remote.deleted=true` → 本地行标记 `deleted=1`（保留行以记录游标语义，不展示）。
- `applyPushResult(r)`：
  - `applied`：若本地仍是发送时的 `updatedAt` 且不被更新改动 → `dirty=0`，`rev=r.rev`；若发送后本地又被改（`updatedAt` 变了）→ 保留 `dirty=1` 下次再推。
  - `stale`：用 `r.item` 覆盖本地（同 `applyRemote`，`dirty=0`），可给用户轻提示「以云端为准」。
- **触发时机**：登录后立即；App 回前台（节流 ≥1min）；学习动作产生脏数据后 debounce 10s（仅联网状态）；网络恢复（ConnectivityManager）；手动「立即同步」；WorkManager 周期任务（≥15min，需联网 + 电量不低）。
- **失败处理**：网络异常 → 保留 dirty（不清游标），退避重试；`401` → 走刷新/登出；`30001` → 该条按字段错误丢弃 dirty 并记日志（防止死循环）；`30003` → 拆分批次。
- **游客**：不跑同步；登录后按 D10 合并并立即同步。
- **多设备一致**：服务端无推送，B 端变更只能由 A 端下次同步拉取；UI 显示「上次同步时间 / 待上传 N 条」。

### 6.8 账号状态与页面守卫

- 底部三栏：**学习**（句子流/课程）、**复习**（到期数角标）、**我的**。
- 未登录可用全部学习功能；「我的」显示游客卡片 + 「登录/注册」入口；登录后显示用户名、同步状态、登出。
- 登录页不阻塞启动；任何网络功能失败都不阻断离线学习。
- 注册成功即登录（响应直接带 token）。

---

## 7. 里程碑详细计划

> PRD 里程碑 M1–M4 与本节映射：M1 = M0+M1，M2–M4 一致，M5 为发布收尾。每里程碑结束按 `AGENT.md` 收尾：Docker 构建验证 → 实测 → 更新 `docs/PRD.md` §8（✅ 带日期与 commit）→ push 并核对远端。

### M0 — 构建与工程基建（前置，约 0.5–1 人日）

| 任务 | 产出 |
|---|---|
| 建 Gradle 多模块骨架（9 个模块）+ `settings.gradle.kts` + `libs.versions.toml` + `build-logic` 约定插件 | `build.gradle.kts`、模块 `build.gradle.kts` |
| 确定并锁定版本：Kotlin 2.x（K2）+ Compose Compiler 插件、AGP 8.x、Compose BOM、compileSdk/targetSdk 取最新稳定（≥35）、minSdk 26、JDK 17/21 | 版本目录 |
| Docker 构建环境：JDK+Android cmdline-tools+platforms 镜像（自行 build 一次）；Gradle 缓存与 SDK 放 `/vol1/1000/works/workspace/tilo/.cache/` | `docs/BUILD.md` + 构建脚本 `scripts/docker-build.sh` |
| 验证空工程 `:app:assembleDebug` 通过并产出 APK | APK 路径 + 哈希 |
| 起本地联调后端：`docker run ... -p 18080:8080 -v data:/app/data tilo-server`，`/healthz` 200 | 联调说明写入 BUILD.md |

**DoD**：Docker 内 `assembleDebug` 成功；`curl localhost:18080/healthz` 返回 `{"ok":true,...}`；本机无 root 属主残留。

### M1 — 壳工程 + 底部导航 + 登录/注册（PRD M1，约 2–3 人日）

| 任务 | 说明 |
|---|---|
| M1-T1 主题与组件 | `core:design`：Material3 色板、字体、间距 token；通用 `LoadingView/ErrorView/EmptyView` |
| M1-T2 导航壳 | 单 Activity、edge-to-edge、`NavHost` + 底部三栏（学习/复习/我的），各屏占位 |
| M1-T3 DTO 与错误码 | `core:model` 全部 DTO + `ErrorCode` + 领域模型雏形；序列化单测 |
| M1-T4 网络层 | Ktor client、信封解包、`TiloApi`（auth 4 接口）、`ApiException`；MockEngine 单测（成功/失败/10003 details） |
| M1-T5 Token 与刷新 | `TokenStore`（Keystore 加密）、单飞刷新拦截器（测试：10005→刷新→重放成功；刷新失败→清 token）；Hilt 装配 |
| M1-T6 登录/注册页 | `feature:auth`：用户名/密码表单、本地校验（3–32 正则 / 8–16 位）、错误映射（10001/10002/10003）、加载态、游客入口；ViewModel 单测 |
| M1-T7 我的页骨架（游客/已登录） | 账号卡片、登出入口（调 `/logout`，失败也清本地） |
| M1-T8 文档 | 更新 PRD §8 M1 状态；补 PRD 修订（登录字段 username、DI 改 Hilt 从 M1 起） |

**DoD**：Docker `assembleDebug` 过；单测全绿；真机连 18080：注册→自动登录→杀进程重启仍登录→退出→登录；错误码提示正确；离线可进入「学习」占位。

### M2 — 内容包 + 句子流 + 点词词卡（PRD M2，约 3–4 人日）

| 任务 | 说明 |
|---|---|
| M2-T1 content.db 访问层 | SQLDelight schema/查询、`ContentRepository`（含整包替换热切换）、真库 JVM 单测 |
| M2-T2 内置包与首启 | 把服务端 `data/content/content.db` + 版本元数据放入 assets；首启复制；`version.json` 管理 |
| M2-T3 内容包更新器 | version 比对 → manifest 差量 → db 下载校验替换 → 音频差量下载（并发、断点、sha256、原子落盘）→ 进度 UI；整包 zip 下载解压（设置页）；Wi-Fi-only 与空间检查 |
| M2-T4 内置兜底词典 | 脚本从 content.db 求未覆盖高频词 → `fallback_dict.json`（300–500 词）+ 覆盖率单测 |
| M2-T5 句子流 | `feature:flow`：CEFR 选择（默认 a1，可在我的改）、按 `lessons` 取课、一句一屏（英文大字可点 + 中文小字 + 课程内进度 + 下一句/上一句）；本地无网可用 |
| M2-T6 点词与词卡 | tokenizer + 点击命中；`feature:wordcard` BottomSheet：义项/音标/搭配/词族/tip/例句/加入复习入口 |
| M2-T7 音频播放 | `WordAudioPlayer`：本地→按需下载→TTS 兜底；uk/us 切换；播放态动画 |
| M2-T8 例句 TTS | 系统 TextToSpeech 封装（初始化、语言检查、语速、异常兜底） |
| M2-T9 课程进度 | 当前课程/句子位置本地记录（含游客），课程完成 → 下一课 |
| M2-T10 文档 | PRD 状态、DEPLOY/BUILD 说明更新 |

**DoD**：飞行模式下（内置包）能完整学习 1 课、点词弹卡、TTS 朗读；联网后（已登录）能检查版本并做差量更新（可用改 manifest 版本模拟）；单元测试覆盖 tokenizer、查找三级、fingerprint、DAO；真机 APK 实测通过。

### M3 — 跟读录音 + sherpa-onnx 转写 + 三色标记（PRD M3，约 4–6 人日，含 1 个 spike）

| 任务 | 说明 |
|---|---|
| M3-T0 Spike（先做，产出选型结论） | 接入 sherpa-onnx Android AAR（依赖来源、ABI、minSdk 兼容）；下载 2 个候选英文模型（zipformer-en int8 / whisper tiny.en 或 base.en int8）实测：10 词句转写准确率、延迟、内存、模型体积；确定模型与下载 URL + sha256；确认许可证 |
| M3-T1 录音与 VAD | `AudioRecord` 16k mono、RMS 能量 VAD 自动止、15s 上限、临时 WAV、录音动画、RECORD_AUDIO 权限流程 |
| M3-T2 ASR 封装 | `SherpaAsrEngine`（初始化/推理/释放）、`ModelManager`（下载校验、状态、缺失提示） |
| M3-T3 对齐算法 | `core:model` 词级 DP 对齐 + 归一化规则 + 分数；≥15 条单测向量（全对/漏词/换词/多词/缩写/数字/空结果） |
| M3-T4 跟读 UI | `feature:readaloud`：句子展示 → 录音 → 识别中 → 三色结果（目标句着色 + 识别原文 + 分数环）→ 重录/下一句/点错词弹卡 |
| M3-T5 落库 | 写 sentence 条目 `read_scores`（attempts/best/last/lastAt）；错词（lemma 可查）入本地复习候选（`dirty=1`）；临时音频删除 |
| M3-T6 文档与测试 | PRD 状态、模型来源记录（BUILD.md/README）、对齐单测、真机 5 句评测记录 |

**DoD**：真机 5 句测试：正常读 ≥ 多数绿；漏词黄；读错词红；分数合理；转写延迟可接受；无模型/无权限有清晰引导；音频不落盘持久、不上传；Docker 构建通过。

### M4 — FSRS 复习队列 + 进度云同步（PRD M4，约 3–4 人日）

| 任务 | 说明 |
|---|---|
| M4-T0 FSRS 选型 | 评估 `FSRS-Kotlin` / `FsrsKt` / `bee-fsrs`（或自实现）：许可证、字段可序列化性、确定性；写封装接口 `FsrsScheduler` + 单测（新卡→评分→下次 due） |
| M4-T1 Room 用户库 | `progress_item` + `sync_state` 实体/DAO/索引、迁移策略；`ProgressRepository`（读写/建卡/评分/删卡/合并游客） |
| M4-T2 复习流程 | `feature:review`：到期角标、复习会话（语境句 + 显示答案 + 自评 4 档）、完成页、空态 |
| M4-T3 同步引擎 | `SyncEngine`（push/pull/收敛/时钟校准/stale 覆盖/幂等）、触发点、WorkManager 周期同步、错误处理与节流；MockEngine + 内存库单测（游标分页、tombstone、stale、幂等、200 拆分） |
| M4-T4 账号联动 | 登录合并游客数据确认弹窗、登出保留账号数据、多账号隔离、我的页同步状态/手动同步 |
| M4-T5 联调验收 | 对 18080 容器双端场景：A 学习→推→B 拉；B 改→A 拉；旧时间戳 stale；deleted 传播；断网队列持久化 |
| M4-T6 文档 | PRD 状态（M1–M4 ✅）、README/BUILD 更新、commit 两段式（代码；状态引用 hash） |

**DoD**：单测全绿；真机（或一台设备 + curl 模拟第二端）完成一次多端收敛；本地建卡→复习→同步→第二端可见；离线产生的复习记录重连后自动上传；同步冲突结果符合 LWW 契约。

### M5 — 发布收尾与体验完善（提议，约 1–2 人日）

| 任务 | 说明 |
|---|---|
| 关于/合规 | CC BY 4.0 署名（Word Atlas contributors + 链接 + 修改说明）、开源许可证列表、版本号 |
| 设置完善 | 口音默认、TTS 语速、Wi-Fi-only、清除缓存、内容包/模型/音频包管理、服务器地址（隐藏调试入口或引导） |
| 首启引导 | 欢迎页（说明离线可用/权限说明）、CEFR 初始选择 |
| 发布构建 | release 签名 keystore（不入库，本地/环境变量）、ABI 拆包 arm64、混淆规则验证、APK 产出路径 |
| 已知缺口跟进 | 提案服务端提供公开版本端点（游客更新检查）；ASR/TTS 模型分发方案定稿；性能基线（冷启动、DB 查询、首句渲染） |

---

## 8. 测试与验收策略

| 层级 | 范围 | 工具 / 方式 |
|---|---|---|
| 纯逻辑单测（JVM） | tokenizer、normalize/fingerprint、三级查找决策、对齐算法、分数、FSRS 封装、同步冲突规则 | JUnit5/kotlin.test，`core:model` 无 Android 依赖 |
| 网络单测 | 信封解包、错误码映射、刷新单飞、推送批次、拉取分页 | Ktor `MockEngine` |
| 数据层单测 | content.db 查询（SQLDelight JVM 驱动挂真库）、Room DAO/Room 冲突应用（Robolectric） | Gradle `test` |
| 构建验证 | 每次改动 `:app:assembleDebug` + 单测 + `lint`（Docker） | `scripts/docker-build.sh` |
| 端到端联调 | 容器 `tilo-server`（18080，挂 `data/`）+ 真机 APK | 手测清单 + 必要时 curl 模拟第二设备 |
| 真机手测清单 | 每里程碑 DoD 中的真机项（注册登录、离线学习、点词、发音、跟读三色、复习、双端同步） | 手机安装 APK；记录结果到提交信息/PRD |

**无模拟器**（NAS 无 Android emulator），所以：JVM 单测尽量覆盖核心算法与数据层；设备相关（麦克风、sherpa-onnx、TTS、权限、UI 交互）依赖真机手测。APK 交付给用户可通过 `/vol1/1000/works/...` 输出并给下载链接。

**联调账号**：`tilo.db` 里已有测试用户（M3/M4 e2e 脚本注册的 `m3test_*`/`m4test_*`），客户端联调建议新注册专用用户（如 `android_dev1`），避免旧数据干扰 rev 断言。

---

## 9. 风险与对策

| 风险 | 影响 | 对策 |
|---|---|---|
| sherpa-onnx AAR 来源/版本不稳（非官方 Maven Central 原生包） | M3 阻塞 | M3-T0 先 spike；备选：GitHub release 下载 AAR 放 `libs/` 本地依赖；再备选：换 `whisper.cpp` Android 绑定（评估成本） |
| ASR 模型体积/准确率/延迟不达标 | 跟读体验差 | 备候选模型；模型可切换（ModelManager 多 modelId）；限制最长 15s；离线模型下载清晰引导 |
| 系统 TTS 设备无离线英文语音 | 例句朗读不可用 | 首次检查引擎/语音数据，缺失提示安装；后续可选内置 Piper 兜底 |
| content.db 整包替换与正在查询的 UI 竞争 | 崩溃/读到半新半旧 | 单入口 `ContentRepository` + Mutex + 版本 Flow；替换只在无活跃查询/关闭连接后；先做临时文件校验再切 |
| 120MB 音频下载中断/空间不足 | 更新失败 | 逐文件原子落盘 + Range 续传 + 空间预检 + Wi-Fi-only + 可取消；失败保留旧缓存 |
| Docker 构建占满根分区（仅剩 4.6GB） | 构建/系统异常 | 所有缓存（Gradle、SDK、构建输出）指到 `/vol1/1000/.../.cache`；禁用 `--no-daemon` 之外的常驻 |
| 同步时钟偏差导致 30001 | 无法推送 | `server_time` 校准偏移并持久化；超时/异常退回本地时间并记录；服务端 5min 阈值留余量 |
| 脏数据被 stale 覆盖造成困惑 | 学习进度丢失感 | UI 提示「已用云端进度覆盖」；Next 版本可加保留最后本地副本日志（MVP 可接受，契约即如此） |
| 游客无法检查内容更新 | 内容滞后 | 内置首包可玩；已登录才更新；M5 提案服务端公开版本端点或游客引导登录 |
| 单词音频文件名与词条 ID 对应 | 播放 404 | 统一用 `words.id`（lemma）拼 URL，仅 `[a-z0-9-]`；下载失败回退 TTS |
| 登录字段 PRD 与 API 不一致（email vs username） | 已修订 | 两端 PRD 已按 API.md 改为 username（server PRD §4/§6、Android PRD §4.4） |

---

## 10. 待确认决策（请按编号回复同意/改选）

| # | 问题 | 推荐 |
|---|---|---|
| 1 | 内容查询是否全部本地化（`content.db` 为唯一内容来源，服务端查询接口仅兜底）？ | 同意本地化（D1） |
| 2 | `content.db` 访问层用 SQLDelight（用户数据仍用 Room）？ | 同意（D2） |
| 3 | APK assets 内置首包 `content.db`（+8.5MB APK）？ | 同意（D3，保证游客离线可用） |
| 4 | 例句 TTS MVP 用系统 `TextToSpeech`，Piper 后置？ | 同意（D4） |
| 5 | M1 起引入 Hilt（PRD 原文写 M2 引入，需同步改 PRD）？ | 同意从 M1 起（D6） |
| 6 | 新增 `feature:profile` 模块承载「我的」？ | 同意（D9） |
| 7 | 游客进度登录时合并到账号（弹窗确认）？登出保留账号本地数据？ | 同意（D10/D11） |
| 8 | 是否需要向服务端提一个小变更（M5）：公开版 `GET /content/version`（免 JWT）供游客检查更新？ | 建议提，但非阻塞（游客可先用内置包） |
| 9 | 联调后端地址与设备测试方式：本地起 18080，你手机装 APK 手测？APK 通过工作区文件链接提供 | 同意请回复，M0 即按此准备构建脚本 |

---

## 11. 建议的第一步

确认 §10 后从 **M0** 开始：搭 Gradle 多模块 + Docker 构建链 + 本地 18080 联调后端，验证空工程 APK 可构建，然后进入 M1（登录/注册 + 导航壳）。每一步按 `AGENT.md` 收尾：Docker `assembleDebug` + 实测 + 更新 `docs/PRD.md` §8 + push 核对远端 commit。
