# 小米 13 Pro 的 Android 16 兼容性

## 2026-12-31 候选 12 选单收敛与热点安全验收

本轮在候选 11 之上引入纯 Java 三层目录（`FeatureCatalog`）并完成菜单收敛、宿主门控、`ScopeAudit` 过滤、远程同步与备份隔离。因受测机仍处于热点共享状态（`wlan2 - TetheredState`），本轮未执行整机重启、未重启 `com.android.systemui`、未切换任何网络开关，仅完成边界键非破坏性核验与同签应用 UI 验收。

### 构建与归档（候选 12）

- **发行包（R8 + V2 签名）**：`Pengeek-0.2.0-butian.2.apk`，SHA-256 `79afbe4e39c00214a80571995aee4a7f1a50feb2500aeed06363f6dba2085a7d`（3,025,004 B）；Debug 包 SHA-256 `8fcb17d9a86ca0281a841dc61473c5549385ec7480f137898aea16b76e94dd5d`。
- **签名证书**：APK Signature Scheme v2 验证通过，证书 SHA-256 `687c862b7157c1c6acfbe47957a988a07a625a9ae632c3f82a31663a05123e97`。
- **单元测试**：离线 `:app:testDebugUnitTest :app:assembleDebug :app:assembleRelease`（含 `lintVitalRelease`）全绿，45 个测试套、**214/214** 通过，0 失败/错误/跳过。
- **归档目录**：本地运行目录 `out/v2/build/candidate12/`（含 `module.apk`、`debug.apk`、`mapping.txt`、`hash`、`signature`、`validation.log`、`status`、`HEAD`、`worktree.patch`、`testDebugUnitTest/`、`post-verify.json`）。

### Stage 1 边界键核验（非破坏性，不含敏感信息）

| 设置键 | 结论 | 核验摘要与保留限制 |
|---|---|---|
| `pref_key_system_statusbar_enable_weather_param`（`tq`） | **PASS（纳入 `VERIFIED_KEYS`）** | `com.miui.weather2` `17.0.3.27` 的 `WeatherProvider` 已导出（`directBootAware=true`、无 `readPermission`）；`Z1/R0.i0` 显式拒绝空调用方与 `com.android.shell`（`su`/`adb shell` 返回 `No result found.` 属设计行为），而 `com.android.systemui` 在 `Z1/R0.g` 白名单且满足 `FLAG_SYSTEM`。`actualWeatherData/*` 对应 `weather.db` 的 `weather` 表（16 行，采样 5 行 `description`/`temperature` 均非空），LSPosed `modules_*.log` 零错误。**保留限制**：因 `before-prefs.xml` 中 `system_statusbar_clock_customformat` 为空且 `system_cc_clock_customformat` 缺失，未做实时 `tq` 文案渲染实测；上游存在静默异常捕获及非中文描述未转义 ASCII 格式字符的细节。 |
| `pref_key_system_wifipassword` | **PASS（纳入 `VERIFIED_KEYS`）** | 与 `/system_ext/priv-app/Settings/Settings.apk` DEX 静态核对全部目标类/方法/字段签名完全匹配（`SavedAccessPointPreference.onBindViewHolder`/`mView`/`btn_delete`、`MiuiSavedAccessPointsWifiSettings.showDeleteDialog`/`mWifiManager`、`WifiEntry.canShare`/`getWifiConfiguration`、`WifiDppUtils.getPresharedKey`/`removeFirstAndLastDoubleQuotes`、`miuix.appcompat.app.AlertDialog$Builder` 与 `AlertDialog.onCreate`/`getMessageView`）。实机在 `MiuiSavedAccessPointsWifiSettings` 观察到 11 个 `btn_delete` 文案均替换为「查看」，点击后弹出透明 `SubSettings` 对话框，单次返回干净关闭，零崩溃、零 Hook 错误（全程未记录任何 SSID、密码或截图）。**保留限制**：miuix 对话框打开时 `uiautomator dump --compressed` 无法取得 idle 状态，`dialog_title`、密码行渲染及可选中复制属性仅经字节码静态确认，待手动点按抽检。 |

### Stage 4A 热点安全应用 UI 验收（`bac6bbc2`）

