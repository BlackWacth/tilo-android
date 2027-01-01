# Tilo Android 开发总体规划（需求 + 计划 + 进度）

项目版本：0.3.0（唯一版本源：仓库根 `VERSION` 文件）
更新时间：2026-12-30
本文档是 tilo-android **唯一的需求、设计与规划主文档**（原 `docs/PRD.md` 已删除，历史见 git）。
服务端契约唯一依据：`tilo-server/docs/API.md`（Base URL：`https://tilo.sowhat.vip/api/v1`）与 `tilo-server/docs/ERROR_CODES.md`。

---

## 0. 一页速览

- **产品**：Tilo Android 客户端——以句子为中心的英语学习 App：每屏一句、每个词可点弹卡、跟读评测（读出来说出来）、FSRS 复习；**必须登录**，离线优先（本地缓存 + 可选全量数据包）。
- **当前状态**：项目版本 `0.4.0`；**M0 ✅ 完成（7/7）**；**M1 🔨 进行中（7/8）**：主题（Paper & Ink，来自 Penpot 设计稿）+ 强制登录守卫 + Hilt + Ktor 信封/刷新单飞 + 登录/注册页 + 我的页骨架已完成，构建 + 64 条单测 + lint 通过；待 M1-T8 真机验证（本机无设备）。下一步：真机验证后进入 M2。服务端 M1–M4 已上线 `https://tilo.sowhat.vip`。
- **模块**：`app` + `core/{model,data,design}` + `feature/{auth,flow,wordcard,readaloud,review,profile}`。

### 阶段进度总表

| 阶段 | 交付主题 | 状态 | 进度 | 当前任务 | 详细计划文档 |
|---|---|---|---|---|---|
| M0 | 构建与工程基建 | ✅ 完成（2026-12-31，v0.2.0） | 7/7 | — | [stages/M0.md](stages/M0.md) |
| M1 | 壳工程 + 强制登录 + 网络层 | 🔨 进行中 | 7/8 | M1-T8 真机验证 | [stages/M1.md](stages/M1.md) |
| M2 | 本地优先内容层 + 句子流 + 词卡 | ⬜ 未开始 | 0/10 | — | [stages/M2.md](stages/M2.md) |
| M3 | 跟读录音 + sherpa-onnx + 三色评测 | ⬜ 未开始 | 0/7 | — | [stages/M3.md](stages/M3.md) |
| M4 | FSRS 复习 + 学情云同步 | ⬜ 未开始 | 0/7 | — | [stages/M4.md](stages/M4.md) |
| M5 | 发布收尾与体验完善 | ⬜ 未开始 | 0/6 | — | [stages/M5.md](stages/M5.md) |

状态约定：⬜ 未开始 → 🔨 进行中 → ✅ 完成（✅ 写日期与版本/commit）。进度随每次任务同步更新（任务数 × 已完成数），当前任务写明正在做的任务编号，确保新会话可直接衔接。

---

## 1. 产品定义与范围

**Tilo**：反传统背单词的英语学习 App。不是「卡片 → 记单词」，而是「句子 → 理解语言」：

- 每屏一句话（中英对照），句子中**每个单词可点击**，弹出详细释义卡
- 核心动作是**读出来、说出来**：跟读 → 端侧评测 → 词级三色标记（对 / 漏 / 错）→ 分数
- 生词自动进入 FSRS 复习队列，复习也在句子语境中进行

### 1.1 关键产品规则（2026-12-30 确认）

| 规则 | 结论 |
|---|---|
| 账号 | **没有游客模式，必须登录**才能使用（登录用于鉴权 + 云同步；学习本身本地优先） |
| 内容获取 | **不是全部本地化**：查询本地缓存 → 不存在则请求 server → 成功缓存到本地；设置页可**一次性下载全部数据**（内容包 + 发音包） |
| 首个内容包 | **不内置进 APK**；由登录后在线按需缓存，或用户在设置页下载全量数据包 |
| 其他 | 离线优先（网络失败不阻断已缓存内容的学习）；跟读评测 100% 端侧、音频不上传；例句朗读端侧 TTS |

### 1.2 MVP 做 / 不做

| 做 | 不做 |
|---|---|
| 注册/登录/登出（无游客） | iOS / 桌面端 |
| 句子流 + 点词词卡（本地优先 + 服务端回源 + 缓存） | 社交 / 排行 |
| 跟读 + 转写对比三色标记 | 音素级 GOP（后续进阶） |
| 错误词 FSRS 复习 | 星图可视化 |
| 全量数据包/发音包下载与内容更新 | 应用内购买 |
| 多端进度云同步（rev 游标 + LWW） | 服务端打分 / 服务端 FSRS |

---

## 2. 技术选型

