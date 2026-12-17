# 补天 · 七批上游功能适配 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (recommended) or executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 按已采纳的第八节顺序，在小米 13 Pro 上逐项恢复、验证七批功能，并单独交付八项重点的可复查结论。

**Architecture:** 复用 `MainModule` 分发和现有 SystemUI 插件加载器；设置端检查作用域，宿主端按真实能力选择入口。七批是可独立验收的小计划，共用同一份测试与回退规范；不引入第二套配置、常驻服务或一揽子 Hook 重写。先做实机对照，旧实现通过则只补证据；有差异才走最小修复的红绿测试。

**Tech Stack:** Android SDK 36，Java 17，Gradle Wrapper，libxposed API 101.0.1 / service 101.0.0，AndroidX Preference，JUnit 4.13.2，LSPosed。

**Spec:** [补天 · Android 16 上游适配范围与验收设计](../specs/2026-12-17-butian-upstream-design.md)；另读仓库内 [功能矩阵](../../feature-matrix.md)、[历史实机报告](../../nuwa-compatibility.md)。工作区上层《补天-上游设置对照-20261217.md》仅作索引，工作树缺此文件也能执行。

## Global Constraints

- Android 16 / API 36；Java 17；`arm64-v8a`；`com.dowdah.micustomizer`。
- 保留现有键、类型、默认值、名单方向和备份兼容性；不自动授权作用域，不自动重启。
- 关闭、接口不匹配或能力不可用时保留系统行为；每个入口独立失效，不影响宿主或相邻功能。
- 只有同一构建的实机对照和恢复记录才算通过；源码、历史记录、日志命中及单测不得替代效果验证。
- 未经本轮明确授权，不连接设备、安装、变更作用域或设置、重启、发布；不提交原有用户修改。

## Review Focus

- R1 服务断连、查询失败或旧回调晚到：未知不能当空作用域，切回首页不沿用过期结果（1.1–1.2）。
- R2 锁屏、默认渠道、通知行复用与应用名单冲突：不误跳或把一个应用的动作给另一个（1.3–1.4）。
- R3 控制中心重建、快速交替拖动和取消：旧回调不能移除新浮层、重复收起或遗留模糊（2.1–2.3）。
- R4 旋转、输入法、半途取消最近任务：尺寸不累乘，回桌面后状态栏、壁纸与模糊复原（3.1–3.3）。
- R5 多用户、分身、旋转和显式分屏：不跨用户恢复位置，通知与普通启动互不污染（7.3–7.5）。

---

## 执行索引与依赖

| 顺序 | 优先级 / 相对量 | 任务 | 本批交付 | 八项重点编号 |
|---|---|---|---|---|
| 1 | P0 小～中 | 1.1–1.5 | 作用域诊断，通知和桌面已有功能对照 | ⑧ 作用域、⑦ 通知三项 |
| 2 | P0 中 | 2.1–2.3 | 两路亮度、音量模糊、点击与松手 | ① 亮度、② 音量、④ 收起 |
| 3 | P0 中 | 3.1–3.3 | 全面屏边缘和最近任务视觉状态 | ⑤ 宽高、⑥ 模糊/状态栏/壁纸 |
| 4 | P1 中～大 | 4.1–4.5 | 列数、样式、交互、时钟、快捷磁贴 | ③ 列数 |
| 5 | P1 中 | 5.1–5.4 | Dock、文件夹、网格、图标与标题 | 复用 1.5 的失败记录 |
| 6 | P1 中 | 6.1–6.3 | 系统亮度、媒体与光标、快捷动作 | 与 2.1、3.1 交叉回归 |
| 7 | P2 大 | 7.1–7.5 | 电池条、可视化、小窗记忆和分屏 | 回归 1.4、3.3、4.3 |

顺序 1→2→3→4→5→6→7。每批完成后先按文末门槛评审。1.1 的目标映射服务于后续所有任务；2.1 的插件防重复机制用于 2.2、2.3、4.1–4.2；4.3 和 7.3 共用系统小窗请求路径。不要并行修改同一文件；只读调查、不同纯策略单测可并行，实机串行。没有设备批准时可完成独立的本地检查，不能因此将该批标为验收通过。

## 文件与接口约定（相对 `customiuizer/`）

| 路径或缩写 | 职责 |
|---|---|
| `J=app/src/main/java/name/monwf/customiuizer` | `J/MainModule.java` 是唯一宿主分发入口；`J/utils/PreferenceSync.java` 持有服务及同步线程；`J/MainFragment.java` 与 `J/PreferenceFragmentBase.java` 展示诊断 |
| `M=J/mods` | `M/SystemUI.java` 面板、磁贴、电池；`M/System.java` 通知菜单、时钟、显示、可视化、多窗口；`M/Controls.java` 输入；`M/Launcher.java` 桌面与最近任务 |
| `M/NotificationCompatibility.java`、`M/NotificationWindowPlacement.java` | 通知行、点击和下拉；只保存通知位置，不承担普通启动历史 |
| `J/utils/BatteryIndicator.java`、`J/utils/AudioVisualizer.java` | 自绘、动画、音频资源生命周期 |
| `R=app/src/main/res` | `R/xml/prefs_main.xml`、`prefs_system.xml`、`prefs_controls.xml`、`prefs_launcher.xml` 和各子页定义键；`S` 指 `R/values/strings.xml` 与 `R/values-zh-rCN/strings.xml` 两份文案 |
| `U=J/mods/utils`、`T=app/src/test/java/name/monwf/customiuizer` | 新增非 Android 策略放 `U`，设置端放 `J/utils`。下文 `+X` 表示新增 `U/X.java` 和 `T/mods/utils/XTest.java`；`+app:X` 表示新增 `J/utils/X.java` 和 `T/utils/XTest.java`。只在实际修复或新功能需要时创建，不留孤立工具类 |
| `D=docs/feature-matrix.md`、`H=docs/nuwa-compatibility.md` | 每项都修改 D 对应行、H 追加本轮记录；新功能补行，不抹掉旧版本记录 |

文中行号为工作区快照，漂移时按方法名定位。设置简写省略 `pref_key_`，本地 SharedPreferences 必须用全键；`MainModule.mPrefs` 沿用短键。`P` 指现有 `PackageReadyParam`，`F` 指 `SystemServerStartingParam`，沿用源文件 import。新增策略签名默认 `public static`，括号参数按测试排列；`null` 表示交还系统，不将其写入原生字段。除明确新增外，所有 Boolean、ListPreference、整数和应用集合沿用原 XML，不根据标题猜测取值。

## 开工检查与每项共用步骤

- [ ] **基线。** 在仓库根运行 `git status --short --branch && git rev-parse --short HEAD && git diff --stat && git diff --cached --stat`。规划快照 `android16-nuwa/e780672`；`app/build.gradle`、`M/Launcher.java`、两份 S 已有未提交修改。核实差异，保护原工作区；隔离执行时经确认为本轮基线的改动只在独立工作树复现，单独记差异，不混入功能提交。未带入桌面 `onCreate(Bundle)` 变化的版本不能用来验收 1.5。新工作树也要能读到计划及设计。
- [ ] **构建。** 校验 JDK 17、SDK 36、`app/lib/framework.jar`，运行 `./gradlew :app:testDebugUnitTest :app:assembleDebug`，要求 `BUILD SUCCESSFUL` 并核对测试报告非空。环境失败先记录，不判功能失败。保留当前可回退、同签名安装包与设置备份；debug 构建不代表可覆盖安装，签名不合绝不卸载重装。
- [ ] **经授权的设备基线。** 只用 `adb -s bac6bbc2`，先 `adb -s bac6bbc2 get-state` 期望 `device`；再确认 ROM `OS3.0.312.0.WMBCNXM`、SystemUI `16.03.251211.r`、桌面 `RELEASE-7.50.06.2593-09011655`、插件版本、模块签名和作用域。与前次不同则刷新接口证据。历史 28 版、228 项设置和 10 个作用域都是快照，不是前置常量。

