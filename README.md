# 咕噜獭（ClearWater）· 柔彩极简智能喝水助手 🦦💧

一款基于 **Jetpack Compose + Material 3 + Clean Architecture** 打造的轻量化、高颜值、真 120Hz 丝滑 Android 喝水打卡与智能提醒应用（当前版本 **`v2.0.1`** · 包名 `com.xp.drink_anytime` · R8 混淆压缩后仅 **3.65 MB / 3.70 MB**）。

- 🌐 **1:1 在线可交互网页体验**：https://qazmlp369.github.io/my-products-site/apps/guluta-water/
- ⚡ **国内高速下载（官方正式版 · 3.70 MB）**：https://dl.xptally.dpdns.org/guluta-water-v2.0.1/guluta-water-v2.0.1-official.apk
- 🛡️ **零联网开源纯净版（0 联网权限 · 3.65 MB）**：https://dl.xptally.dpdns.org/guluta-water-v2.0.1/guluta-water-v2.0.1-foss.apk
- 📦 **GitHub 零联网 MIT 开源仓库**：https://github.com/qazmlp369/guluta-water
- 🏛️ **XP Studio 作品官网总厅**：https://qazmlp369.github.io/my-products-site/

> 💡 **想快速看懂项目架构和每个代码文件的作用？** 请直接阅读白话图解手册 👉 **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)**（含架构图、5 条核心业务流程图与「想改功能找哪个文件」速查表）。

---

## ✨ 核心特性一览

### 1. 柔彩 Bento Dashboard 与 6 萌宠 4 阶养成
- **首页一屏秒记**：4 种饮品（纯水 100% / 热茶 95% / 咖啡 80% / 电解质 115%）独立水合系数换算，四色堆叠进度条实时可视化；4 个快捷杯量格全部支持**单击秒记 + 长按自定义容量**。
- **6 只手绘萌宠 4 阶段进化**：豆沙水獭、糯米白獭、耳机企鹅、暖杏小狗、嫩芽小蛇、云朵小鸟全员具备 `0–25% / 25–50% / 50–75% / 75–100%` 独立手绘成长形态，并可自定义昵称与卡片氛围底色。
- **周 / 月 / 年三维度洞察**：柱状趋势图 + 6 阶多彩柔光打卡热力矩阵（支持点选色块查看详情）+ 20 枚饮水成就勋章。

### 2. 全场景准点提醒：锁屏亮屏 + 智能手表/手环同步
- **日常节律 & 燃橙冲刺双模式（全时段防打扰保护）**：提醒时段（精确到分）、间隔（10–240 分）、午休免打扰、冲刺目标与时长全自定义；切换「冲刺模式」全页丝滑升级燃橙鎏金配色 + 萌宠变身绑头带发誓水獭，且**日常与冲刺模式均严格受时间区间保护 + 响铃前二次硬门禁**，杜绝深夜误响。
- **穿透息屏精准闹钟**：采用 `AlarmManager.setAlarmClock()` 最高优调度，穿透小米 HyperOS / OPPO ColorOS 深度息屏 Doze，喝完水自动顺延下一次提醒。
- **锁屏无遮挡滑屏打卡 + 自定义提示音**：到点亮屏直接覆在锁屏界面之上（**不弹系统解锁密码框挡屏**），向右滑动阻尼轨道即可秒记并关闭；支持自由切换 **默认提示音 / 系统自带铃声 / 导入手机本地音频（MP3·M4A·WAV） / 现场录制 15 秒专属提醒语音**，统一互斥音频引擎确保锁屏亮屏 100% 清晰发声。
- **智能手表 / 智能手环全品牌适配**：内置 `NotificationCompat.WearableExtender` + `setLocalOnly(false)` + 动态防去重文案，且锁屏页启动不误撤通知，兼容小米手环/手表、华为手环/手表、OPPO Watch 与 WearOS 同步震动及抬腕一键打卡。
- **提醒体检与 5 秒熄屏实测**：提醒页内置 4 项核心权限实时体检（通知 / 精准闹钟 / 锁屏弹窗 / 电池防杀后台，红灯一键跳系统设置）与 **「发测试通知」「5 秒真闹钟（点完立刻锁屏实测）」** 按钮。