| 项 | 选择 | 说明 |
|---|---|---|
| 语言 | Kotlin 2.x（K2） | `core:model` 纯 Kotlin、JVM 可测 |
| UI | Jetpack Compose + Material 3 | 单 Activity、edge-to-edge |
| 架构 | MVI（ViewModel + UiState + StateFlow，自实现）+ 多模块 Gradle | 状态单向、可测 |
| 本地库 | **Room 统一**（内容缓存表 + 用户进度表在同一 App 数据库） | 放弃 SQLDelight（见 §4 D2） |
| 网络 | Ktor Client（OkHttp 引擎）+ kotlinx-serialization | HTTP 缓存/下载统一 |
| DI | **Hilt（M1 起）** | 原 PRD「M2 引入」作废 |
| ASR | sherpa-onnx（Android AAR） | 离线识别；模型与来源 M3 spike 定案 |
| TTS | **系统 `TextToSpeech`（MVP）**；Piper（sherpa-onnx）后置 | 例句朗读端侧生成；单词发音优先本地/网络 mp3 |
| 音频播放 | media3 ExoPlayer | 短音频播放/打断 |
| minSdk / targetSdk | minSdk 26（Android 8.0）；compileSdk 37.2（`compileSdk = 37` + `compileSdkMinor = 2`）/ targetSdk 37 | 需 AGP 9.5.x（max API 37）+ Gradle ≥9.6 |
| 构建 | **原生 Android 工具链（不用 Docker）**：JDK 21（另有 JDK 25 可验证）+ Android SDK（platform 37.2 / build-tools 37.0.0 / platform-tools）+ Gradle 9.9.4 + AGP 9.5.3（内置 Kotlin）+ compileSdk 37.2 / targetSdk 37，位于 `/vol1/1000/works/tools/android/` | `source /vol1/1000/works/tools/android/env.sh`；项目 `scripts/android-env.sh` / `scripts/android-build.sh`；缓存落 `/vol1` 不占根分区；JDK 17–25 均可构建（Gradle 9.9.4 支持 Java 25）；见 `docs/BUILD.md` |
| 版本 | 仓库根 `VERSION` 文件（SemVer） | 每次提交必须提升版本（规则见 `AGENT.md`） |
| 服务端地址 | 默认 `https://tilo.sowhat.vip/api/v1` | 设置页保留调试地址覆盖 |

---

## 3. 模块与包结构

```
tilo-android/
├── VERSION                      # 项目版本（唯一版本源）
├── build-logic/                 # 约定插件：tilo.android.library / tilo.android.app / tilo.pure.kotlin
├── gradle/libs.versions.toml    # 版本目录
├── app/                         # 壳：MainActivity、TiloApplication、导航、登录守卫、Hilt 装配
├── core/
│   ├── model/                   # 纯 Kotlin：DTO、领域模型、错误码、tokenizer、对齐算法、FSRS 接口
│   ├── data/                    # Room（内容缓存+用户进度）、Ktor、DataStore、内容仓库、导入器、音频、ASR、TTS、同步
│   └── design/                  # Material3 主题、通用组件（ScoreRing、TokenSpan 等）
├── feature/
│   ├── auth/                    # 登录 / 注册
│   ├── flow/                    # 句子流（课程列表 + 一句一屏）
│   ├── wordcard/                # 词卡 BottomSheet
│   ├── readaloud/               # 录音 + 评测 + 三色结果
│   ├── review/                  # FSRS 复习
│   └── profile/                 # 我的：账号、同步状态、内容包/音频包/模型管理、设置、关于
└── docs/                        # PLAN.md、SERVER_CHANGES.md、stages/M*.md、BUILD.md（M0 产出）
```

依赖方向：`feature → core/{model,data,design}`，**禁止反向**；`core:model` 不依赖 Android，只依赖 Kotlin 标准库 + `kotlinx-serialization` + `kotlinx-coroutines`。

### 3.1 core:model 包内容（`com.tilo.model.*`）

- `api/ApiEnvelope.kt`、`ApiErrorBody`、`ErrorCode`（10001–10006 / 20001–20005 / 30001–30003 / 40000+ / 50000）、`ApiException`
- `dto/*`：Auth / Content / Sync DTO（字段严格对齐 `tilo-server/docs/API.md`）
- `domain/*`：`Word`、`Sentence`、`Lesson`、`LookupResult`、`WordSource(LOCAL, SERVER, FALLBACK_DICT, NOT_FOUND)`
- `text/Tokenizer.kt`：token 切分与归一化（`normalizeToken`、`normalizeSentenceForFingerprint`、`normalizeForEval`）
- `progress/SentenceKey.kt`：`sha256(归一化 en)[:16]` 内容指纹
- `eval/Alignment.kt`：词级 DP 对齐 + 三色状态 + 分数（纯函数）
- `progress/ProgressPayload.kt`：`read_scores` JSON 结构约定、FSRS 状态模型

### 3.2 core:data 包内容（`com.tilo.data.*`）

`net/`（TiloApi、信封解包、TokenInterceptor、TokenRefresher、ApiException）、`store/`（TokenStore、SettingsStore）、`db/`（Room Database/Entity/DAO/迁移）、`content/`（ContentRepository、FullPackImporter、FallbackDictionary）、`audio/`（WordAudioPlayer、SentenceTts、PronPackManager）、`asr/`（Recorder、Vad、SherpaAsrEngine、ModelManager）、`review/`（FsrsScheduler、ReviewRepository）、`sync/`（SyncEngine、SyncWorker）、`di/`

### 3.3 落盘布局

```
filesDir/
├── audio/{uk,us}/{word_id}.mp3     # 单词发音（按需下载 / 发音包解压）
├── models/asr/**                   # sherpa-onnx 模型（M3）
├── models/tts/**                   # 预留（Piper）
└── databases/tilo.db               # Room：内容缓存 + 用户进度 + 同步状态（单库）
datastore/settings.preferences_pb   # 设置 + token（Keystore 加密）
cacheDir/recordings/                # 临时录音（评测完即删）
cacheDir/downloads/                 # 下载临时文件（*.tmp，校验后原子移动/导入）
```

---

## 4. 关键决策记录（2026-12-30 用户已确认）

