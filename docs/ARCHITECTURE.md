# 咕噜獭（ClearWater）· 架构与代码完全导读手册

> **写给作者的话**：这份文档专门用来把整个项目的架构、每个文件夹/核心文件是干什么的、5 条核心业务怎么流转，以及“以后我想改某个功能该去改哪个文件”，全部用**大白话 + 流程图**讲透。读完这份手册，你 5 分钟就能重新掌控整个代码库。

---

## 一、整体架构一张图看懂（Clean Architecture + MVVM）

整个 App 严格分成 **4 层 + 2 个系统外设通道**，核心原则是**各干各的活、绝不搅成一锅粥**：

```mermaid
flowchart TB
    subgraph UI["① 界面层 ui/（Jetpack Compose · 只负责画界面和收点击）"]
        HomeUI["首页概览 HomeScreen<br/>补水仪表 / 一键秒记 / 萌宠养成"]
        RemindUI["提醒面板 RemindScreen<br/>日常与冲刺 / 权限体检 / 5秒实测"]
        StatsUI["统计面板 StatsScreen<br/>周月年柱图 / 多彩热力 / 勋章 / 版本信息"]
        PluginUI["可插拔扩展插槽 RemoteOpsPlugin<br/>开源版零联网空壳 / 发行版按需挂载"]
    end

    subgraph VM["② 状态层 ViewModel（把数据拼成页面直接能画的 UiState）"]
        HomeVM["HomeViewModel"]
        RemindVM["RemindViewModel"]
        StatsVM["StatsViewModel"]
    end

    subgraph Domain["③ 纯业务规则层 domain/（不依赖 Android，纯 Kotlin 规则与计算）"]
        Models["数据模型<br/>DrinkType / UserSettings / MascotConfig"]
        UseCases["核心算法 UseCase<br/>时间线排班 / 冲刺区间约束 / 20枚勋章判定"]
    end

    subgraph Data["④ 数据层 data/（100% 本地安全持久化）"]
        RoomDB["Room SQLite 数据库<br/>每一笔喝水流水记录"]
        DataStore["Preferences DataStore<br/>目标/杯量/萌宠/提醒配置"]
    end

    subgraph System["⑤ 系统外设通道（不打开 App 也能运行）"]
        ReminderSys["reminder/ 提醒引擎<br/>精准闹钟 / 锁屏亮屏页 / 手表手环穿戴同步"]
        WidgetSys["widget/ 桌面小组件<br/>5 款多彩桌面快捷卡片（4×2 / 4×1 / 2×2 / 2×1 / 1×2）"]
    end

    UI <--> VM
    VM --> Domain
    VM --> Data
    ReminderSys --> Domain
    ReminderSys --> Data
    ReminderSys -.触发刷新.-> WidgetSys
    VM -.数据变化刷新.-> WidgetSys
    WidgetSys --> Data
    WidgetSys --> ReminderSys
```

### 一句话记牢这 4 层
1. **`ui/`（皮肤与交互）**：只管“长什么样”和“点哪里”，不直接操作数据库或网络。
2. **`ViewModel`（大管家）**：用 Kotlin `StateFlow` 监听数据库和设置，算好页面要显示的每个数字和状态（`UiState`）喂给界面；收到界面点击后再去改数据。
3. **`domain/`（纯大脑）**：全是纯算法（比如咖啡水合系数 80%、跳过午休算下一次提醒、冲刺拆几波、20 个勋章怎么解锁），不依赖手机环境，能秒跑 JVM 单元测试。
4. **`data/`（仓库）**：所有喝水流水存在 **Room（SQLite）**，开关/目标/萌宠存在 **DataStore**，纯离线即可完整运行。
5. **可插拔扩展边界（`ops/RemoteOpsPlugin.kt`）**：公开开源版（`src/foss/`）绑定零联网空实现且彻底剔除 `INTERNET` 权限；个人私有扩展可独立挂载在 `src/official/` 中，共享 95% 核心代码零冲突。
6. **依赖注入（`di/` + Hilt）**：所有大管家、数据库、闹钟调度器都由 Hilt 自动拼装成单例，不用你到处手动 `new`。

---

## 二、代码目录「人话翻译表」

根目录：`app/src/main/java/com/xp/drink_anytime/`