以下每个任务的「红/绿/实机/提交」对应以下命令与判据；任务内给出唯一测试类、断言和提交主题，避免复制相同命令：

```bash
# 从仓库根执行。run_case 接收类名前缀，例如 run_case ScopeAudit
run_case() { ./gradlew :app:testDebugUnitTest --tests "name.monwf.customiuizer.*.${1}Test" --rerun-tasks; }
```

1. **已有实现优先**：先执行该任务的实机用例，旧版全部通过则只交 D/H 的回归记录，跳过策略类和改码，不用伪造红测。若接口证据或对照失败，按下列复现断言写 `@Test public void 方法名()`，JUnit 4 静态导入 `Assert.*`；下文给出方法名和方法体核心断言。新增功能直接走红绿。
2. **红**：执行任务的 `run_case X`，预期在所列断言失败，或新类/方法缺失导致 `cannot find symbol`；依赖失败、零测试和设备缺席都不是红测。**绿**：重跑同一命令再运行 `./gradlew :app:assembleDebug`，均 `BUILD SUCCESSFUL`，在 `app/build/test-results/testDebugUnitTest/` 确认目标用例存在且零失败。反射对象不放本地 JVM 测试。若前一项仅验收、未引入策略类，后续只调用已存在的接口；确需该策略时在首次消费任务同时补前项定义及红绿测试。对未生成的前项测试类，改跑其原实机用例，不把零测试算作通过。
3. **实机**：同一候选构建、相同条件，先关/默认 A → 开/非默认 B → 恢复 A，每次核实远程回读和宿主是否需重载。拍摄脱敏对照或记录可重复读数。H 使用 `任务/键｜版本与 SHA-256｜作用域和重载｜A/B/恢复｜证据编号｜通过/失败/阻塞/待实机｜下一步`；不落通知正文、应用隐私列表、音频或完整日志。需测试应用、真实物理输入或重启时先与用户安排。
4. **提交**：执行 `git diff --check`；对本任务 Files 里的新文件逐个 `git add -- <准确路径>`，对已有文件及 D/H 用 `git add -p -- <准确路径>`；`git diff --cached --check && git diff --cached --stat` 确认只含本任务，再 `git commit -m '任务中所列主题'`。只验收时改用 `test: record <任务号> device comparison`。禁止 `git add .`、覆盖原改动或代用户推送。

## 第一批 · P0 作用域与现有功能验收

### Task 1.1：⑧ 从真实作用域计算缺项

**Files:** `+app:ScopeAudit`；修改 `J/utils/PreferenceSync.java:40–99`、`app/src/main/resources/META-INF/xposed/scope.list`；对照 `J/MainModule.java:110–176,226–238,279–350,440–442,548–599,618–706`。

**Interfaces:** 输入 `Map<String,?>` 全键、服务返回的包集合、当前输入法包名；输出 `ScopeAudit.check(Map<String,?> prefs, Set<String> granted, String ime): Map<String,Set<String>>`（缺失包→全键），`granted==null` 返回未知 `null`。`ScopeAudit.targets(Map<String,?> prefs,String ime): Map<String,Set<String>>` 返回启用项所需目标；`PreferenceSync.refreshScope(): void`、`scope(): LiveData<ScopeAudit.Snapshot>`，`Snapshot(long generation, boolean known, Map<String,Set<String>> missing)`。

- [ ] 写 `ScopeAuditTest.missingIsNotUnknown`：`var p=Map.of("pref_key_various_appdetails",true,"pref_key_various_installappinfo",true); assertNull(ScopeAudit.check(p,null,null)); assertEquals(2,ScopeAudit.check(p,Set.of(),null).size()); assertEquals(Set.of("com.miui.packageinstaller"),ScopeAudit.check(p,Set.of("com.miui.securitycenter"),null).keySet());` 再测全五键得到两组 4+1、全部关闭为空、一个功能缺两个目标、服务断开后迟到快照作废（R1）。
- [ ] 红：`run_case ScopeAudit`。
- [ ] 按 `MainModule` 条件登记：`various_appdetails/show_battery_temperature/disable_dock_suggest/hide_report_ondetails`（四个均带 `various_`）→ `com.miui.securitycenter`；`various_installappinfo` → `com.miui.packageinstaller`。两包加入推荐列表，推荐不等于已勾选。通知/面板/电池/可视化→`com.android.systemui`，桌面/返回/最近→`com.miui.home`，桌面解锁壁纸另需 `com.miui.miwallpaper`；系统亮度/硬键/分享→`system`，分屏另需桌面、长按磁贴小窗另需 SystemUI，媒体另列选中播放器，光标核对当前支持的输入法和前台跟踪所需 SystemUI。子项不独立触发，按各任务默认值过滤；无法判定动态目标提示待核对，不宣称全量覆盖。
- [ ] 在现有 worker 内核实 service 101.0.0 的实际只读作用域接口和返回集合，按绑定代次发布不可变快照；接口不可用/异常/断开均未知，不从推荐列表、日志或同步状态猜。不得读取管理器私有数据库或调用申请授权方法。
- [ ] 绿：`run_case ScopeAudit`；加跑 `run_case PreferenceSync`，确保不改变远程提交与回读。
- [ ] 实机：对照管理器实际选择；复现五键样例时只比较缺项，能否临时改勾选由用户决定。服务断连不得显示「缺失全部」。
- [ ] 提交：`feat: check active preferences against LSPosed scope`。

### Task 1.2：⑧ 首页摘要与设置页目标提示

**Files:** `+app:ScopeHint`；改 `J/MainFragment.java:89–121`、`J/PreferenceFragmentBase.java`、`R/xml/prefs_main.xml`、S。

**Interfaces:** 消费 1.1 的 `scope()`、`refreshScope()`；新增 `ScopeHint.action(boolean known,Set<String> missing): String` 返回 `UNKNOWN/NONE/APP/SYSTEM`，`ScopeHint.accept(long current,long incoming): boolean`。

- [ ] 写 `ScopeHintTest.staleAndRestart`：`assertFalse(ScopeHint.accept(3,2)); assertEquals("UNKNOWN",ScopeHint.action(false,Set.of())); assertEquals("SYSTEM",ScopeHint.action(true,Set.of("system","com.miui.home"))); assertEquals("APP",ScopeHint.action(true,Set.of("com.miui.home"))); assertEquals("NONE",ScopeHint.action(true,Set.of()));`（R1）。
- [ ] 红：`run_case ScopeHint`。
- [ ] `onResume()`、服务重绑和设置变化刷新；按视图生命周期观察，首页显示「缺少作用域：手机管家（4 项）、应用包安装器（1 项）」并列功能名；断连用「暂时无法读取作用域」，无缺项只说「已检查的功能未发现缺失」。设置页按键旁列所需应用和「重新启动目标应用」或「需重启系统」；保留动态摘要、搜索和同步提示。非持久化提示不进备份。已关闭项的目标说明从同一注册表获取，不能从缺失集合反推。
- [ ] 绿：`run_case ScopeHint`；加跑 `run_case PreferenceBackup`。
- [ ] 实机：从管理器返回、旋转、切换语言、关闭一项、恢复备份；数量去重，应用和系统提示不互相覆盖，点提示不改权限。
- [ ] 提交：`feat: explain missing scope on home and preference pages`。

### Task 1.3：⑦ 扩展通知菜单与长按直达渠道

**Files:** `M/System.java:1470,3407`、`M/NotificationCompatibility.java`，必要时 `+ChannelTarget`。

**Interfaces:** 保留 `NotificationRowMenuHook(P)`、`NotificationChannelSettingsHook(P)`；`ChannelTarget.direct(boolean locked,String pkg,String channel): boolean`。

