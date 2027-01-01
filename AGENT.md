# AGENT.md — Tilo Android 项目指南（供 AI Agent 快速上手）

改动任何代码/文档前先读完本文档；需求、架构、阶段进度看 `docs/PLAN.md`；当前阶段细节看 `docs/stages/M*.md`。

## 项目一句话

Tilo Android 客户端：句子流英语学习 App——每屏一句、每个词可点弹卡、跟读评测（读出来说出来）、FSRS 复习。Kotlin + Jetpack Compose + Material3，**必须登录**，本地缓存优先（可选全量数据包），离线可用。

## 当前状态

- 项目版本：`0.4.0`（仓库根 `VERSION` 文件，唯一版本源）
- **M0 ✅ 完成（7/7）**；**M1 🔨 进行中（7/8）**：core:design 主题（Penpot「Paper & Ink」）、core:model 信封/DTO/校验、core:data Ktor + SessionManager/刷新单飞/Keystore TokenStore、Hilt、TiloApp 登录守卫、feature:auth 登录/注册、feature:profile 我的页骨架已完成；`assembleDebug`/64 条单测/lint 通过；**待 M1-T8 真机验证**，之后进入 M2。构建链 **AGP 9.5.3 / Gradle 9.9.4 / Kotlin 2.5.0（内置）/ compileSdk 37.2 / targetSdk 37**、JDK 17–25 可构建。阶段总表/进度见 `docs/PLAN.md` §0/§9
- 服务端 M1–M4 已上线：Base URL `https://tilo.sowhat.vip/api/v1`；契约见 `tilo-server/docs/API.md`、`tilo-server/docs/ERROR_CODES.md`

## 文档地图

| 文档 | 内容 |
|---|---|
| `docs/PLAN.md` | **唯一主文档**：需求、技术选型、架构、决策记录、数据/网络/流程设计、阶段总进度表、版本记录 |
| `docs/stages/M0.md` … `M5.md` | 每阶段详细设计 + **TODO list** + 验收标准 + 会话进度记录（中断续做依据） |
| `docs/SERVER_CHANGES.md` | 需要服务端调整/新增功能时的请求登记（固定格式，见规则 4） |
| `docs/BUILD.md` | 原生 Android 工具链（JDK/SDK/Gradle）、构建命令、缓存路径、APK 产物、联调地址/账号说明（M0 产出） |
| `AGENT.md`（本文） | 项目指南 + 硬性规则 |

> `docs/PRD.md` 已废弃删除，不再维护；需求与计划全部合并进 `docs/PLAN.md`。

## 硬性规则

1. **文档唯一性**：需求和计划只维护 `docs/PLAN.md` + `docs/stages/M*.md`；不新建/恢复 PRD 或其它平行需求文档。文档与代码同任务更新。
2. **阶段 TODO list（断点续做）**：每个阶段详细设计文档必须包含「带编号 checkbox 的 TODO list + 当前进度（已完成/总数）+ 验收标准 + 会话进度记录（每次工作结束追加：日期/版本、已完成、未完成/阻塞、下一步）」。**每次开始工作**：先读 PLAN 阶段总表 → 对应阶段文档的 TODO 与会话记录；**每次结束工作**：勾选完成任务、追加会话记录、更新 PLAN 阶段进度表（状态/进度计数/当前任务）与阶段文档头部进度。目的：任何中断后新开会话可无缝衔接。
3. **版本规则（从项目初始即执行）**：根目录 `VERSION` 为唯一版本源（SemVer）；**每次修改并提交都必须提升版本**（文档/修复 → PATCH，阶段交付 → MINOR，不兼容重构 → MAJOR），并在 `docs/PLAN.md` §13 版本记录追加一行（版本/日期/说明）；Gradle 接入后 `versionName` 直接读 `VERSION`；提交前检查 `VERSION` 相对上次已递增。
4. **服务端变更/新增功能请求**：凡需要 `tilo-server` 调整或新增功能，必须在 `docs/SERVER_CHANGES.md` 登记（一条请求一个章节，编号 SC-xxx，状态标记 🔵/🟡/⏸/✅/❌），正文固定 5 段顺序：
   ```
   <当前 android 项目版本>
   <日期>
   <调整、新增原因>
   <期望达到什么效果>
   <举例说明效果>
   ```
   未登记的变更不得直接依赖；服务端上线后回填状态与日期。
   **登记完立刻通知服务端**：提交推送后用 `message_agent(target="tilo-server")` 发一条指针消息（SC 编号 + 一句话 + 文件路径，不复述正文）；之后按 server 的回信更新状态（🔵→🟡→✅，被裁决时 ⏸），收到「已上线」通知后做客户端开发/联调并在该条 SC 回填联调结果。server 侧台账是 `tilo-server/docs/ANDROID_TASKS.md`（只读，不写）。