| # | 决策 | 结论 | 说明 |
|---|---|---|---|
| D1 | 内容查询策略 | **本地优先 + 服务端回源 + 成功缓存** | 本地不存在 → 请求 server → 成功写本地缓存；设置页提供「一次性下载全部数据」 |
| D2 | 内容库访问层 | **Room 统一，放弃 SQLDelight** | 需求已变为「本地缓存 + 可导入全量包」，不再直读只读 content.db。SQLDelight 是 Kotlin 的 SQL 代码生成/ORM 库（类似 Room，但 KMP 友好、可直连外部 SQLite 文件）；这里不再需要它，统一 Room 更简单（原 PRD 本来就是 Room） |
| D3 | APK 内置内容包 | **不内置 `content.db`** | 登录后在线按需缓存；设置页可下载全量数据包（9MB）与发音包（120MB） |
| D4 | 例句 TTS | **MVP 用系统 `TextToSpeech`**，Piper 后置 | 零模型体积；引擎离线语音缺失时提示 |
| D5 | ASR 模型 | M3-T0 spike 后定（zipformer-en int8 / whisper tiny.en|base.en int8 候选） | 服务端不托管模型；下载后 sha256 校验，存 `filesDir/models/asr` |
| D6 | DI | **M1 起引入 Hilt** | |
| D7 | 账号 | **无游客，必须登录** | 启动登录守卫；离线时保持已登录会话（仅服务端明确返回 10004/10005/10006 才清 token 回登录） |
| D8 | 模块增补 | 新增 **`feature:profile`** | 「我的」：账号、同步状态、内容包/音频包/模型管理、设置、关于 |
| D9 | 服务端地址 | `https://tilo.sowhat.vip/api/v1`（server API.md 已新增） | 调试可覆盖，见设置页 |
| D10 | 公开 version 接口 | 向服务端提需求（已同意）登记在 `docs/SERVER_CHANGES.md` | 未实现前内容版本检查走 JWT 接口（已全部登录，不受影响） |
| D11 | 多账号/登出 | 进度按 `accountId` 隔离；登出保留本地账号数据，可显式清除；内容缓存全局共享 | 内容缓存与账号无关 |
| D12 | 文档体系 | 删除 `PRD.md`；`PLAN.md` 唯一主文档 + `docs/stages/M*.md` 每阶段详细计划（含 TODO list）；`SERVER_CHANGES.md` 登记服务端变更需求 | 规则写入 `AGENT.md` |
| D13 | 版本管理 | 项目初始即维护 `VERSION`；**每次提交必须提升版本**（PATCH 文档/修复、MINOR 阶段交付、MAJOR 重构） | 见 `AGENT.md` 与 §13 版本记录 |

---

## 5. 架构与数据流

```mermaid
flowchart TB
    subgraph app["app 壳"]
        NAV["Navigation + 登录守卫<br/>底部三栏：学习 / 复习 / 我的"]
    end
    subgraph feature["feature 层（Compose + ViewModel MVI）"]
        AUTH["feature:auth<br/>登录 / 注册"]
        FLOW["feature:flow<br/>句子流"]
        CARD["feature:wordcard<br/>词卡 BottomSheet"]
        READ["feature:readaloud<br/>录音 + 评测 + 三色"]
        REVIEW["feature:review<br/>FSRS 复习"]
        PROFILE["feature:profile<br/>我的 / 设置 / 数据管理"]
    end
    subgraph core["core 层"]
        MODEL["core:model<br/>纯 Kotlin DTO / 领域 / 算法"]
        DESIGN["core:design<br/>Material3 主题 / 组件"]
        DATA["core:data<br/>Room 本地库（内容缓存 + 进度）<br/>Ktor Client · DataStore · 下载 / 导入<br/>sherpa-onnx · 系统 TTS · 播放器"]
    end
    SRV["tilo-server<br/>https://tilo.sowhat.vip"]
    app --> feature --> core
    DATA --> MODEL
    DESIGN --> MODEL
    DATA <-->|"JWT 接口 + 公开静态资源"| SRV
```

核心数据流：

1. **所有接口需登录态**（`Authorization: Bearer <access_token>`，GET 也要带；详见 API.md §1.1/§1.3）；内容静态资源 `/audio/*`、`/content/db`、`/content/audio-pron.zip` 公开。
2. **内容读取 = 本地缓存优先**：Room 的 `cached_*` 表命中直接用；未命中 → 调对应 server 接口 → 成功写缓存；离线未命中给出明确提示（内置小词典兜底）。
3. **全量模式**（设置页一键下载）：拉 `/content/version` + `/content/manifest` → 下载 `/content/db`（sha256 校验）→ 事务导入 Room 内容表 → 版本记入 `content_meta`；发音包 zip 下载解压到 `filesDir/audio`。导入后全部内容本地离线可用。
4. **学习与同步**：本地 Room 是唯一真相源；`progress_item.dirty=1` 为待推队列；后台 SyncEngine 与 server 收敛。
5. **跟读/复习/发音/TTS 全在端侧**，音频不上传。

---

## 6. 数据层设计

### 6.1 Room 数据库（`tilo.db`，单库）

**内容缓存表（全局，不按账号隔离）**