- [ ] 写 `ChannelTargetTest.validChannelOnly`：`assertTrue(ChannelTarget.direct(false,"app.a","news")); assertFalse(ChannelTarget.direct(true,"app.a","news")); assertFalse(ChannelTarget.direct(false,"app.a","miscellaneous")); assertFalse(ChannelTarget.direct(false,"app.a",null));`（R2）。
- [ ] 红：`run_case ChannelTarget`。
- [ ] `system_notifrowmenu` 与 `system_notifchannelsettings` 独立；在行绑定更新后读取当前包、用户和渠道。标准 `ACTION_CHANNEL_NOTIFICATION_SETTINGS` 带包和渠道，仅成功后收起；空行、默认渠道或目标不可达不接管，锁屏保留系统限制。
- [ ] 绿：`run_case ChannelTarget`。
- [ ] 实机：同一测试应用两渠道与另一应用交替，四种开关组合；长按→信息进入正确渠道，扩展菜单的详情、小窗和强行停止逐项验证，后者仅经授权用于可丢弃测试应用；复用行无重复、无串包，旧重要性设置仍可保存。
- [ ] 提交：`fix: keep notification actions bound to the current row`。

### Task 1.4：⑦ 悬浮展开、下拉小窗与通知位置

**Files:** `M/NotificationCompatibility.java:35–205`、`M/NotificationWindowPlacement.java:31–136`、`+PopupRule`；回归 `T/mods/utils/NotificationLaunchScopeTest.java`、`WindowBoundsTest.java`。

**Interfaces:** `PopupRule.expand(int mode,boolean listed): boolean`；`PopupRule.swipe(boolean enabled,boolean blocked,boolean listed): String` 返回 `NATIVE/DENY/ALLOW`。复用 `NotificationLaunchScope<T>.duringLaunch(String,T,Launch)`、`take(String)` 与 `WindowBounds.decode(String)`。

- [ ] 写 `PopupRuleTest.denyWins`：`assertTrue(PopupRule.expand(2,false)); assertTrue(PopupRule.expand(3,true)); assertFalse(PopupRule.expand(1,true)); assertEquals("DENY",PopupRule.swipe(true,true,true)); assertEquals("NATIVE",PopupRule.swipe(true,false,false)); assertEquals("ALLOW",PopupRule.swipe(true,false,true));`（R2）。
- [ ] 红：`run_case PopupRule`。
- [ ] 分离 `system_expandnotifs`、`system_expandheadups`、`system_betterpopups_allowfloat` 和 `system_notify_openinfw`；点击名单按 `in_whitelist == listed`，下拉黑名单优先。`system_fw_remember_notification_window` 单独开关，保留按创建用户、包、方向的主屏位置，不因开启记忆强制全屏通知变小窗。
- [ ] 绿：`run_case PopupRule && run_case NotificationLaunchScope && run_case WindowBounds`。
- [ ] 实机：真实普通与悬浮通知各测试名单内外、锁屏、下拉取消、点击与下拉；横竖屏分别拖至不同位置，关窗重开、旋转后重开，比较同方向左上角及系统夹取边界。关闭记忆后由系统定位。
- [ ] 提交：`fix: isolate heads-up gestures and notification placement`。

### Task 1.5：桌面动作、隐私列表与布局基线

**Files:** `M/Launcher.java:67,561,808,1069,1283,1624`、`J/MainModule.java:658–706`、必要时 `+LauncherConfig`。

**Interfaces:** 保持 `setupLauncher(P)`、`PrivacyFolderHook(P)`；`LauncherConfig.accept(boolean trusted,String kind,int user): boolean` 控制当前已验证用户的配置消息，`trusted` 由实际发件身份及用户校验产生。

- [ ] 写 `LauncherConfigTest.onlyExpectedConfig`：`assertFalse(LauncherConfig.accept(false,"privacy_change",0)); assertTrue(LauncherConfig.accept(true,"privacy",0)); assertFalse(LauncherConfig.accept(true,"other",0)); assertFalse(LauncherConfig.accept(true,"privacy_change",-1));`。
- [ ] 红：`run_case LauncherConfig`。
- [ ] 核对已有 `onCreate(Bundle)` 改动；仅在故障时补齐与销毁配对的注册、去重、可信来源与有效用户校验。不得扩大导出面或用包名字符串自证身份。保留系统隐私鉴权。动作修复限 `HomescreenSwipesHook(P)`、`LauncherDoubleTapHook(P)` 的失败路径，布局归 5.1/5.2。
- [ ] 绿：`run_case LauncherConfig`。
- [ ] 实机：单指上/下、双指上/下分别只触发选定动作；双击截图核对新文件而非广播。用测试应用隐藏→列表刷新→恢复，禁用/允许手势、桌面重建两次，确认不重复响应。另记录文件夹 3/4 列与全宽、Dock 原上限及多加一枚图标的实际结果，失败项附第五批编号。
- [ ] 提交：`fix: preserve launcher actions and configuration across recreation`。

## 第二批 · P0 面板

### Task 2.1：① 主、副亮度百分比

**Files:** `M/SystemUI.java:1890–1936,3585–3656`、`J/MainModule.java:390`、`+SliderReadout`；对照 `R/xml/prefs_system.xml:766–791`。

**Interfaces:** `SliderReadout.percent(int gamma,int max): Integer`、`SliderReadout.owns(long active,long event): boolean`；`SystemUI.installPanelFeature(ClassLoader loader,String feature,Runnable install): void`，按加载器和功能标识防重复，失败隔离且不记作已装。

- [ ] 写 `SliderReadoutTest.progressAndStaleStop`：`assertEquals(Integer.valueOf(49),SliderReadout.percent(499,1000)); assertEquals(Integer.valueOf(100),SliderReadout.percent(1001,1000)); assertEquals(Integer.valueOf(0),SliderReadout.percent(-1,1000)); assertNull(SliderReadout.percent(1,0)); assertFalse(SliderReadout.owns(2,1));`（R3）。
- [ ] 红：`run_case SliderReadout`。
- [ ] `system_showpct` 下分别安装 `BrightnessSliderController$seekBarListener$1`、`BrightnessPanelSliderDelegate$seekBarListener$1`，只有副入口不匹配才探测旧 Controller。用当前 SeekBar 的已附着根容器取代 `PluginComponentFactory`；校验 `MiuiBrightnessController.onChanged` 参数与 `GAMMA_SPACE_MAX` 后按整数截断。对齐 `system_showpct_top` XML 默认 26 dp、范围 0–50，原 28 回退不得影响音量。结束、取消、detach 只移除本轮浮层，失效加载器不得被强引用。
- [ ] 绿：`run_case SliderReadout`。
- [ ] 实机：主副分别拖低/中/高，比较实际 gamma，不要求自动亮度传感器输出等于百分比。上边距 0/26/50、旋转、取消、快速切音量、重开插件；每次只有一个读数，松手消失，音量百分比和步数不受影响。
- [ ] 提交：`fix: attach brightness readouts to both active sliders`。

### Task 2.2：② 音量折叠、展开模糊和过渡

**Files:** `M/SystemUI.java:1840–1896,3657`、`+VolumeBlur`。

**Interfaces:** 复用 2.1 安装函数；`VolumeBlur.ratio(boolean expanded,int collapsed,int open): Float`，0 为该态默认而不是强制清零。

- [ ] 写 `VolumeBlurTest.independentDefaults`：`assertNull(VolumeBlur.ratio(false,0,80)); assertEquals(.8f,VolumeBlur.ratio(true,20,80),.001f); assertEquals(.2f,VolumeBlur.ratio(false,20,0),.001f); assertNull(VolumeBlur.ratio(true,20,0));`。
- [ ] 红：`run_case VolumeBlur`。
- [ ] 保留 `system_volumeblur_collapsed/expanded` 各 0–100。先核对 `VolumePanelViewController.showH(int)`、`mExpanded`、实际窗口和展开/消失回调；只在找全生命周期和可用模糊接口后接入，从当前值过渡到目标值，取消旧动画、恢复原窗口属性，避免影响焦点。旧 `MiuiVolumeDialogImpl` 只在完整匹配时备用。观察器核对带 `pref_key_` 的原始变更键；从双 0 首次开启时验证是否需重载宿主。没有模糊能力不得用变暗冒充。
- [ ] 绿：`run_case VolumeBlur`。
- [ ] 实机：0/0、20/0、0/80、20/80，快速折叠展开、关闭中旋转、按音量键再开、切换深浅色，确认两态不同、无残影或触摸阻塞，百分比仍可用（R3）。
- [ ] 提交：`fix: restore per-state volume panel blur`。