### 3. 5 款多彩桌面快捷卡片家族（全安卓品牌适配）
支持长按桌面图标进入 **「桌面小卡片工坊」**、App「统计」页挑选添加，或双指捏合桌面添加，共 5 款独立柔彩皮肤与尺寸：
- **咕噜獭补水站（`4×2` · 云雾三彩）**：4 阶成长萌宠 + 水量/百分比/进度条 + 暖杏下次提醒胶囊 + 底部双档秒记按钮。
- **桌面秒喝栏（`4×1` · 薰衣草柔雾）**：单行横贯 4 格，左侧萌宠进度条 + 右侧 `+150` / `+250` 双档按钮。
- **小獭养成盒（`2×2` · 冰川晴空）**：经典方卡，萌宠头像 + 百分比进度条 + `+250ml` 大按钮。
- **元气补水条（`2×1` · 暖杏蜜桃）**：超省空间迷你横条，仅占 1 行 2 格。
- **竖屏萌宠杯（`1×2` · 薄荷嫩芽）**：竖排单列窄卡，完美填补桌面侧边空位。
- **全安卓 ROM 自适应**：内置 `DeviceRomAdapter`，自动识别并适配小米/红米（HyperOS）、OPPO/一加/realme（ColorOS）、vivo/iQOO（OriginOS）、华为/荣耀（HarmonyOS/MagicOS）、三星及原生 Android 的权限直达与桌面手势指引。

### 4. 真 120Hz 极致流畅架构
- **冷启动 ~260ms / 2K 屏 GPU ~4ms**：`ClearWaterBackdrop` 采用 96×208 离屏预烘焙柔光纹理、原生 `Modifier.Node` 零 Subcomposition 弹性按压、`KeepAliveTabHost` 双层零重排保活与错峰预热、首帧静默落位零假动画、静置 0 帧空转零发热。

### 5. 隐私优先与纯本地离线架构
- **100% 本地存储**：所有饮水记录、体重目标、萌宠状态与自定义录音文件均只保存在用户手机本地（Room SQLite + DataStore + 应用私有目录），绝不上传任何个人隐私数据。
- **零联网权限开源版（`foss`）**：公开开源版本彻底剔除所有联网代码与 `INTERNET` 权限，智能手表/手环同步通过 Android 本地蓝牙系统通知桥接实现，完全离线即可享受全部功能。


---

## 🛠️ 技术栈

| 领域 | 选型 |
| :--- | :--- |
| 语言与 UI | Kotlin 2.2 · Jetpack Compose (BOM 2026.02.01) · Material 3 |
| 架构与注入 | Clean Architecture + MVVM · Hilt 2.57 · Coroutines / StateFlow |
| 本地存储 | Room 2.8 (SQLite) · Preferences DataStore 1.1 |
| 提醒与穿戴 | `AlarmManager.setAlarmClock` · `FullScreenIntent` · `NotificationCompat.WearableExtender` |
| 桌面小组件 | 原生 `AppWidgetProvider` + `RemoteViews`（零额外体积膨胀） |
| 屏幕适配 | `LocalWindowInfo` 窗口级等比适配（竖屏 / 横屏 / 自由小窗 / 分屏 / 平板） |
| 开源协议 | MIT License（开源纯净版零联网权限） |

---

## 🚀 构建、安装与测试指南

> ⚠️ **实机测试必看**：Android Studio 默认的 `debug` 变体会关闭 ART AOT 编译，Compose 冷启动会比正式包慢 4~5 倍。**实机体验或安装请务必使用 `fast` 变体**（在 Android Studio 左下角 Build Variants 选 `fast`，或运行下方命令）。

```powershell
# 1. 运行核心业务单元测试（开源版 JVM 回归测试）
.\gradlew.bat testFossDebugUnitTest --no-daemon

# 2. 构建纯净离线 R8 混淆压缩正式包（零联网权限，仅 ~3.6 MB）
.\gradlew.bat assembleFossRelease --no-daemon
# 产物路径：app\build\outputs\apk\foss\release\

# 3. 本地实机极速测试包（开启 R8 + ART Baseline Profile，复用 debug 签名可直接覆盖安装）
.\gradlew.bat assembleFossFast --no-daemon
adb install -r -t app\build\outputs\apk\foss\fast\app-foss-fast.apk
```


---

## 📱 智能手表 / 手环与锁屏开启小贴士

1. **开启手表/手环同步提醒**：打开手机上的「小米运动健康 / 华为运动健康 / 欢太健康」→ 设备 → 消息通知 → 勾选 **「咕噜獭」**；在提醒页点击 **「发测试通知（测手表）」** 即可当场验证腕上震动。
2. **开启锁屏全屏弹窗**：进入 App「提醒」页底部的 **「提醒体检」** 卡片，把 4 项权限全部点成绿灯；小米 HyperOS 如需锁屏自动亮屏，可在应用权限管理中开启「锁屏显示」与「后台弹出界面」。然后点 **「5 秒真闹钟」** 立刻按电源键锁屏即可 5 秒实测。

---

## 📄 相关文档与协议
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — **白话图解架构、核心目录翻译表与 5 条业务流程图**
- [LICENSE](LICENSE) — MIT 开源许可协议
