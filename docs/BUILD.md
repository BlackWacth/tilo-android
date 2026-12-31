# 构建说明（Tilo Android · 原生工具链，不用 Docker）

> M0 产出文档（M0-T7）。工具链已部署（2026-12-30）；工程骨架（M0-T1/T2）完成后本节命令即最终可用。

## 1. 工具链位置与版本（已部署，无需重复安装）

全部位于 `/vol1/1000/works/tools/android/`（属主 Hunter，**不需要 sudo**；不占用 `/` 根分区）：

| 组件 | 版本 | 路径 |
|---|---|---|
| JDK（Eclipse Temurin） | 21.0.13.1+2 LTS | `/vol1/1000/works/tools/android/jdk-21/` |
| Android cmdline-tools | 12.0（`sdkmanager`） | `sdk/cmdline-tools/latest/` |
| Android platform-tools（adb/fastboot） | 37.0.3 | `sdk/platform-tools/` |
| Android SDK Platform | `platforms;android-36` | `sdk/platforms/android-36/` |
| Android SDK Build-Tools（aapt2 等） | 36.1.0（aapt2 2.20-14042983） | `sdk/build-tools/36.1.0/` |
| Gradle | 8.14.9 | `gradle-8.14.9/` |
| Gradle 缓存（`GRADLE_USER_HOME`） | — | `gradle-home/` |

环境入口：`/vol1/1000/works/tools/android/env.sh`，导出：
`ANDROID_TOOLCHAIN_HOME`、`JAVA_HOME`、`ANDROID_HOME`、`ANDROID_SDK_ROOT`、`GRADLE_USER_HOME` 以及 JDK/Gradle/platform-tools/cmdline-tools 的 `PATH`。

> 已在 `~/.zshrc`、`~/.bashrc`、`~/.profile` 末尾自动 source `env.sh`：新开的交互/登录 shell 直接可用 `java` / `gradle` / `adb` / `sdkmanager`（验证：`zsh -lic 'java -version'` 与 `bash -lc 'gradle --version'` 均通过）；非交互脚本仍建议显式 `source scripts/android-env.sh`。

## 2. 快速开始（工程骨架建好后）

```bash
cd /vol1/1000/works/workspace/tilo/tilo-android
source scripts/android-env.sh          # 内部 source /vol1/1000/works/tools/android/env.sh
scripts/android-build.sh assembleDebug # → ./gradlew :app:assembleDebug
scripts/android-build.sh test          # → ./gradlew test
scripts/android-build.sh lint          # → ./gradlew lint
scripts/android-build.sh clean
```

也可直接 `source scripts/android-env.sh && ./gradlew <task>`。

验证工具链是否就绪：

```bash
source /vol1/1000/works/tools/android/env.sh
java -version                 # openjdk 21.0.13.1
gradle --version              # Gradle 8.14.9
sdkmanager --list_installed   # 显示 platform-tools / platforms;android-36 / build-tools;36.1.0
aapt2 version                 # 2.20-14042983
```

## 3. 版本与兼容约束（M0 已实测）

- **AGP 8.13.2 + Gradle 8.14.9 + JDK 21 + compileSdk 36** 已用空工程（`/vol1/1000/works/tools/android/smoke`）跑通 `:app:assembleDebug`。
- AGP 8.13.x 最低要求 Gradle 8.13；Gradle 9.x 需 AGP 9.x（本项目 M0 采用 AGP 8.13.x 线）。
- `compileSdk/targetSdk = 36`，`minSdk = 26`，Java/Kotlin 字节码目标 17（JDK 21 编译）。
- `gradle.properties` 建议：`org.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8`（机器 4 核 15G 内存，构建时还有其它服务）。
- Gradle Wrapper（M0-T1）：`distributionUrl=https\://services.gradle.org/distributions/gradle-8.14.9-bin.zip`（会缓存到 `GRADLE_USER_HOME`，不占 `/`）。

## 4. 缓存与磁盘

| 项 | 位置 | 说明 |
|---|---|---|
| Gradle 依赖/分发缓存 | `/vol1/1000/works/tools/android/gradle-home/` | `GRADLE_USER_HOME`；当前 ~0.5–2G（随依赖增长） |
| Android SDK | `/vol1/1000/works/tools/android/sdk/` | ~453M |
| JDK | `/vol1/1000/works/tools/android/jdk-21/` | ~347M |
| 项目构建产物 | 仓库内 `app/build/`（在 /vol1） | APK: `app/build/outputs/apk/debug/app-debug.apk` |
| 根分区 `/` | 不写入 | 当前 `/` 已用 22G / 可用 38G；/vol1 可用 255G |