### Task 2.3：④ 点击磁贴、亮度和音量松手独立收起

**Files:** `M/SystemUI.java:1933,2483–2499,3940–3955`、`J/MainModule.java:441`、`+CollapseRule`。

**Interfaces:** `CollapseRule.tile(int state,String spec): boolean`、`CollapseRule.stop(boolean tracking,boolean cancelled,boolean consumed): boolean`；复用 2.1 的安装与会话归属判断。

- [ ] 写 `CollapseRuleTest.onceOnly`：`assertFalse(CollapseRule.tile(0,"wifi")); assertFalse(CollapseRule.tile(2,"edit")); assertTrue(CollapseRule.tile(1,"torch")); assertTrue(CollapseRule.stop(true,false,false)); assertFalse(CollapseRule.stop(true,true,false)); assertFalse(CollapseRule.stop(true,false,true));`（R3）。
- [ ] 红：`run_case CollapseRule`。
- [ ] 保留 `system_cc_collapse_after_clicked` 单键，分别走 `CollapseCCAfterClickHook(P)` 与 `CollpaseCCAfterStopSlideHook(ClassLoader)`。优先按精确无参签名解析 `provideQSHost()`，核实静态/实例接收者；旧签名仅明确匹配才使用。当前拖动正常结束、移除读数后才收起一次；不可用、编辑、长按、未拖动或取消不收起。
- [ ] 绿：`run_case CollapseRule`。
- [ ] 实机：开关两态分别测普通/编辑/不可用磁贴、长按、主副亮度、控制中心音量、滑出取消。调节先完成，面板后消失；独立音量弹窗不受控制中心收起逻辑影响。
- [ ] 提交：`fix: collapse control center once per completed interaction`。

## 第三批 · P0 返回与最近任务

### Task 3.1：⑤ 返回手势宽高

**Files:** `M/Controls.java:612–673`、`J/MainModule.java:685–686`、`+BackArea`。

**Interfaces:** `BackArea.width(int nativePx,int percent): int`、`BackArea.height(int screenW,int screenH,int rotation,int percent): int`；输入是本次系统未缩放尺寸。

- [ ] 写 `BackAreaTest.rotationAndNativeBase`：`assertEquals(36,BackArea.width(24,150)); assertEquals(24,BackArea.width(24,100)); assertEquals(1800,BackArea.height(1080,2400,0,75)); assertEquals(810,BackArea.height(1080,2400,1,75));` 再覆盖 2/3 方向与 20/95、400 边界（R4）。
- [ ] 红：`run_case BackArea`。
- [ ] `GestureStubView.initScreenSizeAndDensity()` 优先、`(int)` 备用，二选一；在 `setSize(int)` 不对已调整的值二次放大。`controls_fsg_width` 100–400 步长 50，`controls_fsg_coverage` 20–95 步长 5，100/60 各自默认不接管。高度首选 `updateGestureTouchHeight()`，否则 `getGestureStubWindowParam()`，先确认屏幕宽高是否随旋转交换。
- [ ] 绿：`run_case BackArea`。
- [ ] 实机：左右边缘，宽高单改、组合，输入法开关、竖横竖连续两轮；记录起点刚内/刚外的命中及普通横滑，不得越转越宽或吞输入。
- [ ] 提交：`fix: rescale native back gesture bounds once`。

### Task 3.2：⑥ 桌面及最近任务禁用壁纸缩放

**Files:** `M/Launcher.java:1496–1523`、`J/MainModule.java:251–252,689`、`+WallpaperZoom`。

**Interfaces:** `WallpaperZoom.suppress(boolean desktop,boolean recents,boolean inOverview): boolean`；`DisableLauncherWallpaperScale(P)` 与 `DisableUnlockWallpaperScale(P)` 仍为两个进程入口。

- [ ] 写 `WallpaperZoomTest.onlyRequestedStates`：`assertFalse(WallpaperZoom.suppress(false,true,false)); assertTrue(WallpaperZoom.suppress(false,true,true)); assertTrue(WallpaperZoom.suppress(true,false,false)); assertTrue(WallpaperZoom.suppress(true,false,true)); assertFalse(WallpaperZoom.suppress(false,false,true));` 按原桌面全局语义，最近任务单开只限对应状态。
- [ ] 红：`run_case WallpaperZoom`。
- [ ] 给旧 `WallpaperZoomManagerKt` 空值保护；核对当前桌面进入/离开 Overview 与壁纸缩放写入点，记录实际类、方法、参数和调用栈所属状态后才注册。优先改本次缩放请求而非改全局布尔；确需临时值时恢复原值而非写死 true。缺入口只停用对应路径；`launcher_disable_wallpaperscale` 另查壁纸进程解锁动画，不能用 `system_other_wallpaper_scale` 代替。
- [ ] 绿：`run_case WallpaperZoom`。
- [ ] 实机：桌面与 `system_recents_disable_wallpaperscale` 的四组合，解锁、打开应用、进入最近、滑到一半取消、返回桌面；同壁纸参照点对比，亮度遮罩与缩放分别记录（R4）。
- [ ] 提交：`fix: scope wallpaper zoom changes to launcher transitions`。

### Task 3.3：⑥ 最近任务状态栏与模糊

**Files:** `M/Launcher.java:1300–1339,1525–1528`、`J/MainModule.java:684,690`、`+OverviewStyle`。

**Interfaces:** `OverviewStyle.blur(int percent,boolean overview): Float`、`OverviewStyle.hide(boolean enabled,boolean overview): boolean`。

- [ ] 写 `OverviewStyleTest.restoreAfterCancel`：`assertNull(OverviewStyle.blur(100,true)); assertEquals(0f,OverviewStyle.blur(0,true),0f); assertEquals(.5f,OverviewStyle.blur(50,true),0f); assertNull(OverviewStyle.blur(50,false)); assertFalse(OverviewStyle.hide(true,false)); assertTrue(OverviewStyle.hide(true,true));`（R4）。
- [ ] 红：`run_case OverviewStyle`。
- [ ] `system_recents_hide_statusbar` 核实 `DeviceConfig.keepStatusBarShowingForBetterPerformance` 和新版状态切换点，不硬找旧 `DeviceLevelUtils`。`system_recents_blur` 默认 100 直通；分别核对 `fastBlurWhenEnterRecents`、`fastBlurWhenGestureResetTaskView` 与 `fastBlur` 的具体重载。用一次调用范围代替不受约束的静态标记，异常/取消也清理。
- [ ] 绿：`run_case OverviewStyle`。
- [ ] 实机：手势与桌面动作两入口，0/50/100 × 隐藏开关，进入、取消、切应用、旋转、退出；和 3.2 一起打开复测。状态栏恢复双排、时钟和移动信号槽位，其他弹层模糊不变。
- [ ] 提交：`fix: isolate recents blur and status bar transitions`。

## 第四批 · P1 控制中心增强

### Task 4.1：③ 4/5/6 列与磁贴尺寸

**Files:** `M/SystemUI.java:1912,2185–2431`、`+TileGrid`；核对 `R/xml/prefs_system.xml:766–774`。

**Interfaces:** `TileGrid.scale(int cols): float`，仅 5/6 为 `4f/cols`，4 或非法值按 1；`TileGrid.iconDp(int cols): float`、`TileGrid.rowDp(int cols): float` 提供 68×比例、85×比例+1 的候选尺寸。