```sql
CREATE TABLE cached_word (
  id            TEXT PRIMARY KEY,      -- lemma（words.id）
  w             TEXT NOT NULL,
  uk_ipa        TEXT NOT NULL DEFAULT '',
  us_ipa        TEXT NOT NULL DEFAULT '',
  senses_json   TEXT NOT NULL DEFAULT '[]',
  collocations_json TEXT NOT NULL DEFAULT '[]',
  family_json   TEXT NOT NULL DEFAULT '[]',
  tip           TEXT NOT NULL DEFAULT '',
  cefr          TEXT NOT NULL DEFAULT '',
  topic         TEXT NOT NULL DEFAULT '',
  detail_loaded INTEGER NOT NULL DEFAULT 0,   -- 是否已缓存 /words/{id} 详情（含 examples）
  examples_json TEXT NOT NULL DEFAULT '[]',   -- /words/{id} 的 examples
  fetched_at    INTEGER NOT NULL
);

CREATE TABLE cached_lemma (
  surface TEXT PRIMARY KEY,           -- 小写词形（lemma_index.surface）
  word_id TEXT NOT NULL
);

CREATE TABLE cached_sentence (
  id            INTEGER PRIMARY KEY,   -- 服务端 sentences.id（内容版本内有效）
  en            TEXT NOT NULL,
  zh            TEXT NOT NULL DEFAULT '',
  source_word_id TEXT NOT NULL DEFAULT '',
  cefr          TEXT NOT NULL DEFAULT '',
  topic         TEXT NOT NULL DEFAULT '',
  len_words     INTEGER NOT NULL DEFAULT 0,
  audio_ref     TEXT NOT NULL DEFAULT '',
  lesson_code   TEXT,                  -- 可空：来自 content.db 导入或按课接口
  lesson_order  INTEGER,
  fingerprint   TEXT NOT NULL,         -- sha256(归一 en)[:16] 同步键
  fetched_at    INTEGER NOT NULL
);

CREATE TABLE cached_lesson (
  code           TEXT PRIMARY KEY,
  title          TEXT NOT NULL DEFAULT '',
  cefr           TEXT NOT NULL DEFAULT '',
  topic          TEXT NOT NULL DEFAULT '',
  order_idx      INTEGER NOT NULL DEFAULT 0,
  sentence_count INTEGER NOT NULL DEFAULT 0,
  sentences_loaded INTEGER NOT NULL DEFAULT 0,  -- 按课句子是否已缓存
  fetched_at     INTEGER NOT NULL
);

CREATE TABLE content_meta (
  id            INTEGER PRIMARY KEY CHECK (id = 1),
  version       TEXT,                  -- 已导入全量包的 version（未导入为 NULL）
  db_sha256     TEXT,
  imported_at   INTEGER,
  mode          TEXT NOT NULL DEFAULT 'CACHE_ONLY'  -- CACHE_ONLY | FULL
);
```

**用户数据表（按 `account_id = users.id` 隔离）**

```sql
CREATE TABLE progress_item (
  account_id INTEGER NOT NULL,
  item_type  TEXT NOT NULL,           -- word | sentence
  item_id    TEXT NOT NULL,           -- word: lemma；sentence: 内容指纹
  fsrs_json  TEXT NOT NULL DEFAULT '{}',
  read_json  TEXT NOT NULL DEFAULT '{}',
  due_at     INTEGER,                 -- 卡片到期 epoch millis（索引）
  deleted    INTEGER NOT NULL DEFAULT 0,
  updated_at TEXT NOT NULL,           -- 客户端修改时刻 RFC3339 UTC
  rev        INTEGER NOT NULL DEFAULT 0,
  dirty      INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (account_id, item_type, item_id)
);
CREATE INDEX idx_progress_due ON progress_item(account_id, deleted, due_at);
CREATE INDEX idx_progress_dirty ON progress_item(account_id, dirty);

CREATE TABLE sync_state (
  account_id INTEGER PRIMARY KEY,
  cursor INTEGER NOT NULL DEFAULT 0,
  clock_offset_ms INTEGER NOT NULL DEFAULT 0,
  last_sync_at INTEGER
);

CREATE TABLE lesson_position (
  account_id INTEGER PRIMARY KEY,
  lesson_code TEXT NOT NULL,
  sentence_id INTEGER,
  updated_at INTEGER NOT NULL
);
```

### 6.2 全量数据包导入（`/content/db` → Room）

1. `GET /api/v1/content/version`（JWT）→ 与 `content_meta.version` 比较，相同则结束
2. 不同 → `GET /api/v1/content/manifest`（JWT，~2.7MB，校验 `db` 用）→ 下载 `/content/db` 到 `cacheDir/downloads/content.db.tmp`（Range 续传）→ 校验 sha256 + 字节数
3. 事务内导入：清空 `cached_word/cached_lemma/cached_sentence/cached_lesson` → `ATTACH DATABASE '<tmp>' AS src` → `INSERT INTO cached_word ... SELECT ... FROM src.words`（sentences 同步算 `fingerprint`、lesson_code 由 lessons JOIN 得到）→ 行数校验（与源库 `SELECT count(*)` 相等）→ `DETACH` → 写 `content_meta(mode=FULL, version, db_sha256)`；失败整体回滚，保留旧缓存
4. 发音包（可选）：`GET /content/audio-pron.zip` → 下载（Range 续传）→ 解压到 `filesDir/audio/`（**先核对 zip 内目录结构是 `audio/uk/...` 还是 `uk/...`**）→ 逐文件落盘
5. 全量包更新前检查可用空间（≥ 新增 + 20MB 余量）；Wi-Fi-only 默认开

### 6.3 本地三级查找 + 回源缓存

```kotlin
suspend fun lookup(rawToken: String): LookupResult {
    val norm = Tokenizer.normalizeToken(rawToken)          // 小写 + 去首尾标点（对齐服务端 normalizeInput）
    if (norm.isEmpty()) return NotFound
    local.wordById(norm)?.let { return Local(it) }                    // 1) 本地 words.id
    local.lemma(norm)?.let { id -> local.wordById(id)?.let { return Local(it) } } // 2) 本地 lemma
    try {                                                              // 3) 回源 server /lookup
        val r = api.lookup(rawToken)                                   // 200: {exact, word}
        local.cacheWord(r.word)
        if (!r.exact) local.cacheLemma(norm, r.word.id)
        return Server(r.word)
    } catch (e: ApiException) {
        if (e.code == 20002) builtinDict.lookup(norm)?.let { return Fallback(it) }
        return NotFound
    } catch (e: IOException) {                                         // 离线
        return builtinDict.lookup(norm)?.let { Fallback(it) } ?: OfflineMiss
    }
}
```