- **默认关闭模式（`pref_key_miuizer_show_unverified=false`）**：覆盖安装后显示「设置已同步，重载受影响的进程后生效」。首页 `作用域检查` 收敛为「手机管家（3 项）、应用包安装器（1 项）」（不再误报已暂停的 `various_hide_report_ondetails`）；「米客设置 → 显示未验证上游项」默认关闭并显示「当前有 1 项未验证旧配置已暂停生效，原值已保留」。「控制」隐藏 `背部轻敲`/`指纹键`/`电源键`/`音量键`；「系统」隐藏 `应用锁`/`振动`/`Toast`（保留「通知中心」因内含已验证子页「时钟设置」）；「控制中心」隐藏 `5G开关`/`时间悬浮窗开关`/`刷新频率开关`/`长按磁贴时以小窗打开`/`对调控制中心与通知中心`；「浮动窗口与分屏」隐藏 `7.4 记住普通小窗位置` 并展示 `7.3`/`7.5` 更新摘要；「启动器 → 其他/应用标题」隐藏全部 `5.1` Dock 项与「解锁桌面布局」；「杂项」隐藏「隐藏应用信息页面的举报按钮」。搜索 `Dock`/`5G` 返回 0 条，搜索 `Wi-Fi` 仅返回已验证的「查看已保存 Wi-Fi 密码」。
- **实验开启模式（`pref_key_miuizer_show_unverified=true`）**：摘要立即切换为实验提示文案，`作用域检查` 实时变为「手机管家（4 项）」（计入「隐藏应用信息页面的举报按钮」）；`pref_key_miuizer_show_unverified=true` 写入本地并触发同步；隐藏分类与条目恢复并带 `[实验]` 标记（当前规格下 `CategorySelector` 标题亦同步带 `[实验]`）；永久禁用项「对调控制中心与通知中心」仍保持隐藏；搜索 `Dock`/`5G` 返回 `[实验]` 结果。
- **恢复与基线核对**：切回关闭并按字节还原 `before-prefs.xml`（`8c51ab27...`），重开首页确认「设置已同步」、「手机管家（3 项）、应用包安装器（1 项）」、暂停计数 `1` 及桌面焦点。`MainActivity` 启动时持久化默认项 `<boolean name="pref_key_miuizer_show_unverified" value="false" />`（同步后 232 键，`99a73fb1...`；`removed_keys=[]`、`changed_keys=[]`，原 231 键全部完好）。全程热点在线（`wlan2 - TetheredState`），`system_server`（`3032`）、`com.android.systemui`（`6815`）、`com.miui.home`（`5708`）、`lspd`（`4169`）PID 未变，18 项系统设置与 250/4/5 桌面布局（`1f3243bc...`）较安装前零漂移。注：较 2026-12-29 基线存在两项安装前既有差异（`system:screen_brightness` 为 `94` vs `124`；`launcher4x7.db` 摘要为 `1f3243bc...` vs `bfa4a442...`，仍为 250 行/4 屏/5 Dock）。

### 轻量单功能毕业 SOP

1. **ROM 入口核对**：静态/DEX/资源与调用方权限确认目标类、方法、字段及资源 ID 存在且语义匹配。
2. **单测与同签构建**：补充纯 Java 单元测试，离线通过 `:app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` 并核验 V2 签名。
3. **实机对照验收**：同签包上执行 OFF → ON → 恢复基线对照，确认主路径生效、无副作用且数据可逆。
4. **登记白名单**：将精确 XML 键（含派生子键）加入 `FeatureCatalog.VERIFIED_KEYS`。
5. **更新文档**：同步更新 `docs/feature-matrix.md` 与 `docs/nuwa-compatibility.md`，记录证据与保留限制。

### Pending Post-Hotspot Phase B 清单（2026-12-31 已执行）

- [x] 热点断开后执行单次干净整机重启（`sys.boot_completed=1`，新 PID：`system_server=3020`、`com.android.systemui=6797`、`com.miui.home=5667`、`lspd=4144`），`butian_host.py` 退出码 `0`（`mapped=true`、`plugin=true`、`safe_mode_signal=false`、`crash_warning=false`、`tethered=false`、`unlocked=true`、`ui_blockers=[]`）。
- [x] 验证宿主侧门控生效：重启前注入 6 项未验证哨兵键（`7.4`/`4.5`×3/`4.3c`/`6.3`）并保持 `pref_key_miuizer_show_unverified=false`（暂停计数确为 `7`）。重启后 12 项未验证/哨兵标记在 LSPosed 模块日志中全部为 `0`，`sysui_qs_tiles` 无 5G/FPS/时间磁贴，`butian_window_history.xml` 无 QA 全局历史条目；已验证 Hook（`PowerShortcutHook`、`AutoBrightness` `brightness hook=true caller=true`、`OpenAppInFreeFormHook` `window request hook=true`、`ControlCenterPlugin`、步数组件、通知重要性、移动信号、EuFixer-Weather/Assistant/XMSF/Settings）全部正常加载，崩溃缓冲区为 `CLEAN`。
- [x] 在候选 12 同包上执行聚焦宿主回归：
  - **`tq` 实时渲染（PASS）**：状态栏实测渲染 `14:26:45 小雨 8°C`（非字面 `tq`）；宽格式下尾部温度在灵动岛旁略有裁切，属宽度布局限制。
  - **`2.1` 亮度滑条百分比（PASS）**：控制中心滑条拖动中显示 `90%`。
  - **`4.3a` 磁贴轻触振动（PASS）**：点按自动旋转磁贴记录 `com.android.systemui` `effectId=0`、`CLICK`、`intensity=0.625`、`duration=73ms`。
  - **控制中心步数（PASS）**：实测从授权小米健康小组件读取并显示 `1421 步`。
  - **`6.1` 自动亮度上下限（PASS）**：`manual_init=0.18304817` → `off=0.081417836@47.1lx` → `max10=0.0060565737@71.2lx` → `min75=0.3288096@91.4lx` → `manual_preserved=0.18304817`，日志确认 `brightness bound applied before ROM limits`，随后恢复 `bri=94`/`bmode=0`/`adj=0.0`。
  - **`7.3`/`7.5`（部分复测）**：确认 `window request hook=true`、普通启动 `B` 为 `fullscreen`、无 `7.4` 历史写入，QA 包已卸载；本轮 `A->B` 热分享点击因 `trace_A_pts=[]` 未完成，`7.5` 最近任务菜单未重跑（相关代码较候选 11 未改动，仍沿用候选 11 `split.log`/`visibility.log` 证据）。