- [ ] 写 `TileGridTest.columnsStayAligned`：`assertEquals(1f,TileGrid.scale(4),0f); assertEquals(54.4f,TileGrid.iconDp(5),.01f); assertEquals(57.67f,TileGrid.rowDp(6),.01f); assertEquals(1f,TileGrid.scale(0),0f);`。
- [ ] 红：`run_case TileGrid`。
- [ ] `system_ccgridcolumns` 为 4 时不接管。通过 2.1 按加载器安装；对 `QSTileItemIconView.updateIconSize`、`QSTileItemView.updateContainerHeight`、`MainPanelController.setUseSeparatedPanels`、`MainPanelContentDistributor.distributePanels`、`MainPanelAdapter` 和 `GridLayoutManager` 一起核对可用宽度、跨列和分页。普通磁贴调整一次，卡片不套图标缩放；关键组件不齐不做半套布局。
- [ ] 绿：`run_case TileGrid`。
- [ ] 实机：4→5→6→4，竖屏、横屏分栏，各数一整行；多页末行、编辑拖放、重开、加大系统字体。对比可见数量、标签裁剪、点击区域和顺序；编辑按钮隐藏需先关闭再测编辑。
- [ ] 提交：`fix: coordinate control center grid and tile geometry`。

### Task 4.2：磁贴圆角、颜色和大卡片

**Files:** `M/SystemUI.java:1903–1931,2432–2481,2581`、`+TileStyle`；对照 `R/xml/prefs_system_controlcenter_themestyle.xml`。

**Interfaces:** `TileStyle.radiusDp(int cols): float` 复用 4.1 比例；`TileStyle.cards(List<String> nativeSpecs,boolean enabled): List<String>` 保序去重。

- [ ] 写 `TileStyleTest.keepNativeCards`：`assertEquals(16f,TileStyle.radiusDp(5),.01f); assertEquals(List.of("wifi","cell","bt","flashlight"),TileStyle.cards(List.of("wifi","cell","bt"),true)); assertEquals(List.of("wifi"),TileStyle.cards(List.of("wifi"),false));`。
- [ ] 红：`run_case TileStyle`。
- [ ] `system_cc_tile_roundedrect` 按 20 dp × 比例，`system_cc_btandtorch_ascard` 保留系统已有卡片。`system_cc_tile_enabled_color`、`system_cc_card_enabled_color`、`system_cc_slider_color_enable` 分开核对当前主题资源，背景、图标、主副文字和进度按原子键应用；更新主题后重取资源，避免共享 Drawable 串色。
- [ ] 绿：`run_case TileStyle && run_case TileGrid`。
- [ ] 实机：4/6 列各测开、关、不可用三态，深浅主题切换；蓝牙、手电筒与原有 Wi-Fi/移动卡片均不重复，文字可读；滑条颜色不改变读数及自动收起。
- [ ] 提交：`fix: preserve tile styling across theme and grid changes`。

### Task 4.3：磁贴振动、长按小窗与点击互斥

**Files:** `M/System.java:1443–1458,3242–3354`、`M/SystemUI.java:3912–3955`、`J/MainModule.java:127,440–442`、`+TileAction`。

**Interfaces:** `TileAction.haptic(int mode,int state,boolean systemOn,boolean ignore): int` 返回 0/2/3；长按使用原 `LongClickTileOpenInFreeFormHook(P)` 及 `OpenAppInFreeFormHook(F)`，不复用普通点击收起。

- [ ] 写 `TileActionTest.honorHapticSetting`：`assertEquals(0,TileAction.haptic(2,1,false,false)); assertEquals(2,TileAction.haptic(2,1,false,true)); assertEquals(3,TileAction.haptic(3,2,true,false)); assertEquals(0,TileAction.haptic(3,0,true,true));`。
- [ ] 红：`run_case TileAction`。
- [ ] `system_qshaptics` 字符串 1 默认、2 轻、3 强，`system_qshaptics_ignore` 只作用于本动作。`system_cc_freeform_when_longclick` 在 SystemUI 与 `system` 同时到位时才尝试受支持的设置页；请求绑定本次用户、目标和启动，成功或失败都清理。不支持时保留原长按。
- [ ] 绿：`run_case TileAction && run_case CollapseRule`。
- [ ] 实机：系统振动开关×忽略选项，轻/强分别触感确认；点击、长按、长按取消、不可用磁贴及连续两次不同目标。检查不重复振动、不提前收起，下一次普通启动不变小窗。
- [ ] 提交：`fix: separate quick tile clicks and long presses`。

### Task 4.4：大时钟、日期及字体

**Files:** `M/System.java:754–1060`、`J/MainModule.java:318–336`、`+PanelClock`；对照 `R/xml/prefs_system_controlcenter_clock.xml`。

**Interfaces:** `PanelClock.pattern(String view,boolean tweak,String time,String date): String`，只服务 `ccClock` 与 `ccDate`。

- [ ] 写 `PanelClockTest.neverStyleStatusClock`：`assertEquals("HH:mm",PanelClock.pattern("ccClock",true,"HH:mm","MM-dd")); assertEquals("MM-dd",PanelClock.pattern("ccDate",false,"","MM-dd")); assertNull(PanelClock.pattern("clock",true,"HH:mm","")); assertNull(PanelClock.pattern("ccClock",true,"",""));`。
- [ ] 红：`run_case PanelClock`。
- [ ] 在现有控件识别和重排回调处理 `system_cc_clocktweak`、`system_cc_clock_customformat`、字号 9 默认、偏移原值减 10、居中、系统字体及禁用假时钟动画；`system_cc_hidedate` 优先于 `system_cc_dateformat`，格式交原日历处理，非法格式退回原文。不得改通知抽屉或状态栏时钟。
- [ ] 绿：`run_case PanelClock`。
- [ ] 实机：系统/自定义、12/24 小时、日期隐藏后恢复、中英文、字号和偏移、旋转及重新展开；与运营商、步数对照不重叠，状态栏显秒正常。
- [ ] 提交：`fix: apply clock and date formats only in control center`。

### Task 4.5：5G、刷新频率、时间悬浮窗磁贴

**Files:** `M/SystemUI.java:621–870`、`J/MainModule.java:295–300`、`+CustomTiles`。

**Interfaces:** `CustomTiles.merge(List<String> stock,boolean fiveG,boolean fps,boolean time): List<String>`，沿用 `custom_5G`、`custom_FPS`、`custom_floatingtime`。

- [ ] 写 `CustomTilesTest.uniqueAfterReload`：`var one=CustomTiles.merge(List.of("wifi","custom_5G"),true,true,true); assertEquals(List.of("wifi","custom_5G","custom_FPS","custom_floatingtime"),one); assertEquals(one,CustomTiles.merge(one,true,true,true));`。
- [ ] 红：`run_case CustomTiles`。
- [ ] `AddCustomTileHook(P)` 对 `system_fivegtile`、`system_cc_fpstile`、`system_cc_floatingtimetile` 分别核实能力、注册、监听、状态更新及停止监听。5G 读取用户开关而非当前信号；FPS 先核实当前显示服务实际含义，不重放未确认的旧事务；时间读取当前用户 `miui_time_floating_window`。不可用时不伪造成功。
- [ ] 绿：`run_case CustomTiles`。
- [ ] 实机：分别添加、移除、重开、外部改动后读回；验证用作模板的 NFC 磁贴未串用图标、状态或监听器。FPS 以实际屏幕效果和状态为准，不把显示数字当作修改刷新率。5G 切换需单独同意，记录并恢复原网络偏好，未授权标阻塞。
- [ ] 提交：`fix: reconcile custom tile registration and real state`。

## 第五批 · P1 桌面布局

### Task 5.1：Dock 容量、高度、底距和标题

**Files:** `M/Launcher.java:1126–1153,1283–1298`、`J/MainModule.java:627–633,682`、`+DockLayout`。

**Interfaces:** `DockLayout.limit(int nativeMax,boolean unlock): int`、`DockLayout.height(int stored): Integer`，空值交系统。