| 文件 / 目录 | 一句话人话说明 |
| :--- | :--- |
| `ClearWaterApp.kt` | **App 启动入口（Application）**：冷启动零阻塞，后台温和预读 DataStore + 首批 6 张小贴纸，延后 1.2s 同步闹钟与桌面卡片 |
| `MainActivity.kt` | **唯一主窗口**：负责沉浸式状态栏、强制向系统申请 120Hz/144Hz 最高刷新率、挂载根视图 `ClearWaterAppRoot` |
| `di/AppModule.kt` | **Hilt 组装清单**：告诉系统怎么创建 Room 数据库和绑定 Repository 实现 |
| `domain/model/` | **实体定义**：饮品与水合系数（`DrinkType`）、记录（`HydrationRecord`）、配置（`UserSettings`）、萌宠（`MascotConfig`）、勋章（`Achievement`） |
| `domain/usecase/` | **核心业务算法**：`BuildDailyTimelineUseCase`（日常时间轴与下次提醒计算）、`CalculateSprintPlanUseCase`（冲刺拆分）、`EvaluateAchievementsUseCase`（20 枚勋章） |
| `data/local/` | **本地存储**：`AppDatabase` / `HydrationDao`（SQLite 读写）与 `UserSettingsDataStore`（用户偏好键值对） |
| `data/repository/` | **仓库实现**：封装数据库与设置读写，其中 `computeCurrentStreakDays()` 只查单列时间戳，冷启动极快 |
| `ops/` | **可插拔扩展契约**：`RemoteOpsPlugin` 接口；开源版由 `src/foss/ops/FossRemoteOpsPlugin.kt` 提供零联网空实现 |
| `reminder/` | **全场景提醒引擎**：<br>• `ReminderScheduler`：精准闹钟调度（`setAlarmClock` 穿透息屏 + 5 秒实测闹钟）<br>• `ReminderReceiver`：到点广播接收、8 秒 WakeLock 护航、锁屏亮屏与通知栏/手表一键打卡处理<br>• `ReminderNotificationHelper`：高优震动通知 + `WearableExtender` 智能手表/手环桥接<br>• `ReminderSoundPlayer`：统一互斥音频引擎与 15 秒语音录制器（系统默认 / 系统铃声库 / 本地音频 / 现场录音）<br>• `ReminderActivity`：锁屏免密码框滑屏打卡页<br>• `DeviceRomAdapter` & `ReminderHealthInspector`：全安卓多品牌（小米/OPPO/vivo/华为/荣耀/三星/原生）权限体检与直达跳转 |
| `widget/` | **5 款多彩桌面快捷卡片**：<br>• `HydrationLargeWidgetProvider`（4×2 咕噜獭补水站 · 云雾三彩）<br>• `HydrationBar4x1WidgetProvider`（4×1 桌面秒喝栏 · 薰衣草柔雾）<br>• `HydrationCompactWidgetProvider`（2×2 小獭养成盒 · 冰川晴空）<br>• `HydrationPill2x1WidgetProvider`（2×1 元气补水条 · 暖杏蜜桃）<br>• `HydrationVertical1x2WidgetProvider`（1×2 竖屏萌宠杯 · 薄荷嫩芽）<br>• `HydrationWidgetReceiver` & `HydrationWidgetUpdater`（桌面直点记杯 + 全端实时刷新引擎） |
| `ui/theme/` | **视觉与动效底座**：<br>• `ClearWaterTheme`：柔彩四色色板（冰蓝/薄荷/暖杏/薰衣草）<br>• `ScreenAdaptation`：375dp 等比屏幕适配引擎<br>• `MotionSystem`：96×208 预烘焙柔光背景纹理 `ClearWaterBackdrop` 与弹簧分段胶囊 `ClearWaterSegmentedPill` |
| `ui/navigation/ClearWaterNavHost.kt` | **顶层三页壳与切页引擎**：`KeepAliveTabHost`（双层零重排保活 + 480ms/420ms 错峰预热）+ 底部弹簧导航栏 + 顶层公告/强更弹窗 |
| `ui/home/` | **首页（概览 Tab）**：`HomeScreen` + `HomeViewModel` + `HomeUiState` |
| `ui/remind/` | **提醒页（提醒 Tab）**：`RemindScreen` + `RemindViewModel` + `RemindUiState`（日常/冲刺换肤、自定义时间、权限体检与 5 秒实测） |
| `ui/stats/` | **统计页（统计 Tab）**：`StatsScreen` + `StatsViewModel` + `StatsUiState`（周/月/年三维度、6 色阶热力、20 勋章抽屉、检查更新卡） |
| `ui/components/` | **可复用高级组件**：`BounceModifier`（原生 `Modifier.Node` Q 弹按压）、`SmoothBottomSheet`（零嵌套冲突苹果抽屉）、`OdometerText`（按需激活机械翻牌数字）、`MascotGrowthCard`（4 阶养成卡）、`MascotArtwork`（异步限流贴纸缓存）、`WidgetStudioUi`（绘本柔彩桌面卡片工坊与权限弹窗）、`ReminderSoundSheet`（自定义提示音与 15 秒语音录制工坊） |