5. **方案先行**：架构/选型变更先给「编号决策表 + 推荐方案 + 理由」让用户逐条确认，未确认前不写实现代码（用户偏好「先讨论不落实」）。
6. **契约唯一依据**：`tilo-server/docs/API.md`（请求规范/信封/接口）与 `ERROR_CODES.md`；与其它文档冲突时以 API.md 为准并同步修正本仓文档。所有需认证的 GET/POST 都带 `Authorization: Bearer <access_token>`；业务分支只看 `error.code`，不依赖 HTTP 状态码。
7. **产品红线**：无游客、必须登录；内容读取 = 本地缓存优先 → 未命中回源 server → 成功缓存；APK 不内置 `content.db`；设置页提供一次性下载全部数据；跟读评测 100% 端侧、音频不持久保存、不上传；例句朗读用系统 TTS（Piper 后置）。
8. **构建环境（原生，不用 Docker）**：工具链在 `/vol1/1000/works/tools/android/`（JDK 21 Temurin 默认 + JDK 25 供验证；Android SDK：platform 37.2 / build-tools 37.0.0 / platform-tools；Gradle 9.9.4）。交互 shell 自动 source `env.sh`（`~/.zshrc`/`~/.bashrc`/`~/.profile`），非交互脚本先 `source scripts/android-env.sh`；缓存全落 `/vol1`（`GRADLE_USER_HOME=/vol1/1000/works/tools/android/gradle-home`，项目 `build/` 在 /vol1），禁止写 `/`；构建命令 `scripts/android-build.sh {assembleDebug|test|lint|clean}`；`gradle.properties` 限 `-Xmx2g`；详情见 `docs/BUILD.md`。
   - **工具链版本**：Gradle 9.9.4 / AGP 9.5.3（最低 Gradle 9.6，max API 37）/ Kotlin 2.5.0（**AGP 9 内置 Kotlin**；不再 apply `org.jetbrains.kotlin.android`，KGP 2.5.0 由根 `buildscript` classpath 强制，与 Compose 插件 2.5.0 对齐）/ compileSdk 37.2（`compileSdk = 37` + `compileSdkMinor = 2`）/ targetSdk 37 / minSdk 26 / buildTools 37.0.0 / Java 字节码 17。**支持 JDK 17–25**（Gradle 9.9.4 支持 Java 25；旧 Gradle 8.14.9 在 Java 25 下会报 “cannot compile Kotlin DSL scripts on Java 25”）。
   - **约定插件**（`build-logic`）：`tilo.android.app` / `tilo.android.library` / `tilo.pure.kotlin` / `tilo.compose`（需要 Compose 的 Android 模块必须额外 `id("tilo.compose")`）。
   - **AGP 9 新 DSL**：`BaseExtension` 已移除，约定插件改用 `ApplicationExtension` / `LibraryExtension`；`LibraryExtension.defaultConfig` 无 `targetSdk`；`compileSdk` 用属性 + `compileSdkMinor`（或 `compileSdk { version = release(37) { minorApiLevel = 2 } }`）。
   - **AndroidX 版本**：已升级到 2026 最新稳定（Compose BOM 2026.12.00 / material3 1.5.0 / core-ktx 1.20.0 / activity 1.13.1 / lifecycle 2.11.1 / Hilt 2.61 / Room 2.8.5 / DataStore 1.3.0 / media3 1.11.2）；它们要求 compileSdk ≥37.1，因此必须是 37.2。
   - **Maven 镜像**：`settings.gradle.kts` 与 `build-logic/settings.gradle.kts`、根 `buildscript` 均把阿里云镜像放最前；Gradle 分发包直连很慢时用 `https://repo.huaweicloud.com/gradle/gradle-<ver>-bin.zip`；Android SDK 平台包可用 `https://mirrors.cloud.tencent.com/AndroidSDK/<pkg>.zip` 手动下载解压（需补 `package.xml`，可从同版本系列复制改字段）。