- [ ] 写 `DockLayoutTest.keepLargerNativeLimit`：`assertEquals(7,DockLayout.limit(5,true)); assertEquals(8,DockLayout.limit(8,true)); assertEquals(5,DockLayout.limit(5,false)); assertNull(DockLayout.height(60)); assertEquals(Integer.valueOf(80),DockLayout.height(80));`。
- [ ] 红：`run_case DockLayout`。
- [ ] 用 1.5 证据核对 `calHotseatMaxCount/getHotseatMaxCount` 二选一，`launcher_unlockhotseat` 取原生与 7 的较大值；`launcher_dock_height` 60–120 步长 2、`launcher_dock_bottommargin` 0–40、`launcher_docktitles` 单独生效。按密度转换一次，不写布局数据库。
- [ ] 绿：`run_case DockLayout`。
- [ ] 实机：先备份布局，实际拖入至 7 枚或原生更高上限，重启桌面后检查；高度 80、底距 10、显示标题，验证手势区可用。先移回多余的测试图标再恢复上限，验证没有丢失。
- [ ] 提交：`fix: honor hotseat sizing and native capacity`。

### Task 5.2：文件夹列数、全宽、启动后关闭

**Files:** `M/Launcher.java:450,777–885,1340–1355`、`J/MainModule.java:669–671,683,704`、`+FolderLayout`。

**Interfaces:** `FolderLayout.columns(int stored,int nativeCols): int`、`FolderLayout.rows(int count,int columns): int`。

- [ ] 写 `FolderLayoutTest.partialLastRow`：`assertEquals(4,FolderLayout.columns(3,4)); assertEquals(6,FolderLayout.columns(6,3)); assertEquals(3,FolderLayout.rows(13,6)); assertEquals(0,FolderLayout.rows(0,4));`。
- [ ] 红：`run_case FolderLayout`。
- [ ] `launcher_folder_cols` 的 3 是默认，不硬改原生。4/5/6 需联动网格、分页和命中位置；`launcher_folderwidth` 独立。`launcher_closefolders` 按原枚举分别覆盖普通图标与长按快捷方式，不能关闭无关抽屉。
- [ ] 绿：`run_case FolderLayout`。
- [ ] 实机：同一个 13 图标文件夹，默认→4→5→6，宽度两态；末行点击、拖放、旋转、启动后返回、取消长按，实际数列和核对顺序。关闭 1.5 遗留记录。
- [ ] 提交：`fix: keep folder geometry and launch behavior consistent`。

### Task 5.3：网格边距、小部件、滚动与页面指示器

**Files:** `M/Launcher.java:632,679,1114–1125,1154–1200,1589`、`J/MainModule.java:621–626,678,692,699,705`、`+WorkspaceSpacing`。

**Interfaces:** `WorkspaceSpacing.dp(int stored): Integer`；0 是默认，其余减 21，仅用于对应三个偏移键。

- [ ] 写 `WorkspaceSpacingTest.zeroIsNotMinusTwentyOne`：`assertNull(WorkspaceSpacing.dp(0)); assertEquals(Integer.valueOf(-20),WorkspaceSpacing.dp(1)); assertEquals(Integer.valueOf(0),WorkspaceSpacing.dp(21)); assertEquals(Integer.valueOf(20),WorkspaceSpacing.dp(41));`。
- [ ] 红：`run_case WorkspaceSpacing`。
- [ ] `launcher_horizmargin`、`launcher_topmargin`、`launcher_horizwidgetmargin` 分开核对真正在用的资源或布局计算。复核 `system_resizablewidgets`、`launcher_infinitescroll`、`launcher_hideseekpoints` 和已有指示器高度、上边距逻辑。保留注释掉的 `launcher_unlockgrids` 现状。
- [ ] 绿：`run_case WorkspaceSpacing`。
- [ ] 实机：边距负/零/正，普通与可调整小部件、两页首尾循环、单页、隐藏指示器与恢复；触摸不偏移，退出编辑及桌面重建后布局不乱，负一屏仍可达。
- [ ] 提交：`fix: respect workspace spacing and page navigation settings`。

### Task 5.4：图标大小、自定义应用标题

**Files:** `M/Launcher.java:355–399,886–1068`、`J/MainModule.java:672–676`、`+ShortcutStyle`。

**Interfaces:** `ShortcutStyle.scale(int stored): float`、`ShortcutStyle.key(String pkg,String activity,int userHash): String` 保持原短键格式。

- [ ] 写 `ShortcutStyleTest.keepUserAndAreaScale`：`assertEquals(1f,ShortcutStyle.scale(45),0f); assertEquals(1.2f,ShortcutStyle.scale(144),.001f); assertEquals("launcher_renameapps_list:p|A|999",ShortcutStyle.key("p","A",999)); assertNotEquals(ShortcutStyle.key("p","A",0),ShortcutStyle.key("p","A",999));`。
- [ ] 红：`run_case ShortcutStyle`。
- [ ] `launcher_iconscale` 的 45 直通，其他有效值沿用 `sqrt(stored/100f)`，不重复缩放。`launcher_titlefontsize` 5 默认，`launcher_titletopmargin` 0 默认、其他减 11；`launcher_renameapps` 按包、Activity 和用户恢复标题，空值退原名。
- [ ] 绿：`run_case ShortcutStyle`。
- [ ] 实机：用可选档 45/50/100/145/200 检查桌面、Dock、文件夹、角标和点按；长中文标题、分身、清空改名、重载后互不串名。回测 5.1–5.3 组合。
- [ ] 提交：`fix: preserve shortcut scale and per-user labels`。

## 第六批 · P1 系统亮度与实体按键

### Task 6.1：自动亮度上下限与熄屏重置

**Files:** `M/System.java:1160–1235`、`J/MainModule.java:148–149`、`+AutoRange`；核对 `R/xml/prefs_system_autobrightness.xml`。

**Interfaces:** `AutoRange.limit(float value,Float min,Float max): float` 只接收已转换的线性值；`AutoRange.reset(boolean auto,boolean reportOnly,int previous,int next): boolean`。

- [ ] 写 `AutoRangeTest.preserveSentinelAndOffEdge`：`assertEquals(.25f,AutoRange.limit(.1f,.25f,null),0f); assertEquals(.75f,AutoRange.limit(.9f,null,.75f),0f); assertEquals(-1f,AutoRange.limit(-1f,.25f,.75f),0f); assertEquals(.4f,AutoRange.limit(.4f,.8f,.2f),0f); assertTrue(AutoRange.reset(true,false,2,1)); assertFalse(AutoRange.reset(true,true,2,1)); assertFalse(AutoRange.reset(true,false,1,1));`。
- [ ] 红：`run_case AutoRange`。
- [ ] `system_autobrightness` 配 `limitmin/min`、`limitmax/max`，默认 25/75%，先经 ROM `convertGammaToLinearFloat` 和有效亮度边界换算。核实两个 `clampScreenBrightness(float)` 与 `updateAlpha`；自动模式才应用，矛盾区间、NaN、无有效边界时保留原值。`system_autobrightness_reset_when_screenoff` 仅在 `setScreenState(int,int,boolean)` 真正切到 OFF 时清除手调偏移，不改手动模式。
- [ ] 绿：`run_case AutoRange && run_case SliderReadout`。
- [ ] 实机：暗→亮→暗，单下限、单上限、双限、禁用；核对换算后的显示读数，不用主观亮度或滑条数字代替。熄屏重置独立于范围总开关；旧实现只发送 Handler 消息 255，先核实当前框架接收语义，不凭发送成功认定重置。自动模式手调后熄屏/点亮，对照手动模式与重复 OFF，保留系统保护和原始亮度设置。
- [ ] 提交：`fix: constrain automatic brightness without changing manual mode`。

### Task 6.2：音量键长按媒体与输入法光标

**Files:** `M/Controls.java:172–300`、`J/MainModule.java:169–170,226–236,287,640–652`、`+VolumeKey`。

**Interfaces:** `VolumeKey.cursor(boolean up,boolean reverse,boolean shown,boolean excluded): int` 返回 −1 左、1 右、0 直通；`VolumeKey.media(boolean interactive,boolean allowed,boolean chord,int action): boolean`。