## 5. 复现部署（如需重建工具链）

```bash
mkdir -p /vol1/1000/works/tools/android/{jdk,sdk,gradle-home,dl}
cd /vol1/1000/works/tools/android
# JDK 21（清华 Adoptium 镜像较快，约 199M）
curl -fL -o dl/jdk21.tar.gz 'https://mirrors.tuna.tsinghua.edu.cn/Adoptium/21/jdk/x64/linux/OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz'
tar -xzf dl/jdk21.tar.gz -C jdk && mv jdk/jdk-21.0.13.1+2 jdk-21
# cmdline-tools（约 147M）
curl -fL -o dl/cmdline-tools.zip 'https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip'
unzip -q dl/cmdline-tools.zip -d /tmp/ct && mkdir -p sdk/cmdline-tools && mv /tmp/ct/cmdline-tools sdk/cmdline-tools/latest
# Gradle 8.14.9（约 131M）
curl -fL -o dl/gradle-8.14.9-bin.zip 'https://services.gradle.org/distributions/gradle-8.14.9-bin.zip'
unzip -q dl/gradle-8.14.9-bin.zip -d .
# env.sh（见第 1 节）后安装 SDK 包
source env.sh
yes | sdkmanager --licenses
sdkmanager --install "platform-tools" "platforms;android-36" "build-tools;36.1.0"
```
（下载超时/慢时：SDK 安装可后台重试；`sdkmanager` 失败残留目录 `sdk/build-tools/<ver>`、`sdk/.temp` 可删后重跑。）

## 6. 联调

- 现网 Base URL：`https://tilo.sowhat.vip/api/v1`（健康检查 `/healthz`）。
- 不启本地 18080 容器（server 已云端部署）。
- 联调账号：新注册 `android_dev01` 专用账号，避免旧测试数据干扰同步断言。

## 7. 排错

| 现象 | 处理 |
|---|---|
| `java: command not found` / `gradle` 找不到 | 先 `source scripts/android-env.sh`（或 `/vol1/1000/works/tools/android/env.sh`） |
| 缺 `./gradlew`（scripts/android-build.sh 报错） | M0-T1 尚未完成，先做 Gradle 多模块与 wrapper |
| 依赖下载慢/超时 | 用国内镜像：`https://maven.aliyun.com/repository/google`、`/central`、`/gradle-plugin`；或在 `gradle.properties` 调大超时后重试（Gradle 缓存会续用） |
| `sdkmanager` 卡住 | 先确认 `JAVA_HOME` 已设置；`sdkmanager --list_installed` 检查；删 `sdk/.temp` 和半成品包重装 |
| `aapt2`/licenses 报错 | `yes | sdkmanager --licenses` 重接许可；检查 `sdk/licenses/` 有 `android-sdk-license` |
| 构建产物巨大 | `scripts/android-build.sh clean`；确认缓存都在 `/vol1`，`df -h /` 不应增长 |

## 8. 冒烟验证记录

- 2026-12-30：空工程 `/vol1/1000/works/tools/android/smoke`（Java 空 App，JDK 21 + AGP 8.13.2 + Gradle 8.14.9 + compileSdk 36 + build-tools 36.1.0）执行 `gradle --no-daemon --console=plain :app:assembleDebug`：
  - 结果：`BUILD SUCCESSFUL in 1m 3s`，34 tasks executed，`SMOKE_RC=0`（21:25:18）
  - 产物：`/vol1/1000/works/tools/android/smoke/app/build/outputs/apk/debug/app-debug.apk`
  - 大小：6,601 bytes；sha256：`37cb6cbdff85f1144a36fcc4e2590a49016dceb3a94383a693be5dd4194ec510`
  - 说明：AGP 8.13.2 默认会去装 build-tools 35.0.0（本机到 dl.google.com 波动大且当前只需 36.1.0），已在 smoke 的 `app/build.gradle.kts` 显式 `buildToolsVersion = "36.1.0"` 规避；M0-T2 的约定插件需同样固定 `buildToolsVersion = "36.1.0"`。