- [ ] `system_wifipassword` 对话框目视抽检（Phase B 打开 `MiuiSavedAccessPointsWifiSettings` 零错误/零崩溃，但因秒钟刷新导致 `uiautomator dump --compressed` 超时未能抓到对话框 DOM；需用户手动点按一次「查看」目视确认标题与密码可选中性，不留存任何敏感信息）。
- [ ] 用户审阅后决定是否合入 `customiuizer`。

Phase B 收尾核对：按字节还原 `before-prefs.xml`（`8c51ab27...`）后重开首页，确认「设置已同步」、「手机管家（3 项）、应用包安装器（1 项）」、暂停计数 `1` 及桌面焦点；`MainActivity` 持久化默认项 `pref_key_miuizer_show_unverified=false`（`99a73fb1...`，232 键，`removed=[]`/`changed=[]`，原 231 键完好）；`qa.butian.*` 全部卸载；18/18 系统设置与重启前完全一致；桌面布局保持 250 行/4 屏/5 Dock（唯一 `_id` 变化 `2058→2070` 位于同一格 `(screen=2, cellX=1, cellY=6)`，对应无关应用 `com.tencent.wework` 更新）；`butian_host.py` 复核退出码 `0` 且重启后 PID 全程未变。证据位于 `out/v2/build/candidate12/phase-b-evidence/`。

## 2026-12-29 补天 V2 测试进展

[验收矩阵](butian-v2-validation.md)按候选分别列出 28 项任务与 74 个子项。候选 9 已测得桌面水平边距、末页回首页和可视化连续十轮释放。首页反向手势仍进入负一屏。候选 5 的自动亮度限幅和显式分享小窗曾实测失败。候选 10 调整了自动亮度路径、分享任务与分屏菜单，候选 11 修正了断连时迟到的作用域结果。两个候选都已独立复现，仍需实机验证。

本次实机在连续重载后进入 LSPosed 安全模式，当前 SystemUI 缺少补天模块映射与插件连接。通知复测受阻。手机安装包、框架启动版本与本地最新构建不同，不能合并计入最终同包回归。未批准任何 ROM 例外。

受测机为小米 13 Pro（`nuwa`），运行 Xiaomi.eu OS3.0.312.0.WMBCNXM、Android 16、SystemUI 16.03.251211.r 和 LSPosed 2.2.1（框架报告 API 102，模块使用 API 101）。早期对照使用原版米客 26.08.08-test，国行同版 SystemUI 用于静态对照。历史国行安装版本无法确定。