- [ ] 写 `VolumeKeyTest.noStolenPress`：`assertEquals(-1,VolumeKey.cursor(true,false,true,false)); assertEquals(1,VolumeKey.cursor(true,true,true,false)); assertEquals(0,VolumeKey.cursor(false,false,true,true)); assertFalse(VolumeKey.media(true,true,false,87)); assertFalse(VolumeKey.media(false,true,true,87)); assertFalse(VolumeKey.media(false,true,false,0)); assertTrue(VolumeKey.media(false,true,false,87));`。
- [ ] 红：`run_case VolumeKey`。
- [ ] `controls_volumemedia_up/down` 各自判断，0 不接管；仅熄屏允许媒体时按系统长按阈值触发一次，取消、抬起和组合键清理定时任务。`controls_mediaplayer_apps` 逐个核实播放器作用域；`controls_volumecursor` 在支持的输入法可见时按 `reverse` 和 `apps` 前台应用排除集合处理，同一按键的按下/抬起配对。
- [ ] 绿：`run_case VolumeKey`。
- [ ] 实机：媒体动作字符串 `0/85/87/88` 分别是无/播放暂停/下一曲/上一曲。测试播放中、暂停不足 10 分钟与超时、亮屏/熄屏、短按/长按、只配置一键、振动及忽略系统振动、组合键、输入法显示/隐藏、光标反向和黑名单、通话音量。核对 `M/GlobalActions.java:414–415,951–961` 中 SystemUI 暂停时间链路。验证媒体动作一次、普通按键不丢、不额外调音量。
- [ ] 提交：`fix: arbitrate media and cursor volume keys`。

### Task 6.3：电源键、音量下双击、背部快捷动作

**Files:** `M/Controls.java:86–171,700–744`、`J/MainModule.java:110–112,134,161`、`+ShortcutRule`。

**Interfaces:** `ShortcutRule.actionKey(String gesture): String` 返回短键前缀；`ShortcutRule.torchDelay(int timeout,boolean extended): int`。

- [ ] 写 `ShortcutRuleTest.routeOneGesture`：`assertEquals("controls_gesture_double_backtap",ShortcutRule.actionKey("back_double_tap")); assertEquals("controls_gesture_triple_backtap",ShortcutRule.actionKey("back_triple_tap")); assertEquals("controls_powerdt",ShortcutRule.actionKey("power_double_tap")); assertNull(ShortcutRule.actionKey("other")); assertEquals(1000,ShortcutRule.torchDelay(500,false)); assertEquals(2000,ShortcutRule.torchDelay(500,true));`。
- [ ] 红：`run_case ShortcutRule`。
- [ ] 保留 `controls_powerflash`、`controls_powerflash_delay` 的 `timeout × (1 或 3) + 500 ms`，松手取消；`controls_volumedowndt_torch` 单独处理。`ShortCutActionsUtils.triggerFunction` 的双击电源别名、背部双/三击按各 `_action>1` 分派，仅当动作成功才消费。不抢系统紧急功能、来电或组合键。
- [ ] 绿：`run_case ShortcutRule && run_case VolumeKey`。
- [ ] 实机：原生先配置可用背敲动作，实际轻敲双/三击；短按电源、长按两档、双击电源和音量下、取消与媒体长按分别验证。恢复手电筒和系统快捷设置，不把传感器枚举或广播当作动作成功。
- [ ] 提交：`fix: dispatch hardware shortcuts once and preserve native fallback`。

## 第七批 · P2 电池、音乐和多窗口

### Task 7.1：彩色电池条与充电动画

**Files:** `M/SystemUI.java:2879`、`J/utils/BatteryIndicator.java:153–191,227–249,285–374`、`R/xml/prefs_system_batteryindicator.xml`、S、`+BatteryBarState`。

**Interfaces:** `BatteryBarState.colorRole(int level,int low,boolean saving,boolean charging): String`；`BatteryBarState.animate(boolean active,boolean charging,boolean full,boolean visible): boolean`。

- [ ] 写 `BatteryBarStateTest.priorityAndStop`：`assertEquals("CHARGE",BatteryBarState.colorRole(15,15,true,true)); assertEquals("SAVE",BatteryBarState.colorRole(15,15,true,false)); assertEquals("LOW",BatteryBarState.colorRole(15,15,false,false)); assertTrue(BatteryBarState.animate(true,true,false,true)); assertFalse(BatteryBarState.animate(true,true,true,true)); assertFalse(BatteryBarState.animate(true,true,false,false));`。
- [ ] 红：`run_case BatteryBarState`。
- [ ] `system_batteryindicator` 复用现有电量和省电回调，状态栏窗口重建只挂一个视图。保留离散/渐变/彩虹等模式及对齐、圆角、居中、高度、边距、透明度、发光、可见性。原动画代码已注释，建议新增子键 `system_batteryindicator_charging_animation=false`，启用时仅在已填充区域扫光，不改实际电量；满电、拔线、不可见、禁动画或 detach 停止并清理。新增键用 1.1 父级作用域和原备份流程。
- [ ] 绿：`run_case BatteryBarState && run_case PreferenceBackup`。
- [ ] 实机：内置测试预览与真实充电分开，普通/低电量阈值/省电/充电/满电分别记录；双排、下拉、锁屏、旋转及重复插拔无残留，熄屏不唤醒。条件未达到的状态保留待实机。
- [ ] 提交：`feat: restore battery bar colors and optional charging animation`。

### Task 7.2：锁屏和通知中心音乐可视化

**Files:** `M/System.java:2108`、`J/utils/AudioVisualizer.java:179,528–577`、`+VisualizerGate`；核对 `R/xml/prefs_system_visualizer.xml`。

**Interfaces:** `VisualizerGate.active(boolean screen,boolean playing,boolean surface,boolean requireController,boolean controllerPlaying): boolean`；最后一项指控制器处于播放态，不仅是对象存在。`AudioVisualizer.dispose(): void` 可重复调用。

- [ ] 写 `VisualizerGateTest.noBackgroundCapture`：`assertTrue(VisualizerGate.active(true,true,true,false,false)); assertFalse(VisualizerGate.active(false,true,true,false,true)); assertFalse(VisualizerGate.active(true,true,true,true,false)); assertFalse(VisualizerGate.active(true,false,true,false,true)); assertFalse(VisualizerGate.active(true,true,false,false,true));`。
- [ ] 红：`run_case VisualizerGate`。
- [ ] `system_visualizer` 绑定实际面板 `attach/detach` 与媒体、屏幕和 Doze 事件；`surface` 指允许的锁屏或已展开的抽屉，遵守 `_custom/_drawer/_controller`。复用现有渲染、颜色和动画；异步创建按代次校验，停止时释放 Visualizer、动画和延时回调。权限或能力缺失则不显示，不索取额外权限、不保存音频。
- [ ] 绿：`run_case VisualizerGate`。
- [ ] 实机：本地音乐播放、暂停、切歌、换播放器、锁屏、抽屉、熄屏、Doze、退出，切换渲染/样式/透明度/发光/颜色，连续十轮检查创建与释放配对，熄屏后无持续刷新，锁屏可交互。
- [ ] 提交：`fix: bind visualizer lifetime to visible playback`。

### Task 7.3：分享小窗和跨入口隔离

**Files:** `M/System.java:3240–3354`、`J/MainModule.java:127–128`、`M/SystemUI.java:3912`、`+ShareWindow`。

**Interfaces:** `ShareWindow.allow(boolean enabled,boolean whitelist,boolean listed,boolean sameApp,boolean eligible): boolean`；复用 `U/NotificationLaunchScope.java` 的单次消费思想，不共享实例或通知数据。