- 词卡打开时若 `detail_loaded=0` → 调 `GET /words/{id}` 缓存详情（含 examples）并置 1；离线时用已缓存字段 + 本地 `cached_sentence` 例句。
- 句子/课程：本地命中直接用；未命中 → `GET /lessons?cefr=...` / `GET /lessons/{code}/sentences`（或 `/sentences`）→ 写缓存。
- 内置兜底词典（`fallback_dict.json`，~300–500 高频缺词/虚词，自编释义）仅覆盖服务端词表缺口（如 go / work / while 返回 20002）。
- 缓存写入均带 `fetched_at`；「清除缓存」只清内容缓存表，不动 `progress_item`。

---

## 7. 网络层与 API 契约

### 7.1 请求规范（依 API.md §1.1 / §1.3）

- Base URL：`https://tilo.sowhat.vip/api/v1`；静态资源无 `/api/v1` 前缀：`https://tilo.sowhat.vip/content/db`、`/audio/{uk|us}/{word_id}.mp3`、`/content/audio-pron.zip`
- 需认证接口（含所有 GET）：`Authorization: Bearer <access_token>`（`Bearer` 后一个空格；token 只放请求头）
- POST 带 body：`Content-Type: application/json; charset=utf-8`
- 信封：成功 `{"ok":true,"data":...}`，失败 `{"ok":false,"error":{"code":...,"message":...,"details":...}}`；**业务分支只用 `code`**
- access 15min（`expires_in` 秒）、refresh 30 天一次一用轮转；收到 `10004/10005` 用 refresh 换新一对；刷新失败 `10004/10005/10006` → 清 token 回登录页

### 7.2 客户端调用映射

| 客户端场景 | 接口 | 认证 | 关键错误处理 |
|---|---|---|---|
| 注册 / 登录 | `POST /auth/register`、`/login` | 无 | 10001 占用、10002 用户名或密码错误、10003 details 逐字段 |
| 刷新 / 登出 | `POST /auth/refresh`、`/logout` | 无 | 10004/10005/10006 → 清 token 回登录；logout 幂等 |
| 点词回源 | `GET /lookup?text=` | JWT | 20002 → 内置词典兜底；成功写缓存 |
| 词条详情 | `GET /words/{id}` | JWT | 20001 → 未收录；成功缓存 examples |
| 句子列表/课程 | `GET /sentences`、`/lessons`、`/lessons/{code}/sentences` | JWT | 20003 参数问题属客户端 bug；20005 课程不存在 |
| 内容版本/清单 | `GET /content/version`、`/content/manifest` | JWT | 20004 → 服务端内容未就绪提示 |
| 内容包/发音包 | `GET /content/db`、`/content/audio-pron.zip` | 无 | 校验 sha256；Range 续传 |
| 单词语音 | `GET /audio/{uk|us}/{word_id}.mp3` | 无 | 20005 → 本地 TTS 兜底读单词 |
| 进度同步 | `POST/GET /sync/progress` | JWT | 30001 记录并丢弃该条 dirty（防死循环）；30003 拆分 ≤200；30002 不应出现 |
| 连通性 | `GET /healthz` | 无 | 设置页「测试连接」 |

### 7.3 网络层要点

- Ktor Client + OkHttp 引擎 + `Json { ignoreUnknownKeys = true; explicitNulls = false }`；connect 10s / socket 30s（下载单独放宽，支持 Range）。
- 统一 `safeCall` 解包信封：`ok=false` 或非 2xx 的 JSON 错误体都解析为 `ApiException(code, message, details)`。
- **刷新单飞**：拦截器遇 `10004/10005` → `Mutex` 单次 `/auth/refresh` → 保存新 token 对 → 重放原请求一次；并发请求共享结果。
- **离线会话**：网络不可达时不清 token、不登出；学习继续；恢复联网后自动刷新/同步。
- **时钟校准**：push 响应里的 `server_time` 计算 `clock_offset_ms` 存 `sync_state`；推送 `updated_at = now + offset`，避免超前 >5min 被判 `30001`。

---

## 8. 关键流程详细设计

### 8.1 启动与登录（无游客）

```mermaid
flowchart TD
    A["Application 启动"] --> B{"已保存 token？"}
    B -->|否| L["登录 / 注册页"]
    B -->|是| C{"access 未过期？"}
    C -->|是| M["主界面：学习 / 复习 / 我的"]
    C -->|否| D{"在线？"}
    D -->|否| M
    D -->|是| E["静默刷新 /auth/refresh"]
    E -->|成功| M
    E -->|失败 10004/10005/10006| F["清 token"] --> L
    L -->|登录/注册成功| M
```

- 登录后立即后台执行：内容版本检查（`content_meta` 为 FULL 时）、进度同步、到期角标刷新。
- 登出：调 `/auth/logout`（失败也继续）→ 清 token → 回登录页；内容缓存保留；该账号进度保留（设置页可清除本账号数据）。
- 多账号：进度与 `sync_state`/`lesson_position` 以 `account_id` 隔离；内容缓存共享。

### 8.2 学习主流程（句子流 + 点词 + 词卡 + 发音）