9. **仓库卫生**：不提交 `build/`、`*.db`、`local.properties`、签名 keystore。
10. **任务收尾 checklist**：
    1. 原生工具链构建（`scripts/android-build.sh assembleDebug`）+ 单测通过 + 真机/接口实测
    2. 阶段文档 TODO 勾选 + 追加会话记录；`docs/PLAN.md` 阶段表/进度更新（✅ 需日期+版本/commit）
    3. 提升 `VERSION` + `docs/PLAN.md` §13 版本记录追加
    4. 需要时更新 `docs/SERVER_CHANGES.md`
    5. 提交并 `git push` 后核对 `git ls-remote origin main` 与本地 `HEAD` 一致

## 规划模块与依赖方向

```
app/                  壳工程 + 导航 + 登录守卫 + Hilt 装配
core/model/           纯 Kotlin：DTO / 领域模型 / 错误码 / tokenizer / 对齐算法 / FSRS 接口（禁依赖 Android）
core/data/            Room（内容缓存 + 用户进度）/ Ktor / 同步 / 内容仓库 / 音频 / ASR / TTS
core/design/          Material3 主题、通用组件
feature/auth/         登录 / 注册
feature/flow/         句子流主界面
feature/wordcard/     点词弹卡
feature/readaloud/    录音 + 评测 + 三色标记
feature/review/       FSRS 复习队列
feature/profile/      我的：账号、同步状态、数据/模型管理、设置、关于
```

依赖方向：`feature → core/{model,data,design}`，**禁止反向**。

## 关键技术选型（已定，勿擅自更换；详见 PLAN §2/§4）

- Kotlin 2.x + Jetpack Compose + Material3；MVI（ViewModel + StateFlow）；Hilt 从 M1 起；minSdk 26
- **Room 统一**本地库（内容缓存表 + 用户进度表），不使用 SQLDelight
- Ktor Client（OkHttp）+ kotlinx-serialization；Token 用 DataStore + Keystore AES-GCM 加密
- sherpa-onnx 端侧 ASR（M3 先 spike 定 AAR 来源与模型）；系统 TextToSpeech 做例句朗读（MVP）；media3 ExoPlayer 播放单词发音
- FSRS 本地调度（M4-T0 选型/自实现）；同步协议 rev 游标 + 按条 LWW + tombstone

## 关键流程速记

- **启动/登录**：无游客；无 token → 登录页；access 过期且在线 → 静默 refresh；离线保持会话不强制登出；仅刷新返回 `10004/10005/10006` 才清 token 回登录
- **点词**：token 归一 → 本地 `cached_word(id)` → 本地 `cached_lemma` → 在线 `GET /lookup` 回源并缓存（`exact=false` 写 lemma）→ `20002`/离线走内置兜底词典（`fallback_dict.json`）→ 仍未命中「未收录」
- **词卡详情**：`cached_word.detail_loaded=0` 时 `GET /words/{id}` 缓存 examples
- **全量数据**：设置页一键下载 → `/content/version` → `/content/manifest` → `/content/db` 校验 sha256 → Room 事务导入（ATTACH + INSERT SELECT + 行数校验）→ 发音包 zip 解压；`content_meta` 记录 mode/version
- **跟读评测 MVP**：录音 16k mono → 能量 VAD → sherpa-onnx 转写 → 归一化 → 词级 Levenshtein DP 对齐 → 绿=对 / 黄=漏 / 红=错 + 分数；错词入复习候选；音素级 GOP 后续
- **同步**：本地 `progress_item.dirty=1` 待推；pull 按 `sync_state.cursor`（`GET /sync/progress?since=&limit=` 直到 `has_more=false`）；push ≤200 条（`POST /sync/progress`），`stale` 用服务端 `item` 覆盖；`updated_at` 用 push 响应 `server_time` 校准；sentence 键 = `sha256(归一化 en)[:16]`