---

## 三、以后我想改 XX 功能，直接找哪个文件？（速查表）

| 你想改什么？ | 直接打开这个文件 |
| :--- | :--- |
| 改首页配色、卡片淡彩背景 | `ui/theme/ClearWaterTheme.kt`、`ui/theme/MotionSystem.kt` |
| 改快捷杯量默认值、新增饮品水合系数 | `domain/model/DrinkType.kt`、`domain/model/UserSettings.kt` |
| 改 6 只萌宠名字、阶段贴图或说话文案 | `domain/model/MascotConfig.kt`、`ui/components/MascotArtwork.kt`、`ui/components/MascotGrowthCard.kt` |
| 改提醒通知文案、手表/手环快捷按钮 | `reminder/ReminderNotificationHelper.kt` |
| 改到点闹钟算法、冲刺模式逻辑 | `reminder/ReminderScheduler.kt`、`domain/usecase/BuildDailyTimelineUseCase.kt` |
| 改锁屏滑屏提醒页样式 | `reminder/ReminderActivity.kt`、`ui/components/SlideToHydrateTrack.kt` |
| 改桌面 5 款卡片长相或按钮行为 | `res/layout/widget_hydration_*.xml`、`widget/HydrationWidgetUpdater.kt` |
| 改屏幕适配规则（小窗 / 分屏 / 横屏） | `ui/theme/ScreenAdaptation.kt` |
| 改版本号（发新版必改！） | `app/build.gradle` 中的 `versionCode` 与 `versionName` |

---

## 四、5 条核心业务流图解

### 1. 为什么冷启动和滑动能做到真 120Hz 丝滑？（性能架构）
很多 Compose App 刚进去很卡，核心就卡在 4 件事，咕噜獭全部从底层做了重构：
1. **构建变体开启 R8 + ART Baseline Profile（`fast` / `release`）**：把冷启动从 Debug 的 `1179ms` 压到 **`~260ms`**。
2. **2K 屏柔光背景离屏预烘焙（`MotionSystem.kt`）**：把 4 套全屏多层径向渐变预渲染成 80KB 小纹理硬件双线性放大，单帧 GPU 耗时从 **`15ms → 4ms`**。
3. **消灭静置空转与 `Modifier.composed`**：萌宠改为事件触发呼吸（静置 0 帧渲染，零 GPU 缓冲积压）；18 个 Q 弹按钮重写为原生 `Modifier.Node`。
4. **冷启动零假动画 + 错峰预热**：首帧数字与四色进度条直接静态落位（不空滚动画），首帧稳定 `480ms` 后再依次后台挂载提醒页和统计页，首次点底栏即刻 120fps 秒切。

### 2. 点一下「+250 ml」背后发生了什么？
```mermaid
sequenceDiagram
    participant User as 用户点击 (+250ml)
    participant VM as HomeViewModel
    participant DB as Room 数据库
    participant Alarm as ReminderScheduler
    participant Widget as 桌面小组件

    User->>VM: recordIntake(250)
    VM->>DB: 按当前饮品水合系数写入记录
    DB-->>VM: Flow 自动推送最新今日汇总
    VM->>Alarm: syncSchedule() 喝完自动顺延下一次提醒
    VM->>Widget: refreshAllAsync() 同步刷新桌面 5 款多彩快捷卡片
    VM-->>User: 顶部弹 4 秒撤销条 + 数字机械翻牌 + 小水獭开心回弹
```