GitHub 已发布版本为 [`v0.1.22-nuwa`](https://github.com/dowdah/customiuizer/releases/tag/v0.1.22-nuwa)（`versionCode 23`），提供[实机验收用签名 APK](https://github.com/dowdah/customiuizer/releases/download/v0.1.22-nuwa/Pengeek-0.1.22-nuwa.apk)。

## 0.2.0-nuwa 整合 EuFixer

本版本（`versionCode 25`）将独立模块 `EuFixer` 的 7 组欧改本地化与三方应用修复 Hook 整体迁移至 libxposed API 101 并并入米客 Nuwa：

- **功能开关统一接入 `PreferenceSync`**：全部 8 项欧改功能（`pref_key_eufixer_*`）均提供独立开关、默认关闭，并纳入 `pengeek-settings-v1` 备份与首页「欧改适配」独立设置页（含小米智能卡、XMSF 版本状态检查及 6 项 Root 运维操作）。
- **系统框架受限标志解除**：移除 `LIMITED_FRAMEWORK` / `LIMITED_BACK_TAP_SCOPE` 提前拦截，勾选 `android` 后各系统框架 Hook 均由其自身配置开关独立控制。
- **专属进程早退分流**：在 `MainModule.onPackageReady` 对天气、负一屏、XMSF、Telegram 与 ChatGPT 做早退路由，避免加载米客其余全局或状态栏 Hook。
- **推荐作用域扩展**：`scope.list` 收录全部 11 个受支持包名（含 `system`、`com.android.settings`、`com.miui.home`、`com.miui.weather2`、`com.miui.personalassistant`、`com.xiaomi.xmsf`、`org.telegram.messenger`、`org.telegram.messenger.web`、`com.openai.chatgpt`）。

## 0.1.23-nuwa 本地签名候选包

候选包使用 `versionCode 24`，在同一台手机上保留数据覆盖安装并重启。签名证书与 0.1.22 一致。以下记录覆盖迁移的四组功能。测试使用两个临时通知应用和单独的 LSPosed 设置快照。

| 功能 | 实机与构建结果 | 待补验收 |
|---|---|---|
| 通知与小窗 | 0.1.22 找不到旧的通知点击方法。候选版加载当前 ROM 的启动器。白名单内的测试应用 A 点击后处于 `freeform`，名单外应用 B 处于 `fullscreen`。通知列表观察到 A 自动展开的场景。竖屏小窗拖动到左上角坐标 `(255, 495)` 后关闭并重开，三次设置读回相同，系统启动日志也收到这组坐标。 | 悬浮通知展开和下拉、长按直达渠道、多渠道和连续点击、横屏小窗位置、从最近任务进入及退出分屏。 |
| 状态栏与信号 | 组合启用双排状态栏、跨排时钟、双排 SIM 信号与独立网标后，桌面上的网速、电池和两路信号均有显示。临时断开 Wi-Fi 时可见信号左侧 5G 标签，重新连接后 Wi-Fi 图标恢复。 | 单卡、切换数据卡、网标右置、双卡图标样式逐项对照和锁屏回归。 |
| 桌面 | 当前 ROM 的文件夹布局和 Dock 容量 Hook 在桌面进程中加载。桌面手势改为跟踪同一次触摸的指头数，系统界面在分派桌面动作前核对 Android 提供的发送者身份。分批实测看到单指下滑打开通知栏、单指上滑打开最近任务、双指下滑打开控制中心。双击时可见截屏动作广播。 | 双指上滑、双击截图文件及图标和编辑模式的负向测试，Dock 增加图标，文件夹列数和宽度的开关对照。 |
| 原版交互 | 当前 ROM 枚举到小米原生背部轻敲传感器。双击与三击接到原生快捷动作服务。原版「使用 Android 原生图标」对应 VPN 钥匙图标，候选版替换同一组资源。「振动」反义导入与新键优先通过单元测试。 | 物理背部轻敲、VPN 连接、原生支持回顶的页面。 |

候选版沿用原 Nuwa 包名、已有设置键和 `pengeek-settings-v1`。通知点击的窗口参数只用于同一次原生启动。窗口位置按用户、应用和屏幕方向记录，并限制在当前屏幕的可用区域内。背部轻敲需要在系统设置中先指定对应动作，再在 LSPosed 启用系统框架并重启。为背部轻敲临时开启系统框架时，模块仅加载背部轻敲和充电唤醒所需的系统框架 Hook。

最终候选包通过 23 项单元测试、Android `lintVitalRelease` 和签名发行构建。设备安装包与交付文件的 SHA-256 一致。收尾对照显示 223 项本地设置、220 项 LSPosed 远程设置、四个作用域及启用状态、小米健康组件绑定和 246 条桌面布局记录均与升级前一致。Nuwa 应用 UID 仍为 10514，临时测试应用已卸载。整轮验收没有临时添加系统框架。物理插拔唤醒、真实闹钟、通知重要程度、音量面板和系统截图的完整复验仍待执行。

## v0.1.22-nuwa 修复与实机验收

下表记录了这批修复从 0.1.20 至 0.1.22 在同一台手机上逐版覆盖安装后的验收结果。

| 功能 | 修复 | 实机验收 |
|---|---|---|
| LSPosed 设置同步 | 提交后通过 LSPosed 服务重新读取远程设置，确认一致后才显示「已同步」。发行包保留设置变更监听器 | 本地已有的双排网速和 12 小时闹钟阈值补写成功，整机重启后仍在。后续修改慢速阈值和闹钟阈值时，设置自动下发 |
| 独立网速双排与窄布局 | 上行显示在上排，下行显示在下排。右侧空间变窄时先收起电流和功率，再收起温度 | Wi-Fi 和移动数据均分别产生了实际上传和下载流量，两排读数随之刷新。窄布局仍保留两排网速、信号和电池图标，空间恢复后温度和电池读数重新显示 |
| 慢速阈值 | 慢速水平用于选择方向图标。「隐藏慢速」按方向生效，两路都低于阈值时收起网速指示器 | 暂时调高阈值时，关闭隐藏可见两路空心箭头，开启隐藏后两路低速读数均收起。验收后恢复 1 KB/s 和关闭隐藏 |
| 状态栏闹钟图标 | 按最近一次有效的未来闹钟和已设阈值决定显示 | 临时使用 6 小时阈值，现有远期闹钟的图标隐藏，新增近期闹钟后显示，删除临时闹钟后再次隐藏。验收后恢复原来的 12 小时阈值和闹钟 |
| 通知重要程度 | 适配当前 SystemUI 通知筛选和系统设置的渠道页面，修复档位选择的保存 | 测试渠道从系统等级 3 改为 1 后，重新发通知仍为等级 1。等级 1 的通知保留在通知列表，状态栏图标隐藏。等级 2 和 3 的图标正常显示。本轮日志中原先的筛选类缺失异常未再出现 |
| 充电时不点亮屏幕 | 在系统电源服务拦截插拔充电引起的唤醒，SystemUI 负责充电动画 | 修复前，标准作用域下锁屏拔线和插线都亮屏。0.1.22 临时启用系统框架并重启后，用同一根 USB‑C 线连接电脑复测，两次都保持熄屏，日志分别记录了拔线和插线的拦截 |
| 覆盖安装与回归 | 沿用 Nuwa 包名和签名 | 原版已从受测机卸载。Nuwa 的本地设置、应用 UID 和小米健康组件绑定经覆盖安装核对保留。控制中心仍能显示已授权组件的步数，状态栏指标正常刷新，系统截图仍能隐藏状态栏并在截完后恢复 |

0.1.22 的 16 项单元测试、Android `lintVitalRelease` 和签名发行构建通过。Release 附件的 SHA‑256 与实机安装包一致。

## 充电亮屏所需的 LSPosed 作用域

「充电时不点亮屏幕」的「启用」档位需要同时保留 **系统界面（`com.android.systemui`）** 和勾选 **系统框架（LSPosed 中显示为 `system`，对应 `system_server`）**。系统框架拦截插拔唤醒，系统界面控制充电动画。「点亮但不显示动画」由系统界面处理。

1. 在「米客 Nuwa → 系统 → 屏幕 → 充电时不点亮屏幕」选择「启用」，等页面显示「设置已同步」。
2. 在 LSPosed 的「米客 Nuwa」作用域中勾选「系统框架」，然后重启手机。若原先没有系统框架作用域，Nuwa 会在同步时记录隔离标志，重启后仅在系统框架加载充电唤醒拦截。
3. 若该作用域仅为此次测试添加，先取消「系统框架」勾选，再将选项恢复为「默认」，等待同步后重启。实机验收已确认临时标志清理，作用域恢复为系统界面、系统设置、系统桌面和小米截图。

## 原版问题与早期恢复

| 功能 | 失败证据 | 修复后实机结果 |
|---|---|---|
| 截图时隐藏状态栏 | 本地开启，LSPosed 远程键缺失，基线截图保留状态栏 | 在米客里关开后远程值为 true，重载 SystemUI 后，实体按键、三指下滑两种截图均隐藏状态栏 |
| 隐藏蓝牙图标 | 本地开启，LSPosed 远程键缺失，SystemUI 报告蓝牙槽位可见 | 在米客里补写远程值后重载 SystemUI，蓝牙槽位报告 HIDDEN |
| 电池、移动信号、HD 等图标 | 部分本地开启项在原版的远程快照中缺失 | 配置差异已确认，具体开关及图标需继续做独立 A/B |
| 网标单独显示 | 国行同版及欧改的信号栏布局均无旧资源 mobile_container_left | 维护版在资源缺失时跳过旧容器操作，设备上的布局效果另行验收 |
| 控制中心步数 | 手机使用更新版小米健康，Shell 对其步数接口的查询被拒 | Shell 身份和 SystemUI 身份不同。维护版已在 SystemUI 中复测，见下表 |

原版两项故障在同一 ROM 上可通过补写远程设置恢复，因此本次根因定位到了设置未同步。逐项对照本地 229 个功能配置与 LSPosed 快照，补写两项后仍有 45 个本地为开启的布尔项缺少对应远程键。缺键并不直接等同于视觉失效，仍要结合默认值和实际触发条件。无法追溯最初漏写发生在刷机、恢复备份还是服务连接时。

## 早期 Nuwa 维护版实机记录

| 检查 | 结果 |
|---|---|
| 设置导入与同步 | 预览列出两项布尔设置；确认后在 LSPosed 持久库中读到两个 true |
| SystemUI 与小米截图 | 两个米客模块的这两个作用域没有重叠；重载后新 SystemUI 进程加载维护版 |
| 隐藏蓝牙 | SystemUI 稳定后，开关关闭时为 ICON，开启时为 HIDDEN |
| 截图时隐藏状态栏 | 开启时系统截图不含状态栏，下一帧确认状态栏已恢复；关闭时系统截图保留状态栏 |
| 截图时隐藏导航条 | Android 16 的 `NavigationBarView` 迁到了 `navigationbar.views`。改为对实际视图复用截图监听，米客首页的系统截图中状态栏和底部手势线均已隐藏 |
| 控制中心插件 | 旧源码查找无参 createPlugin，当前 SystemUI 实际方法有一个 PluginInstance 参数；兼容分支匹配当前方法，重载并展开控制中心后日志确认加载器已连接；开关对照确认控制中心底部编辑按钮可隐藏与恢复 |
| 音量百分比 | 旧 Hook 读取了已移除的 `VolumeColumn.ss` 字段。新版使用 `getSs()` 和 `getStream()`，优先复用插件的音量计算。拖动实测显示 51% 和 54%，关闭开关时面板不再出现百分比，试验后媒体音量恢复原档 |
| 控制中心运营商 | 当前运营商布局绘制了独立的文字和图形分隔符。新版按开关处理实际分隔元件。隐藏分隔线时保留运营商名称，隐藏运营商时顶部名称消失 |
| 控制中心步数 | 0.1.15 提前注册布局 Hook，并将步数绑定到当前控制中心的实际运营商文字视图。实机确认注册和绑定均成功。小米健康 3.61.0 页面有步数时，SystemUI 查询返回空游标。0.1.16 实机读到状态码 `3`，与 APK 中步数接口的地区拒绝码一致。该接口仅接受 `CN`，受测 ROM 报告 `SG`。控制中心继续显示原生运营商文字 |
| 步数授权渠道 | Android Health Connect 的读取链路已在实机验证。小米健康 3.61.0 的应用地区为中国大陆，云同步已开启。其导出初始化对中国大陆应用地区提前返回，因此系统授予写入后仍没有小米健康记录。「三方数据管理」当前账户也未显示 Health Connect 连接项。小米官方端侧 HealthKit 服务包在此 ROM 上未安装 |
| 小米步数组件授权 | 0.1.19 通过 Android 标准小组件绑定，经用户授权托管一个小米健康步数组件。米客仅使用该组件的当日步数显示字段。实机小米健康首页、米客内组件和控制中心三处步数一致。SystemUI 在米客退出前台后仍能读取。同一进程内关闭后步数消失，重新开启后恢复。可在「系统 → 控制中心 → 小米步数组件」移除授权组件 |
| 侧边栏推荐 | 暂时开启侧边应用栏。原版有常用项和多项推荐，维护版开启隐藏推荐后仅保留常用项和添加按钮。测试后，侧边栏开关和作用域恢复，手机管家防护进程保持运行 |
| 应用详情举报入口 | 旧 Hook 查找固定编号 `4`。新版查找当前 ROM 的菜单资源 `app_report`，无该资源时兼容旧编号。实机 ROM 无法解析原版显示此项所需的 `mimarket://browse`，因此只能验证原版入口缺失 |
| 隐藏 Wi-Fi 图标 | 保持 Wi-Fi 连接，开启隐藏时无 Wi-Fi 槽位，恢复后槽位报告 ICON |
| 电池图片与电量文字 | 0.1.1 通过电池图片隐藏对照。当前 ROM 直接在电池图标上绘制内部数字。新版仅在普通和锁屏状态栏隐藏该数字，实机保留电池轮廓，控制中心仍显示电量。充电闪电图标隐藏已实测。外置电量样式下，开关关闭时数字和百分号一起出现，开启时仅隐藏百分号 |
| 隐藏蓝牙电量 | 实际连接可上报电量的耳机。关闭隐藏时，SystemUI 的 `bluetooth_handsfree_battery` 槽位可见。恢复隐藏并重新连接后，SystemUI 仍收到耳机电量，槽位不可见 |
| HD 图标 | 实机运营商策略的 hideVolte 随开关更新；图片外观仍取决于运营商和场景 |
| Wi-Fi 连接时隐藏移动信号 | 旧 Hook 收到 Kotlin Pair，远程开关正确时仍不能隐藏。维护版改在实际构建的状态栏视图上应用条件。开启、关闭两轮均在各自同一 SystemUI 进程中完成连接、断开、重连。开启时两路视图依次为隐藏、可见、隐藏，关闭时三态均可见 |
| 状态栏网速 | 原生实时网速开启时，实际下载期间槽位仍被标记 `hideBySpace=true`。0.1.10 的「米客网速指示器」独立采样，在状态栏右侧显示，左侧保留时钟和应用通知。原生网速关闭时，Wi-Fi 与移动数据各完成 2 MiB 下载，右侧均更新读数。移动数据下采用紧凑两行，两张 SIM 图标仍显示 |
| 状态栏设备温度与电池信息 | 旧代码同步后仍向共享槽位注入自定义图标，锁屏图标管理器出现索引异常。维护版将文本直接挂到状态栏布局，恢复右侧电池电流、功率、CPU 温度和电池温度。实机关掉原生网速后，双温度和电池信息继续显示。0.1.5 将新增文字限于解锁状态栏，锁屏顶部回归通过。单项模式和双行布局仍需单独验收 |
| 锁屏充电参数 | 当前 ROM 把充电文本交给锁屏指示控制器的 3 号项，旧 `ChargeUtils.getChargingHintText` 已不存在。维护版仅补充带充电入口的提示，保留原提示，电流、电压、功率与温度按可用读数分别显示。实际拔线后提示消失，重插后充电和四项参数均恢复 |
| 锁屏闹钟 | 恢复设置后在实际待响闹钟存在的情况下显示下一次闹钟时间，充电提示仍可同时显示 |
| 桌面和系统设置 | 两个应用的作用域单独移交给维护版。桌面重载后正常进入。点击应用图标后，维护版在桌面的应用启动统计入口阻止该事件。系统设置能打开通知渠道四级重要程度选择器 |
| 手机管家显示选项 | 启用维护版作用域时，附加应用详情显示 APK 版本代码和目标 SDK，电池页显示模块格式的温度。测试应用的菜单没有原生举报项，侧边栏缺少可对照的推荐场景。保护服务进程全程保持运行，测试后作用域恢复 |
| 安装器显示选项 | 当前 ROM 将版本名写入新的预览页控件，旧 Hook 无法显示附加信息。0.1.15 实测保留原生版本名，并显示更新前后的版本代码和 SDK 范围。测试只打开并取消预览，作用域已恢复 |
| 构建 | 签名发行构建与 Android lintVital 通过；4 个配置差异单元测试通过 |

## 维护版与回退

- 项目使用公开 API 101 源码移植到 Android 16。安装包 ID 为 `com.sheldon.pengeek.nuwa`，默认仅推荐 SystemUI 和小米截图作用域。
- 使用 JDK 17、Android SDK 36，执行 `./gradlew :app:testDebugUnitTest :app:assembleRelease`。发行包签名通过环境变量 `PENGEEK_SIGNING_PROPERTIES` 指向本地 UTF-8 properties 文件，包含 `storeFile`、`storePassword`、`keyAlias`、`keyPassword`。
- 维护版的备份使用 `pengeek-settings-v1` JSON。恢复界面预览实际修改，跳过无法识别或类型不匹配的键。原版 DataStore 备份可用 `python3 tools/convert_datastore.py SOURCE DESTINATION` 转换，再按导入预览选择是否应用；原始文件保留以便核对。
- 从原版迁移时，在 LSPosed 中先从原版移出系统界面和小米截图作用域，再给维护版启用对应作用域。核对当前应用 ID、远程设置写入和目标进程重载以后复测。
- 系统设置和系统桌面的测试作用域已移交给维护版。需要回退时，先移出维护版的对应作用域，再交还原版并重载对应应用进程。
- 在米客「系统 → 网速相关设置」开启「米客网速指示器」后重载 SystemUI。此模式固定右侧，可独立关闭系统设置里的实时网速。需要恢复原生指示器时关闭米客网速、开启系统实时网速并重载 SystemUI。
- 0.1.22 的窄布局优先保留所选网速样式、信号和电池图标，再按可用空间显示电流、功率与温度。锁屏充电参数由独立设置控制。
- 回退时在 LSPosed 停用维护版，为原版恢复 `com.android.systemui` 和 `com.miui.screenshot` 的作用域，然后重启 SystemUI。截图进程若仍在运行，由 Android 重新启动即可。原版与维护版设置位置彼此独立。
- 历史 45 项缺键按作用域和触发条件审计。本次复核此前的 21 个缺键，补齐 11 个非安全选项。涉及认证、安装校验和安全策略的 10 项保持原值。手机管家和安装器的显示选项已保存到维护版，本轮临时切换作用域验收显示选项。结束后，LSPosed 的全部作用域、模块启用状态和配置均与本轮基线一致。逐项设备配置及原始证据留在本地。
- [完整静态功能矩阵](feature-matrix.md) 含默认关闭项。需要具备外设、网络、硬件或者其他权限的项目按实机条件验收。目前完整矩阵已静态登记，表中列出的项目才有相应实机证据。

## 补天七批 · 任务 1.1 作用域诊断（本地实现）

| 任务/键 | 版本与 SHA-256 | 作用域和重载 | A/B/恢复 | 证据编号 | 结果 | 下一步 |
|---|---|---|---|---|---|---|
| 1.1 · `ScopeAudit` 作用域注册表与只读快照：手机管家四项、安装器一项，以及通知、控制中心、桌面布局手势与最近任务、硬键、亮度、媒体、电池、多窗口的已登记启用条件（含第一轮审查修复） | 基线 `06877b3` 的本地提交；未安装、未上机，无 APK SHA-256 | 仅调用 libxposed service 101.0.0 的只读 `XposedService.getScope()`，不调用 `requestScope`；快照按绑定代次发布，断连、异常、null 返回为未知（空包列表为已知空作用域），不从推荐列表或同步状态推断；`scope.list` 追加手机管家与安装器推荐项；全量偏好按 MainModule 默认值有效化 `miuizer_settingsiconpos`（>0 需设置），`launcher_disable_log` 显式 true 需桌面；输入法经 MainApplication 传入的 Context 用 `Settings.Secure` 读取，Gboard 非当前输入法列入待核对 | 未上机，未改变任何作用域、设置或进程 | 本地 `ScopeAuditTest` 21/21、`PreferenceSyncTest` 12/12；完整 debug 单测与构建见任务 1.1 报告 | 本地实现通过，待实机 | 对照 LSPosed 管理器实际勾选；复现五键样例只比较缺项（临时改勾选由用户决定）；确认服务断连时不显示「缺失全部」 |

## 补天七批 · 任务 1.2 首页与设置页作用域提示（本地实现）

| 任务/键 | 版本与 SHA-256 | 作用域和重载 | A/B/恢复 | 证据编号 | 结果 | 下一步 |
|---|---|---|---|---|---|---|
| 1.2 · `ScopeHint` 首页缺失摘要与设置行目标提示：按包分组列缺失功能名；设置行列出所需应用与「重新启动目标应用」/「需重启系统」；`PreferenceSync.ScopeState` 复用同一工作线程读到的有效偏好、IME 与 unresolved | 基线 `0d43c96` 的本地提交；未安装、未上机，无 APK SHA-256 | 只读复用 `ScopeAudit.packagesFor` / `unresolved` 与 `PreferenceSync.refreshScope()`；主线程只观察 `scopeState()`，不调用 `getScope()`；首页 onResume、服务重绑、设置变更刷新并丢弃更旧代次，切回时先显示检查中不沿用旧结果；已关闭项说明仍来自注册表；提示仅改视图摘要不写偏好、不进备份，点击无动作 | 未上机，未改变任何作用域、设置、进程或设备；无 ADB 操作 | 本地 `ScopeHintTest` 10/10、`PreferenceSyncTest` 12/12、`PreferenceBackupTest` 2/2、全量 77/77；debug 与 release(R8) 构建通过，见任务 1.2 报告 | 本地实现通过，待实机 | 实机核对从管理器返回、旋转、切换语言、关闭一项、恢复备份；确认数量去重、应用/系统提示不互相覆盖、点提示不改权限，并对照真实 LSPosed 作用域变化 |

## 补天七批 · 第一批 1.1–1.2 实机对照（`7aaaea1`）

受测机 `nuwa`（Android 16 / API 36，Xiaomi.eu OS3.0.312.0.WMBCNXM，SystemUI 16.03.251211.r）。A 为原已安装的版本 28；B 为同签名、同包名 `com.dowdah.micustomizer`、`versionCode 28` 的 `7aaaea1` 补丁构建，APK SHA-256 `f4a8001274f220b48b3d1bcb6733c90143909c55233c9bc5a2e079b1e72f5815`。本轮未改 LSPosed 作用域、未重启设备；只临时关闭再恢复一项设置做对照。截图证据位于本地 `.superpowers/sdd/2026-12-17-butian-upstream/device/`，不随仓库分发。

| 任务/键 | 版本与 SHA-256 | 作用域和重载 | A/B/恢复 | 证据编号 | 结果 | 下一步 |
|---|---|---|---|---|---|---|
| 1.1 · 只读作用域快照（`getScope()`） | `7aaaea1`，见上；本行仅取实机证据 | 只读对照；未改作用域、未重启 | A 原 v28 首页无诊断；B 首页显示「缺少作用域：手机管家（4 项）、应用包安装器（1 项）」及两组功能名 | `home-original.png`、`home-7aaaea1.png` | 实机通过已列场景（`7aaaea1`）；服务断连/未知场景尚未实机复现 | 后续批次继续对照真实勾选；未知场景另行专测 |
| 1.2 · 首页摘要与设置行提示 | 同上 | 只读提示；未改作用域、未重启 | A→B：首页 4+1；临时关闭「显示安装包信息」后首页仅剩「手机管家（4 项）」，恢复后回到「手机管家（4 项）、应用包安装器（1 项）」。设置行显示「所需作用域：系统框架；需重启系统」或「所需作用域：…；重新启动目标应用」，原有「显示安装中应用的相关信息」等行摘要与「靠近顶部」等动态值保留。对照后 231 条本地设置的值和类型全部恢复，XML 字节非完全相同 | `home-7aaaea1.png`、`home-installer-off.png`、`home-install-restored.png`、`misc-7aaaea1.png` | 实机通过已列场景（`7aaaea1`）；待补：从管理器返回、旋转、切换语言、恢复备份、点击提示不改权限 | 同签候选复核后补测余项 |
| 1.2 后续 · `dee5888` 修复未解析输入法的行提示 | `dee5888a1d6a8bac89220f2022ab4eb402274986`；本地提交，未安装、无实机 SHA-256 | 本地代码，未上机 | 未实机复核该版 | 本地 `testDebugUnitTest` 报告（`app/build/test-results/testDebugUnitTest/`）：全量 78/78、零失败；`assembleRelease`（含 R8）成功，日志 `.superpowers/sdd/2026-12-17-butian-upstream/ime-green.log` | 本地单测与 R8 通过；实机待验证 | 安装同签候选后复核输入法相关行提示及 1.1/1.2 余项 |