- [ ] 写 `ShareWindowTest.respectUserChoice`：`assertTrue(ShareWindow.allow(true,true,true,false,true)); assertTrue(ShareWindow.allow(true,false,false,false,true)); assertFalse(ShareWindow.allow(true,true,false,false,true)); assertFalse(ShareWindow.allow(true,false,false,true,true)); assertFalse(ShareWindow.allow(true,true,true,false,false));`。
- [ ] 红：`run_case ShareWindow`。
- [ ] `system_fw_forcein_actionsend` 按 `_in_whitelist` 和 `_apps` 判定目标，先确认 `ACTION_SEND`、显式目标、当前用户与可用性，保留原有排除项。4.3 的一次性请求与分享名单分开，避免全局 `nextFreeformPackage` 残值影响下一次启动。保留明确指定的模式、系统审批及不支持场景，不扩展至所有 Intent。
- [ ] 绿：`run_case ShareWindow && run_case NotificationLaunchScope`。
- [ ] 实机：A→B 分享与 A→A、白/黑名单、取消选择器、长按磁贴后普通启动、已有小窗、分屏中分享，验证目标和下一次启动互不污染。通知点击仍按 1.4。
- [ ] 提交：`fix: isolate share and tile freeform decisions`。

### Task 7.4：全局小窗模式和位置记忆（新增选项，执行前确认）

**Files:** `J/MainModule.java:127,172`、`M/System.java:3294`、新建 `M/GlobalWindowPlacement.java`、`+WindowHistory`、`R/xml/prefs_system.xml:932–955`、S、`J/utils/ScopeAudit.java`；复用 `U/WindowBounds.java`，不改通知存储。

**Interfaces:** `WindowHistory.key(int user,String pkg,boolean landscape): String`、`WindowHistory.restore(boolean enabled,boolean explicit,boolean notification,boolean eligible): boolean`；`GlobalWindowPlacement.install(F param): void` 负责系统进程内读写与启动请求匹配。此建议需与范围说明一起确认；不批准则 7.3、7.5 照常，7.4 单列未实施。

- [ ] 写 `WindowHistoryTest.userOrientationAndIntent`：`assertNotEquals(WindowHistory.key(0,"a",true),WindowHistory.key(999,"a",true)); assertNotEquals(WindowHistory.key(0,"a",false),WindowHistory.key(0,"a",true)); assertFalse(WindowHistory.restore(true,true,false,true)); assertFalse(WindowHistory.restore(true,false,true,true)); assertTrue(WindowHistory.restore(true,false,false,true)); assertNull(WindowBounds.decode("1,2,1,5"));`（R5）。
- [ ] 红：`run_case WindowHistory`。
- [ ] 新键 `system_fw_remember_global_window=false` → `system`。先证实目标 ROM 的普通启动来源、任务模式变更和最终稳定位置回调；按主屏、用户/包/方向，在系统进程私有 `butian_window_history` 存最后稳定模式与小窗矩形，恢复仅用左上角、按当前可见区域夹取，大小由系统决定。全屏覆盖旧模式；过渡、分屏、通知、外接屏、身份不明不读写。显式模式和系统约束优先，其次 7.3 的分享决定，最后普通入口历史。关闭停止读写并清空该独立历史，重启后也不复活；仅备份开关。不能可靠区分来源时该路径不接管并记录阻塞。
- [ ] 绿：`run_case WindowHistory && run_case WindowBounds && run_case PreferenceBackup && run_case ScopeAudit`。
- [ ] 实机：桌面图标、分享、最近任务分别测首次、拖动、关窗重开、全屏后再开、旋转、分身、关开选项；同一应用以通知打开另设位置，确认无相互覆盖。逐入口记录是否支持，不用单一成功宣称全局通过。
- [ ] 提交：`feat: remember supported freeform launches separately from notifications`。

### Task 7.5：最近任务与分屏联动

**Files:** `M/System.java:3356–3388`、`J/MainModule.java:172,691`、`+SplitRoute`。

**Interfaces:** `SplitRoute.offer(boolean enabled,boolean supported,boolean currentTask): boolean`；保留 `MultiWindowPlusHook(F)` 与 `MultiWindowPlusHook(P)` 各自入口，不要求 7.4 已启用。

- [ ] 写 `SplitRouteTest.recycledMenuAndUnsupportedTask`：`assertTrue(SplitRoute.offer(true,true,true)); assertFalse(SplitRoute.offer(true,false,true)); assertFalse(SplitRoute.offer(true,true,false)); assertFalse(SplitRoute.offer(false,true,true));`（R5）。
- [ ] 红：`run_case SplitRoute`。
- [ ] `system_fw_splitscreen` 需 `system` 和桌面。核对任务能力、当前菜单项和请求结果；不要用统一返回 true 或延时强行点亮图标代替支持。仅更新仍绑定原任务的菜单；分屏优先于小窗历史，拒绝或取消恢复原状态，不改系统限制名单。
- [ ] 绿：`run_case SplitRoute && run_case ShareWindow`；已执行 7.4 时再 `run_case WindowHistory`。
- [ ] 实机：两个允许分屏的测试应用，从最近任务进入、交换、旋转、退出、再开小窗；不支持的应用、切换任务后旧菜单、取消第二个应用选择均保持系统行为。回测 3.3 状态栏与模糊、1.4 通知位置（R5）。
- [ ] 提交：`fix: coordinate recents split screen with freeform launches`。

## 每批验收、异常处理和最终交付

- [ ] **作用域与构建检查。** 每批将本批实际启用条件与 1.1 对照，为缺失映射先向 `T/utils/ScopeAuditTest.java` 增加「开启 + 空集合 → 缺指定目标，关闭 → 空」断言，再补 `J/utils/ScopeAudit.java`。运行 `./gradlew :app:testDebugUnitTest :app:assembleDebug && git diff --check`，要求测试报告零失败、构建成功且无空白错误。候选交付前再运行 `./gradlew :app:assembleRelease` 验证混淆构建；签名和安装另行确认，不能用未签名包上机。
- [ ] **独立评审。** 每批对照实际差异检查默认关闭、名单方向、异常隔离、重复注册、进程与回退，发现 P0/P1 修复后基于最新差异复审。依赖失败不得勾选后继通过；不相关本地工作可继续，未验收的独立入口保持关闭或原生路径。
- [ ] **整机回归。** 同一最终候选重跑八项重点和七批变更项；控制中心步数、编辑按钮、运营商、音量百分比，状态栏双排/显秒/网速/信号，通知重要性和小窗，桌面单指动作，截图及充电不亮屏分别留证。物理插拔、网络切换、系统重启必须在获准范围内操作；未做不报通过。
- [ ] **立即止损。** 出现 SystemUI/桌面循环崩溃、系统服务异常、无法返回、误按键或隐私串用时停止上机，不继续叠加开关。按已同意的恢复方案先停用本项或模块，恢复原作用域、设置与布局，必要时由用户确认恢复同签名已知良好版本并重载目标。逐项复验基本操作；找不到可靠回退途径就不开始高风险验证。代码侧只在隔离分支反向撤销本任务提交，不重置原工作区。
- [ ] **收尾。** 在 H 中按以下八行填 `通过/失败/阻塞/待实机`、证据和恢复结果，子项未全通过不能给整行通过。另列其余 5–7 批的完成和遗留清单。更新 D、复核 H 中不含敏感内容，输出提交清单、构建哈希、作用域变化、未验证项和复测操作。不自行改版本、推送或发布。

| 重点 | 最小可接受证据 | 任务 |
|---|---|---|
| ① 亮度百分比 | 主副读数、位置、移除、取消 | 2.1 |
| ② 音量背景模糊 | 折叠和展开独立值、过渡与还原 | 2.2 |
| ③ 自定义列数 | 4/5/6 实际排列、分页、复原 | 4.1 |
| ④ 点击和松手收起 | 点击、亮度、音量三条正例及取消反例 | 2.3、4.3 |
| ⑤ 返回手势宽高 | 两侧、横竖、输入法、边界命中 | 3.1 |
| ⑥ 最近任务 | 模糊、状态栏、壁纸，两入口与退出恢复 | 3.2–3.3 |
| ⑦ 通知 | 扩展菜单各动作、渠道、悬浮下拉和名单 | 1.3–1.4 |
| ⑧ 自动作用域检查 | 五键两包、服务未知、设置页和重启提示 | 1.1–1.2、逐批映射 |