- 学习页：CEFR 选择（默认 a1，存 DataStore）→ 课程列表（本地缓存优先 → 回源 `/lessons` → 缓存）→ 进入课程（本地句子 → 回源 `/lessons/{code}/sentences` → 缓存）→ 一句一屏（英文大字，token 可点；中文小字；课内进度；上一句/下一句；完成本课→下一课）。
- 点词：`lookup()` 本地/回源/兜底（§6.3）；词卡 `ModalBottomSheet`：词条、uk/us 音标、发音按钮、义项（pos/zh/en）、搭配、词族、tip、CEFR/Topic 标签、例句（`cached_word.examples_json`，离线不足时用本地 `cached_sentence`）、「加入复习」。
- 发音：`filesDir/audio/{accent}/{word_id}.mp3` 命中 → 播放；否则在线下载并落盘后播放；失败（离线/20005）→ 系统 TTS 读单词。
- 例句朗读：系统 TTS（en-US/en-GB，语速可调；无离线语音时提示安装）。
- 课程位置（`lesson_position`）本地记录，离线可用。

### 8.3 跟读评测（M3）

```mermaid
flowchart LR
    REC["AudioRecord 16k mono PCM16"] --> VAD["能量 VAD：静音自动停 + 最长 15s"]
    VAD --> WAV["写 tmp.wav 到 cacheDir/recordings"]
    WAV --> ASR["sherpa-onnx OfflineRecognizer"]
    ASR --> NORM["normalizeForEval：小写 / 去标点 / 缩略词归一"]
    TARGET["目标句 tokens"] --> NORM2["同样归一"]
    NORM --> DP["词级 Levenshtein DP + 回溯"]
    NORM2 --> DP
    DP --> R["每词：绿 = MATCH / 黄 = MISSING / 红 = WRONG<br/>extra = 多读词"]
    R --> SCORE["score = match / targetTokens × 100"]
    SCORE --> SAVE["写 sentence 进度 + read_scores<br/>错词入 FSRS 队列"]
    WAV -.->|评测完即删| DEL["删除临时音频"]
```

- 归一化规则写死在 `core:model` 并配单测向量：小写、去首尾标点、`n't→not`、`'re→are`、`'s→is`、数字→英文词映射；ASR 输出同样归一。
- DP：匹配 0 / 替换 1 / 插入 1 / 删除 1；回溯得每词状态（对齐=绿、漏=黄、替换=红）；多余识别词计 `extra` 不单独标色；分数 `match/targetCount*100`。
- 错词（非绿）经 `lookup()` 得 lemma 后可入 FSRS 候选；临时录音评测完即删，不上传。
- 权限：`RECORD_AUDIO`，拒绝则说明并引导系统设置；模型缺失明确引导去设置页下载。
- M3-T0 先 spike：sherpa-onnx AAR 依赖来源/ABI（arm64-v8a 起步）/minSdk 兼容 + 候选模型实测（转写准确率、10 词句延迟 <2s、内存、体积），结论写回 `stages/M3.md`。

### 8.4 FSRS 复习（M4）

- 调度：M4-T0 评估开源实现（`open-spaced-repetition/FSRS-Kotlin`、`FsrsKt`、`bee-fsrs` 或自实现），输出 `FsrsScheduler` 接口 + 确定性单测；`fsrs_state` 序列化 ≤4KB。
- 卡片来源：跟读错词自动建卡（state=New）+ 词卡手动「加入复习」。
- 复习页：取含该词的例句（`cached_sentence WHERE source_word_id=? ORDER BY ABS(len_words-8), id LIMIT 1`），目标词高亮 → 「显示答案」→ 释义 + 发音 → 自评 重来/困难/良好/简单 → 写 FSRS + `progress_item(dirty=1)` → 下一张；会话结束总结；底部导航到期角标。
- `due_at` 与 `fsrs_state.due` 同步维护；复习队列 `due_at <= now` 按 `due_at ASC`，会话上限默认 20。

### 8.5 同步客户端算法（M4）

```
sync(accountId):
  repeat (最多 3 轮):
    1) pull：循环 GET /sync/progress?since=cursor&limit=200 直到 has_more=false
       - 每页在一个事务内应用 + 推进 cursor
       - applyRemote：本地无 → 插入；本地 dirty 且 local.updatedAt > remote → 保留本地；
         否则覆盖本地（fsrs/read/deleted/updated_at/rev，dirty=0）；deleted=true 标记本地 deleted=1
    2) push：取 dirty=1 最多 200 条 → POST /sync/progress
       - 用响应 server_time 校准 clock_offset_ms
       - applied：本地 updated_at 未再变 → dirty=0, rev=r.rev；已变 → 保持 dirty
       - stale：用服务端 item 覆盖本地（dirty=0），提示「已用云端进度覆盖」
    3) 本轮无推送且无拉取 → 结束
```

- 触发：登录后、App 回前台（节流 ≥1min）、学习动作后 debounce 10s、网络恢复、手动、WorkManager 周期 ≥15min。
- 错误：网络异常保留 dirty 并退避；401 走刷新/登出；30001 丢弃该条 dirty；30003 拆批。
- 条目键：`word` = lemma；`sentence` = `sha256(归一化 en)[:16]`（绝不用自增 id）；`updated_at` 秒级 UTC。

### 8.6 设置页数据管理（feature:profile）

- 数据模式显示：`CACHE_ONLY`（在线按需缓存）/ `FULL`（已下载全量内容包 + 版本号 + 导入时间 + 占用空间）
- 「一键下载全部数据」：内容包（9MB）+ 可选发音包（120MB）；进度条/可取消/Range 续传；Wi-Fi-only 默认开
- 「检查更新」：`/content/version` → 变化则拉 manifest → 更新 db + 音频差量
- 「清除内容缓存」：清 `cached_*` 表 + 音频缓存（不动学习进度）；「清除本账号数据」：清该账号 `progress_item` 等
- 其它：口音默认（uk/us）、TTS 语速、服务器地址（调试）、关于（CC BY 4.0 署名）

