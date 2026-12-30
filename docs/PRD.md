# Tilo Android — 客户端 PRD

版本：v0.1（草案）  
日期：2026-12-29  

> **当前进度**：M1–M4 均 ⬜ 未开始（仅有目录骨架与 PRD）—— 详细状态见 §8 里程碑表（每次任务结束更新）。

## 1. 产品定义

**Tilo**：反传统背单词的英语学习 App。不是「卡片 → 记单词」，而是「句子 → 理解语言」：

- 每屏一句话（中英对照），句子中**每个单词可点击**，弹出详细释义卡
- 核心动作是**读出来、说出来**：跟读 → 端侧评测 → 词级三色标记（对 / 漏 / 错）→ 分数
- 生词自动进入 FSRS 复习队列，复习也在句子语境中进行

## 2. 技术选型

| 项 | 选择 | 理由 |
|---|---|---|
| 语言 | Kotlin 2.x | 预留 KMP 空间（core 层纯 Kotlin） |
| UI | Jetpack Compose + Material 3 | 单 Activity、声明式 |
| 架构 | MVI（molecule/自实现）+ 模块化 Gradle | 可测、状态单向流 |
| 本地库 | Room | 离线优先 |
| 网络 | Ktor Client（或 Retrofit）+ Kotlinx Serialization | 与 content 包下载统一 |
| ASR/评测 | sherpa-onnx（Android AAR） | 离线、官方 Kotlin API、一个引擎覆盖 ASR + forced alignment |
| TTS | 单词发音用服务端预生成 uk/us 录音；**句子朗读端侧 TTS**（sherpa-onnx，服务端无例句音频） | 单词质量优先；句子可调语速配合跟读评测 |
| DI | 手动或 Hilt（M2 引入） | 起步从简 |
| minSdk | 26 (Android 8.0) | 覆盖主流 |

## 3. 架构

```mermaid
flowchart TB
    subgraph ui[UI 层（Compose）]
        FLOW[句子流 Screen\n一句一屏 点词下划线]
        CARD[词卡 BottomSheet]
        READ[跟读 Screen\n录音 + 三色标记 + 分数]
        REVIEW[复习 Screen]
        AUTH[登录/注册 Screen]
    end

    subgraph domain[Domain 层（纯 Kotlin，KMP-ready）]
        TOKEN[tokenize + lemma 归一]
        EVAL[评测：转写对比 / 编辑距离]
        FSRS[FSRS 调度（本地）]
        REPO[Repository 接口]
    end

    subgraph data[Data 层]
        ROOM[(Room\nsentences/words/progress)]
        NET[Ktor Client → tilo-server]
        PKGMGR[内容包管理\n下载/校验/差量更新]
        SHERPA[sherpa-onnx\nWhisper/Zipformer ASR]
        AUDIO[音频播放\nExoPlayer]
    end

    UI --> domain
    REPO --> ROOM
    REPO --> NET
    REPO --> PKGMGR
    EVAL --> SHERPA
    CARD --> AUDIO
    domain --> data
```

## 4. 核心流程

### 4.1 句子学习主流程

```mermaid
flowchart LR
    A[今日队列\n新句 + 到期复习] --> B[展示句子\n英文大字 + 中文小字]
    B --> C{点击单词}
    C -->|token| D[小写归一 + lemma_index 查询]
    D -->|命中| E[词卡：义项/音标/发音按钮/例句/搭配]
    D -->|虚词未命中| F[内置小词典兜底]
    D -->|未命中| G[提示 + 可跳转搜索]
    B --> H[按钮：跟读]
    H --> I[录音 → sherpa-onnx 转写]
    I --> J[词级对齐（编辑距离）\n绿=对 黄=漏 红=错]
    J --> K[分数 + 错误词入 FSRS 队列]
    K --> L[下一句]
```

### 4.2 首启与内容包

```mermaid
sequenceDiagram
    participant App as App
    participant S as tilo-server

    App->>App: 冷启动
    alt 无内容包
        App->>S: GET /api/v1/content/version（Bearer）
        S-->>App: {version, generated_at, audio:{files,bytes}, packs}
        App->>S: GET /content/db（无鉴权，Wi-Fi 提示，~9MB）
        S-->>App: content.db（words/sentences/lemma_index/lessons）
        App->>App: 校验 manifest db.sha256 → 导入 Room（或直接读只读库）
        opt 需完全离线发音
            App->>S: GET /content/audio-pron.zip（无鉴权，~120MB）
        end
    else 已有包
        App->>S: GET /api/v1/content/version（Bearer）
        S-->>App: version 相同 → 零下载
        Note over App,S: 版本变化 → GET /api/v1/content/manifest 按 sha256 只补缺失文件
    end
    App->>App: 进入今日队列（内容与课程全离线可用）
```