### 3. 到点提醒、锁屏亮屏与智能手表/手环同步是怎么工作的？
```mermaid
sequenceDiagram
    participant OS as Android AlarmManager (setAlarmClock)
    participant Recv as ReminderReceiver (8秒 WakeLock)
    participant Notif as ReminderNotificationHelper
    participant Lock as 锁屏页 ReminderActivity
    participant Watch as 智能手表 / 手环 (蓝牙桥接)

    OS->>Recv: 穿透深度息屏准点唤醒
    Recv->>Notif: 拼装含今日进度的动态文案 (防手环去重)
    Notif-->>Lock: FullScreenIntent 覆在锁屏之上 (不弹密码框)
    Notif-->>Watch: localOnly=false + WearableExtender 同步震动
    Note over Lock,Watch: 锁屏页启动时不撤回通知，确保手环有时间震动
    Watch->>Recv: 抬腕点击「喝 +250ml」或「10分钟后」
    Recv->>Notif: 撤回通知 + 写库 + 顺延闹钟 + 刷新桌面卡片
```

### 4. 5 款多彩桌面快捷卡片（AppWidget）如何零开 App 秒打卡？
- 支持桌面长按 App 图标进入「桌面小卡片工坊」、App「统计」页一键添加，或桌面双指捏合添加，共有 **4×2 咕噜獭补水站、4×1 桌面秒喝栏、2×2 小獭养成盒、2×1 元气补水条、1×2 竖屏萌宠杯** 5 款尺寸与柔彩皮肤。
- 点击卡片上的 `+150 ml` / `+250 ml` 会发出 `PendingIntent` 广播给 `HydrationWidgetReceiver` → 直接后台写 Room → 撤回过期提醒 → 顺延下次闹钟 → 调用 `HydrationWidgetUpdater` 瞬间刷新桌面的进度条、水量和小水獭成长阶段。
- 无论在 App 内、通知栏、锁屏页还是手表上喝水，都会反过来自动刷新桌面卡片。

### 5. 窗口级全形态屏幕适配与冲刺防打扰门禁
- **窗口级屏幕适配**：基于 `LocalWindowInfo.current.containerSize` 读取真实窗口像素，手机竖屏与自由小窗/左右分屏按窗口宽等比锚定 `375dp`，手机横屏按短边锚定杜绝“放大镜失真”，宽屏/平板通过 `widthIn(max = 520.dp)` 居中舒展展示，锁屏页极矮屏自动紧凑滚动。
- **冲刺区间保护 + 响铃前二次硬门禁**：日常模式与冲刺模式均严格受起止时间区间与午休免打扰约束；非测试闹钟在 `ReminderReceiver` 响铃亮屏前再次校验区间，物理杜绝半夜误响。


---

## 五、构建变体与开发避坑指南

| 变体名 | 用途 | 性能表现 | 说明 |
| :--- | :--- | :--- | :--- |
| **`fast`（强烈推荐实机用）** | 日常手机真机测试 | ⚡ **冷启 ~260ms · 120Hz 丝滑** | 全量开启 R8 内联 + 资源压缩 + ART Baseline Profile，**复用 debug 签名可直接覆盖安装不丢记录** |
| `debug` | 仅断点单步调试 | 🐢 冷启 ~1179ms（慢 4.5 倍） | 关闭 ART AOT 与代码优化，只适合接 IDE 打断点，切勿拿 `debug` 评估流畅度 |
| `release` | 对外正式发布上架 | ⚡ 极速（同 `fast`） | 需配置正式签名后导出分发 |

### 常用一条龙命令（在项目根目录执行）
```powershell
# 1. 跑开源版 JVM 核心业务单元测试
.\gradlew.bat testFossDebugUnitTest --no-daemon

# 2. 编译开源纯净实机极速包（零联网权限，仅 ~3.6 MB）
.\gradlew.bat assembleFossFast --no-daemon

# 3. 覆盖安装到已连 USB 的真机（不丢本地记录）
adb install -r -t app\build\outputs\apk\foss\fast\app-foss-fast.apk

# 4. 在真机运行全链路提醒 + 20 并发压力测试（自动清理临时测试数据）
.\gradlew.bat connectedFossDebugAndroidTest --no-daemon
```