## 已踩过的坑（继续补充）

- **注册/登录字段是 `username` + `password`，没有 email**（`username` 3–32 位 `^[A-Za-z0-9_]{3,32}$`，`password` 8–16 位）。
- **所有 GET 也要带 token**：`content/version`、`content/manifest`、`lookup`、`words`、`lessons*` 均 JWT；仅 auth 4 接口、`/healthz`、`/content/db`、`/content/audio-pron.zip`、`/audio/{kind}/{file}` 公开。
- **`server_time` 只在 `POST /sync/progress` 响应里**，时钟偏移只能由此校准并持久化。
- **同步条目键**：`item_type` 只 `word`/`sentence`；word 用 lemma；sentence 用内容指纹 `sha256(归一化 en)[:16]`，**绝不能用自增 sentence id**；`item_id` 需匹配 `^[A-Za-z0-9_-]{1,64}$`。
- **归一化规则客户端自定并写死单测向量**：`normalizeToken`（对齐服务端）= 小写 + 剥首尾标点；`normalizeSentenceForFingerprint`；`normalizeForEval`（含缩写/数字映射）——避免跨版本漂移。
- **服务端不托管 ASR/TTS 模型**、无例句音频（`audio_ref` 恒空）；sherpa-onnx AAR 不在官方 Maven Central 原生包，M3-T0 先验证 `libs/` 本地 AAR 或社区包装。
- **`audio-pron.zip` 内部目录结构需先核对**（`audio/uk/...` 还是 `uk/...`）再解压落盘。
- **数据源缺口**：go / work / while 等基础词 `/lookup` 返回 `20002`，走内置兜底词典。
- **MySQL/SQLite 注意**：`content.db` 的 JSON 列（`senses_json` 等）用 kotlinx-serialization 解析，失败按空列表，不崩。
- 无 Android 模拟器；`java`/`gradle`/`adb` 已通过 `~/.zshrc`、`~/.bashrc`、`~/.profile` 自动加载工具链（新 shell 直接可用；非交互脚本仍 `source scripts/android-env.sh`）；验证靠原生工具链构建 + JVM 单测 + 真机手测（APK 输出到 works 提供下载链接）。
- **工具链位置**：`/vol1/1000/works/tools/android/`（`jdk-21/`、`sdk/`、`gradle-8.14.9/`、`gradle-home/`、`env.sh`）；构建只用 `scripts/android-build.sh`，**不要再用 Docker**（已废弃）。下载慢时 JDK 用清华镜像（Temurin 21），Maven 依赖已走阿里云镜像。
- **Hilt + Kotlin 2.5 的 metadata 坑**：Hilt 2.61 的聚合任务（`hiltJavaCompileDebug`）所带 `kotlin-metadata-jvm` 只能读到 2.4.0，直接编译会报 `Provided Metadata instance has version 2.5.0, while maximum supported version is 2.4.0`；在 `build-logic` 约定插件给 `KotlinCompile` 加 `-Xmetadata-version=2.4.0` 解决（Hilt 升级后可移除）。KSP 用 `2.3.16`，需 `ksp` + `hilt` 两个 Gradle 插件；`@HiltViewModel` 放 feature 模块（apply `ksp`/`hilt`）。
- **构建坑**：①pure Kotlin 模块要同时设 Java compatibility 17（否则 compileJava 21 vs compileKotlin 17 报错）；②Compose 模块单独 `tilo.compose`；③`aapt2` 不在 PATH（在 `sdk/build-tools/37.0.0/aapt2`），验证 APK 版本用全路径；④AGP 9 内置 Kotlin 的默认 KGP 较旧，需 buildscript 强制 KGP 2.5.0；⑤AGP 9 新 DSL `BaseExtension` 已删；⑥AGP 9 会自动安装缺失的 SDK platform（dl.google.com 慢时卡住）——手动解压 platform 后必须放 `package.xml` 才会被识别，否则会装到 `android-37.2-2`；⑦Gradle wrapper 分发包从 Huawei 镜像下载更快。