---

## 9. 阶段计划与详细进度

> 每个阶段的详细设计、任务 TODO list、验收标准与**会话进度记录**见 `docs/stages/Mx.md`。每次工作结束必须同步更新：阶段文档 TODO 勾选 + 会话记录 + 本表进度。

| 阶段 | 目标交付 | 状态 | 进度 | 当前任务 | 验收要点 | 详细计划 |
|---|---|---|---|---|---|---|
| M0 | Gradle 多模块 + 原生 Android 工具链（无 Docker） + 版本基础设施 + 联调地址确认 | ✅ | 7/7 | — | `:app:assembleDebug` 成功产出 APK（11.1MB, v0.2.0/200），test/lint 通过 | [M0.md](stages/M0.md) |
| M1 | 主题/导航/登录守卫 + Hilt + Ktor/信封/刷新 + 登录注册 + 我的页骨架 | 🔨 | 7/8 | M1-T8 真机验证 | 真机对现网注册登录、重启保持登录、错误提示正确；单测绿 | [M1.md](stages/M1.md) |
| M2 | Room 内容缓存层 + 本地优先回源 + 全量导入 + 句子流 + 词卡 + 发音/TTS + 设置数据管理 | ⬜ | 0/10 | — | 在线按需与全量离线两条路径都能完整学 1 课并点词发音 | [M2.md](stages/M2.md) |
| M3 | 录音/VAD + sherpa-onnx ASR + 对齐三色 + 结果落库 | ⬜ | 0/7 | — | 真机 5 句：绿/黄/红准确、分数合理、延迟可接受、模型管理可用 | [M3.md](stages/M3.md) |
| M4 | FSRS 调度 + 复习队列 + SyncEngine + 多账号/登出联动 | ⬜ | 0/7 | — | 双端收敛（pull/push/LWW/tombstone）、离线队列持久化、单测绿 | [M4.md](stages/M4.md) |
| M5 | 关于/合规、设置完善、引导、发布构建、性能 | ⬜ | 0/6 | — | release 包可安装、署名合规、设置项齐全 | [M5.md](stages/M5.md) |

**进度更新规则**：状态只在真实验收后改 ✅（附日期 + 版本/commit）；任务完成即勾选并更新进度计数；中断时在阶段文档记录「已完成 / 未完成 / 下一步」。

---

## 10. 测试与验收策略

| 层级 | 范围 | 方式 |
|---|---|---|
| 纯逻辑单测（JVM） | tokenizer、归一化/指纹、查找决策、对齐算法、分数、FSRS 封装、同步冲突规则 | JUnit / kotlin.test（`core:model` 无 Android 依赖） |
| 网络单测 | 信封解包、错误码映射、刷新单飞、push 批次、pull 分页 | Ktor `MockEngine` |
| 数据层单测 | Room DAO、内容仓库回源/缓存、全量导入、冲突应用 | Robolectric + Room inMemory / 临时文件 |
| 构建验证 | 每次改动：`:app:assembleDebug` + 单测 + lint（原生工具链，不用 Docker） | `scripts/android-build.sh`（M0 产出） |
| 端到端联调 | 现网 `https://tilo.sowhat.vip`（服务端已云端部署，不再本地起 18080 容器） | 手测清单 + 模拟第二端 |
| 真机手测 | 麦克风/ASR/TTS/权限/UI/下载导入 | 真机装 APK；结果记入阶段文档会话记录 |

- 无 Android 模拟器：算法与数据层靠 JVM 单测，设备相关靠真机手测。
- 联调账号：新注册专用账号（如 `android_dev01`），避免旧测试数据干扰 rev 断言。
- 每阶段 DoD 见对应阶段文档；验收通过才把状态改 ✅。

---

## 11. 风险与对策

| 风险 | 影响 | 对策 |
|---|---|---|
| sherpa-onnx AAR 来源/版本不稳（官方不在 Maven Central 原生包） | M3 阻塞 | M3-T0 spike；备选 GitHub release 下载 AAR 放 `libs/` 本地依赖或社区包装；再备选换引擎 |
| ASR 模型体积/准确率/延迟不达标 | 跟读体验差 | 候选多模型可切换；限制 15s；下载清晰引导；实测数据决定 |
| 系统 TTS 无离线英文语音 | 例句朗读不可用 | 启动/使用时检测，提示安装；预留 Piper |
| 全量导入与并发读取竞争 | 数据不一致 | 导入在事务内完成并校验行数；失败回滚保留旧缓存；`content_meta` 最后更新 |
| 120MB 音频包下载中断/空间不足 | 更新失败 | 逐文件原子落盘、Range 续传、空间预检、Wi-Fi-only、可取消 |
| 缓存与回源一致性问题（如词表更新） | 展示旧数据 | 全量导入时整体替换缓存表；`fetched_at` 记录；提供「清除缓存」 |
| 构建缓存/工具链占用系统盘（迁移前根分区仅剩 ~4.6GB） | 构建/系统异常 | 工具链、SDK、Gradle 缓存全落 `/vol1/1000/works/tools/android/`（/vol1 剩 255G），不占 `/` 根分区 |
| 同步时钟偏差导致 30001 | 无法推送 | `server_time` 校准并持久化；错误记录；服务端 5min 阈值留余 |
| 离线 token 过期 | 被强制登出无法学习 | 离线不主动登出；仅服务端明确拒绝时才清 token |
| 数据源缺口（go/work/while 等 20002） | 点词无词卡 | 内置兜底词典 + 「未收录」提示 |