### 4.3 跟读评测（MVP = 转写对比，进阶 = GOP 音素打分）

```mermaid
flowchart LR
    MIC[麦克风 16kHz mono] --> VAD[能量/静音检测]
    VAD --> ASR[sherpa-onnx\nWhisper/Zipformer 转写]
    TARGET[目标句子] --> ALIGN
    ASR --> ALIGN[词级对齐\n编辑距离 + 小写/标点归一]
    ALIGN --> R1[绿：词对]
    ALIGN --> R2[黄：漏读]
    ALIGN --> R3[红：读错]
    R1 & R2 & R3 --> SCORE[完成度 % + 错误词列表]
    SCORE --> FSRS[错误词 → 复习队列]
    SCORE -.M2+.-> GOP[音素级 GOP 打分\n强制对齐 + 音素分类器]
```

评测 100% 端侧，音频不上传；服务端只收最终分数与错误词统计。

### 4.4 认证与同步

- 登录字段只有 `username`（`^[A-Za-z0-9_]{3,32}$`）+ `password`（8–16），**无 email 字段**（契约以 tilo-server `docs/API.md` §2 为准）
- 游客模式：可离线学习已导入的内容，进度存本地；内容更新检查（`/content/version`、`/content/manifest`）与进度同步需要登录（JWT）
- 登录后：本地 Room 为准，后台双向同步——服务端按条 LWW（比较客户端 `updated_at`，超前 >5min 被拒 `30001`）+ 每用户单调 `rev` 游标增量拉取 + tombstone 删除；详见 API.md §5（`POST/GET /api/v1/sync/progress`）
- 注册/登录/refresh token 流程见 tilo-server PRD §4 与 API.md §2

## 5. 模块划分

```
tilo-android/
├── app/                    # 壳工程 + 导航 + 主题入口
├── core/
│   ├── model/              # DTO + 领域模型（纯 Kotlin，KMP-ready）
│   ├── data/               # Room / Ktor Client / 内容包管理 / 数据仓实现
│   └── design/             # Material3 主题、通用组件（词卡 chip、评分环）
├── feature/
│   ├── flow/               # 句子流主界面
│   ├── wordcard/           # 点词弹卡
│   ├── readaloud/          # 录音 + 评测 + 结果展示
│   ├── review/             # FSRS 复习队列
│   └── auth/               # 登录/注册
└── docs/PRD.md
```

依赖方向：`feature → core/{model,data,design}`，禁止反向；`core/model` 不依赖 Android。

## 6. 关键实现要点

- **点词**：`AnnotatedString` + 空格/标点切 token + `detectTapGestures` 按字符偏移定位；token → 小写 → lemma_index → words，三级兜底
- **离线优先**：句子/词条/音频全在本地；网络仅在内容包更新与进度同步使用
- **sherpa-onnx 模型文件**：走内容包同一下载通道（首启 Wi-Fi 提示下载，~80MB Whisper small 量级起步）
- **音频**：单词发音 `GET /audio/{uk,us}/{word_id}.mp3`（immutable 缓存，按需拉取或设置页整包 `audio-pron.zip`）；例句无音频、端侧 TTS 生成；跟读录音本地 wav 另存
- **FSRS**：本地调度用 [fsrs-kotlin] 或移植 ts-fsrs 参数；服务端只存状态快照（`word`/`sentence` 两类条目，按条 LWW 同步，见 API.md §5）

## 7. MVP 范围

| 做 | 不做 |
|---|---|
| 注册/登录 + 游客模式 | iOS / 桌面端 |
| 句子流 + 点词词卡 | 社交 / 排行 |
| 跟读 + 转写对比三色标记 | 音素级 GOP（M2+） |
| 错误词 FSRS 复习 | 星图可视化 |
| 内容包下载与更新 | 应用内购买 |

## 8. 里程碑

| 阶段 | 交付 | 状态 |
|---|---|---|
| M1 | 工程骨架可构建 + 底部导航 + 登录页 UI | ⬜ 未开始（服务端 M1 已完成，auth 接口契约见 tilo-server/docs/API.md） |
| M2 | 内容包下载 + 句子流 + 点词词卡（用样例包） | ⬜ 未开始 |
| M3 | 跟读录音 + sherpa-onnx 转写 + 三色标记 | ⬜ 未开始 |
| M4 | FSRS 复习队列 + 进度云同步 | ⬜ 未开始 |

状态约定：⬜ 未开始 → 🔨 进行中 → ✅ 完成（写明完成日期与关键产出/commit；状态只在任务真正验收后改 ✅）。
