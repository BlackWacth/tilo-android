# AGENT.md — Tilo Android 项目指南（供 AI Agent 快速上手）

改动任何代码前先读完本文档；需要产品背景再看 docs/PRD.md。

## 项目一句话

Tilo Android 客户端：句子流英语学习 App——每屏一句、每个词可点弹卡、跟读评测（读出来说出来）、FSRS 复习。Kotlin + Jetpack Compose + Material3，**离线优先**。

## 当前状态

仅有 PRD 与目录骨架，M1 未开始。服务端已完成 M1：auth 接口契约见 tilo-server 仓库 `docs/API.md`（统一信封格式必须遵守），M2 设计见 tilo-server `docs/DESIGN_M2.md`。

## 文档地图

| 文档 | 内容 |
|---|---|
| `docs/PRD.md` | 产品定义、架构图、核心流程、里程碑状态表（**每次任务后必须更新状态**） |

## 规划模块与依赖方向

```
app/                  壳工程 + 导航
core/model/           DTO + 领域模型（纯 Kotlin，KMP-ready，禁依赖 Android）
core/data/            Room / Ktor Client / 内容包管理
core/design/          Material3 主题、通用组件
feature/flow/         句子流主界面
feature/wordcard/     点词弹卡
feature/readaloud/    录音 + 评测 + 三色标记
feature/review/       FSRS 复习队列
feature/auth/         登录/注册
```

依赖方向：`feature → core/{model,data,design}`，**禁止反向**。

## 关键技术选型（已定，勿擅自更换）

- sherpa-onnx（端侧 ASR / forced alignment，官方 Android AAR + Kotlin API）
- 固定语料音频预生成优先，端侧 Piper 仅兜底
- Room 本地库、Ktor Client、FSRS 本地调度（fsrs-kotlin）、minSdk 26

## 关键流程速记

- **点词三级查找**：token → 小写归一 → 服务端 `lemma_index`（GET /lookup）→ 未命中(20002)走客户端内置虚词词典兜底
- **跟读评测 MVP**：录音 → sherpa-onnx 转写 → 与目标句编辑距离对齐 → 绿=对 / 黄=漏 / 红=错；音素级 GOP 是后续进阶
- **游客可完整学习**，登录仅用于云同步；评测 100% 端侧，音频不上传

## 任务收尾（每次）

1. 验收：`./gradlew :app:assembleDebug` 通过 + 功能实测
2. 更新 `docs/PRD.md` §8 里程碑状态表（⬜ 未开始 / 🔨 进行中 / ✅ 完成，✅ 附日期与 commit）
3. `git push` 后核对本地与 `git ls-remote` commit 一致