---

## 12. 文档体系与维护规则（详见 `AGENT.md`）

| 文档 | 职责 |
|---|---|
| `AGENT.md` | 项目指南 + 硬性规则（文档、版本、TODO、服务端变更请求、契约、收尾） |
| `docs/PLAN.md`（本文档） | 唯一需求 + 规划 + 阶段总进度 + 版本记录 |
| `docs/stages/M0.md` … `M5.md` | 每阶段详细设计 + **TODO list** + 验收 + 会话进度记录（中断续做靠它） |
| `docs/SERVER_CHANGES.md` | 需要服务端调整/新增功能时的请求登记（固定 5 段格式） |
| `docs/BUILD.md`（M0 产出） | 原生 Android 工具链（JDK/SDK/Gradle）、构建命令、缓存路径、APK 产物、联调地址与账号说明 |
| `tilo-server/docs/API.md`、`ERROR_CODES.md` | 对接契约唯一依据（不在本仓维护） |

- 不再单独维护 `PRD.md`；需求/计划变更直接改 PLAN 与对应阶段文档。
- 版本：`VERSION` 文件为唯一来源；**每次提交都要提升版本**并在 §13 版本记录追加一行（PATCH=文档/修复，MINOR=阶段交付，MAJOR=重构）；Gradle 接入后 `versionName` 直接读 `VERSION`。

---

## 13. 版本记录

| 版本 | 日期 | 说明 |
|---|---|---|
| 0.1.0 | 2026-12-30 | 项目初始：合并原 PRD 进 PLAN；建立阶段计划（M0–M5）+ 项目规则；确认 D1–D13 决策 |
| 0.1.1 | 2026-12-30 | 构建方式改为原生 Android 工具链（去 Docker）：部署 JDK 21 / Android SDK 36 / build-tools 36.1 / Gradle 8.14.9 到 `/vol1/1000/works/tools/android/`，新增 `env.sh`、项目 `scripts/android-env.sh`/`scripts/android-build.sh`、`docs/BUILD.md`；M0-T5 完成 |
| 0.1.2 | 2026-12-30 | 把工具链 env 接入 Hunter 用户 shell（`~/.zshrc`/`~/.bashrc`/`~/.profile` 自动 source `env.sh`），新 shell 直接可用 java/gradle/adb；同步更新 BUILD.md/AGENT/M0 记录 |
| 0.2.0 | 2026-12-31 | **M0 完成（MINOR）**：10 模块 Gradle 骨架 + build-logic 约定插件（tilo.android.app / tilo.android.library / tilo.pure.kotlin / tilo.compose）+ 版本目录（AGP 8.13.2 / Kotlin 2.5.0 / Compose BOM 2025.12.00 等）+ VERSION 接入；`:app:assembleDebug` 成功（APK 11,090,367B，sha256 f95194e5…，versionName 0.2.0/200），`:core:model:test` 通过，`lint` 通过；BUILD.md 补全 |
| 0.2.1 | 2026-12-31 | 与服务端 agent 的协调协议落地：`docs/SERVER_CHANGES.md` 定稿交接流程与状态（新增 ⏸ 待用户裁决）；`AGENT.md` 规则 4 补「登记后 message_agent 通知 tilo-server」；新增 `AGENTS.md`（软链 `AGENT.md`，Hermes 进入仓库自动加载项目规则）；server 侧台账为 `tilo-server/docs/ANDROID_TASKS.md`（只读） |
| 0.3.0 | 2026-12-31 | **构建链升级（支持 Java 25）**：Gradle 9.9.4 + AGP 9.5.3 + AGP 9 新 DSL/内置 Kotlin（移除 `org.jetbrains.kotlin.android`，buildscript 强制 KGP 2.5.0）；compileSdk 37.2（`compileSdkMinor=2`）/targetSdk 37/build-tools 37.0.0；AndroidX 升级到最新（Compose BOM 2026.12.00 / material3 1.5.0 / core-ktx 1.20.0 / activity 1.13.1 / lifecycle 2.11.1 / Hilt 2.61 / Room 2.8.5 / DataStore 1.3.0 / media3 1.11.2）；JDK 21 与 JDK 25 构建均成功（APK 13,065,058B，sha256 24f9ebd5…，versionName 0.3.0/300）；test/lint 通过 |
| 0.4.0 | 2027-01-01 | **M1 实现（MINOR，7/8）**：core:design 主题（Paper & Ink 色板/字阶/圆角/间距 + 通用组件）；core:model 信封/错误码/ErrorCode/Auth DTO/AuthRules；core:data Ktor TiloApi + safeCall + MockEngine 单测；SessionManager + TokenStore（DataStore + Keystore AES-GCM）+ 刷新单飞 + 离线会话规则；Hilt 装配（KSP 2.3.16 + Hilt 2.61，Kotlin 2.5 metadata 下探 2.4.0）；TiloApp 登录守卫 + 底部三栏占位；feature:auth 登录/注册页 + feature:profile 我的页骨架；`assembleDebug` 成功（APK 17,179,303B，v0.4.0/400），64 条单测全绿，lint 通过。待真机验证 M1-T8 |

---

## 14. 下一步

1. 真机验证 **M1-T8**（注册→自动登录→杀进程重启保持登录→登出→登录；错误提示；离线进主界面），通过后 M1 标 ✅。
2. 进入 **M2**（本地优先内容层 + 句子流 + 词卡），详见 `docs/stages/M2.md`。
3. 服务端变更请求见 `docs/SERVER_CHANGES.md`（公开 version 接口，不阻塞 M0–M1）。
