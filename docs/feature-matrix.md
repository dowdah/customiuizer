# Android 16 功能测试矩阵

七批适配的实测结论见 [V2 验收矩阵](butian-v2-validation.md)。下表保留设置入口清单和历史证据。两项新增开关均默认关闭。

### 2026-12-31 三层选单目录与毕业流程

当前构建（候选 12，SHA-256 `79afbe4e39c00214a80571995aee4a7f1a50feb2500aeed06363f6dba2085a7d`，214/214 单测通过，V2 证书 `687c862b…`）由纯 Java `FeatureCatalog.java` 统一驱动设置页可见性、`ScopeAudit` 过滤与 `MainModule` 宿主门控：

- **已验证上架（Verified）**：默认可见、无 `[实验]` 标记、允许在宿主加载。
- **隐藏待渐进适配（Unverified Legacy）**：默认隐藏并在 `MainModule` 宿主侧与 `ScopeAudit` 暂停，原配置值无损保留（`pengeek-settings-v1` 备份继续保留这些键）。开启「米客设置 → 显示未验证上游项」（`pref_key_miuizer_show_unverified`，默认关闭，远程同步但排除出备份）后可见并带 `[实验]` 标记。
- **永久禁用（Permanently Disabled）**：`pref_key_system_cc_switch_qsandnotification`、`pref_key_launcher_unlockgrids`、`pref_key_system_hidestatusbar_whenscreenrecord`——即使开启实验模式仍隐藏且禁止在宿主加载（`pref_key_system_nopassword` 保持未验证并在加密设备上继续受限）。

**轻量单功能毕业 SOP**：① ROM 入口核对 → ② 补充纯 Java 单测并通过离线 `:app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` 同签构建 → ③ 实机 OFF/ON/恢复基线主路径对照 → ④ 将精确 XML 键（含派生子键）加入 `FeatureCatalog.VERIFIED_KEYS` → ⑤ 更新本文与 [实机报告](nuwa-compatibility.md)。详见 [候选 12 验收记录与 Phase B 清单](nuwa-compatibility.md#2026-12-31-候选-12-选单收敛与热点安全验收)。

公开源码共登记 603 个设置入口，对应 577 个不同设置键，含子项和默认关闭项。
组件名含斜杠的行需要在实测时记录具体进程。现装测试版、维护版的观测结果见 [实机报告](nuwa-compatibility.md)。

| 页面 | 项目 | 设置键 | 默认值 | 目标组件 | 触发及预期 | 状态 |
|---|---|---|---|---|---|---|
| prefs_controls | 指纹键 | controls_cat_fingerprint | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 指纹键 | 静态登记，待实机 |
| prefs_controls | 失败后打开屏幕 | controls_fingerprintscreen | false | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 失败后打开屏幕 | 静态登记，待实机 |
| prefs_controls | 失败时不振动 | controls_fingerprintfailure | false | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 失败时不振动 | 静态登记，待实机 |
| prefs_controls | 成功时振动 | controls_fingerprintsuccess | 1 | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 成功时振动 | 静态登记，待实机 |
| prefs_controls | 忽略系统设置 | controls_fingerprintsuccess_ignore | false | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 忽略系统设置 | 静态登记，待实机 |
| prefs_controls | 背部轻敲 | controls_cat_gesture | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 背部轻敲 | 静态登记，待实机 |
| prefs_controls | 背部轻敲两下 | controls_gesture_double_backtap | — | 系统框架的小米快捷动作服务 | 先在系统设置指定双击动作。启用系统框架后轻敲两下，验证只执行所选动作 | 0.1.23 实机枚举到原生传感器，动作待实机 |
| prefs_controls | 背部轻敲三下 | controls_gesture_triple_backtap | — | 系统框架的小米快捷动作服务 | 先在系统设置指定三击动作。启用系统框架后轻敲三下，验证只执行所选动作 | 0.1.23 实机枚举到原生传感器，动作待实机 |
| prefs_controls | 电源键 | controls_cat_power | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 电源键 | 静态登记，待实机 |
| prefs_controls | 双击动作 | controls_powerdt | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 双击动作 | 静态登记，待实机 |
| prefs_controls | 快速手电筒 | controls_powerflash | false | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 快速手电筒 | 静态登记，待实机 |
| prefs_controls | 加长快速手电筒延迟 | controls_powerflash_delay | false | 系统框架 / SystemUI / 桌面（按功能） | 开启 controls_powerflash 后，切换本项并比较 加长快速手电筒延迟 | 静态登记，待实机 |
| prefs_controls | 音量键 | controls_cat_volume | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 音量键 | 静态登记，待实机 |
| prefs_controls | 控制输入法光标 | controls_volumecursor | false | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 控制输入法光标 | 静态登记，待实机 |
| prefs_controls | 改变方向 | controls_volumecursor_reverse | false | 系统框架 / SystemUI / 桌面（按功能） | 开启 controls_volumecursor 后，切换本项并比较 改变方向 | 静态登记，待实机 |
| prefs_controls | 黑名单 | controls_volumecursor_apps | — | 系统框架 / SystemUI / 桌面（按功能） | 开启 controls_volumecursor 后，切换本项并比较 黑名单 | 静态登记，待实机 |
| prefs_controls | 双击音量下键开启手电筒 | controls_volumedowndt_torch | false | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 双击音量下键开启手电筒 | 静态登记，待实机 |
| prefs_controls | 媒体播放器应用(需加入作用域) | controls_mediaplayer_apps | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 媒体播放器应用(需加入作用域) | 静态登记，待实机 |
| prefs_controls | 长按音量上键动作 | controls_volumemedia_up | 0 | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 长按音量上键动作 | 静态登记，待实机 |
| prefs_controls | 长按音量下键动作 | controls_volumemedia_down | 0 | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 长按音量下键动作 | 静态登记，待实机 |
| prefs_controls | 长按振动 | controls_volumemedia_vibrate | true | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 长按振动 | 静态登记，待实机 |
| prefs_controls | 忽略系统设置 | controls_volumemedia_vibrate_ignore | false | 系统框架 / SystemUI / 桌面（按功能） | 开启 controls_volumemedia_vibrate 后，切换本项并比较 忽略系统设置 | 静态登记，待实机 |
| prefs_controls | 导航栏 | controls_cat_navbar | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 导航栏 | 静态登记，待实机 |
| prefs_controls | 隐藏手势提示线 | controls_nonavbar | false | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 隐藏手势提示线 | 静态登记，待实机 |
| prefs_controls | 修复输入法全面屏优化 | controls_nonavbar_fix_inputmethod | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 修复输入法全面屏优化 | 静态登记，待实机 |
| prefs_controls | 截图时隐藏导航栏或手势提示线 | controls_hidenavbar_whenscreenshot | false | SystemUI + 小米截图 | 手势导航启用时触发系统截图；确认提示线隐藏并恢复 | 已适配当前导航栏视图，系统截图中底部手势线隐藏 |
| prefs_controls | 附加边距 | controls_navbarmargin | 0 | 系统框架 / SystemUI / 桌面（按功能） | 开启 controls_nonavbar 后，切换本项并比较 附加边距 | 静态登记，待实机 |
| prefs_controls | 长按返回键动作 | controls_backlong | — | 系统框架 / SystemUI / 桌面（按功能） | 开启 controls_nonavbar 后，切换本项并比较 长按返回键动作 | 静态登记，待实机 |
| prefs_controls | 长按Home键动作 | controls_homelong | — | 系统框架 / SystemUI / 桌面（按功能） | 开启 controls_nonavbar 后，切换本项并比较 长按Home键动作 | 静态登记，待实机 |
| prefs_controls | 长按菜单键动作 | controls_menulong | — | 系统框架 / SystemUI / 桌面（按功能） | 开启 controls_nonavbar 后，切换本项并比较 长按菜单键动作 | 静态登记，待实机 |
| prefs_controls | 左键动作 | controls_navbarleft | — | 系统框架 / SystemUI / 桌面（按功能） | 开启 controls_nonavbar 后，切换本项并比较 左键动作 | 静态登记，待实机 |
| prefs_controls | 长按左键动作 | controls_navbarleftlong | — | 系统框架 / SystemUI / 桌面（按功能） | 开启 controls_nonavbar 后，切换本项并比较 长按左键动作 | 静态登记，待实机 |
| prefs_controls | 右键动作 | controls_navbarright | — | 系统框架 / SystemUI / 桌面（按功能） | 开启 controls_nonavbar 后，切换本项并比较 右键动作 | 静态登记，待实机 |
| prefs_controls | 长按右键动作 | controls_navbarrightlong | — | 系统框架 / SystemUI / 桌面（按功能） | 开启 controls_nonavbar 后，切换本项并比较 长按右键动作 | 静态登记，待实机 |
| prefs_controls | 全面屏导航手势 | controls_cat_fsg | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 全面屏导航手势 | 静态登记，待实机 |
| prefs_controls | 水平手势 | controls_fsg_horiz | false | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 水平手势 | 静态登记，待实机 |
| prefs_controls | 黑名单 | controls_fsg_horiz_apps | — | 系统框架 / SystemUI / 桌面（按功能） | 开启 controls_fsg_horiz 后，切换本项并比较 黑名单 | 静态登记，待实机 |
| prefs_controls | 返回手势区域高度 | controls_fsg_coverage | 60 | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 返回手势区域高度 | 静态登记，待实机 |
| prefs_controls | 返回手势区域宽度 | controls_fsg_width | 100 | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 返回手势区域宽度 | 静态登记，待实机 |
| prefs_controls | 屏幕左下角上划动作 | controls_fsg_assist_left | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 屏幕左下角上划动作 | 静态登记，待实机 |
| prefs_controls | 屏幕右下角上划动作 | controls_fsg_assist_right | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 屏幕右下角上划动作 | 静态登记，待实机 |
| prefs_controls | 屏幕两侧向内滑动并停顿 | controls_fsg_swipeandstop | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 屏幕两侧向内滑动并停顿 | 静态登记，待实机 |
| prefs_controls | 禁止振动 | controls_fsg_swipeandstop_disablevibrate | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 禁止振动 | 静态登记，待实机 |
| prefs_controls_cat | 背部轻敲 | controls_cat_gesture | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 背部轻敲 | 静态登记，待实机 |
| prefs_controls_cat | 指纹键 | controls_cat_fingerprint | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 指纹键 | 静态登记，待实机 |
| prefs_controls_cat | 电源键 | controls_cat_power | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 电源键 | 静态登记，待实机 |
| prefs_controls_cat | 音量键 | controls_cat_volume | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 音量键 | 静态登记，待实机 |
| prefs_controls_cat | 导航栏 | controls_cat_navbar | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 导航栏 | 静态登记，待实机 |
| prefs_controls_cat | 全面屏导航手势 | controls_cat_fsg | — | 系统框架 / SystemUI / 桌面（按功能） | 切换本项，复现并比较 全面屏导航手势 | 静态登记，待实机 |
| prefs_eufixer | 双击电源键唤起小米智能卡 | eufixer_power_shortcut | false | 系统框架 (android) | 切换本项，复现并比较 双击电源键唤起小米智能卡 | 静态登记，待实机 |
| prefs_eufixer | 修复天气国内定位与数据源 | eufixer_weather_fix | false | 小米天气 (com.miui.weather2) | 切换本项，复现并比较 修复天气国内定位与数据源 | 静态登记，待实机 |
| prefs_eufixer | 解除小部件商店重定向劫持 | eufixer_assistant_fix | false | 负一屏 / 小部件 (com.miui.personalassistant) | 切换本项，复现并比较 解除小部件商店重定向劫持 | 静态登记，待实机 |
| prefs_eufixer | 解锁新加坡简体中文 (zh-Hans-SG) | eufixer_singapore_locale_fix | false | 系统设置 (com.android.settings) | 切换本项，复现并比较 解锁新加坡简体中文 (zh-Hans-SG) | 静态登记，待实机 |
| prefs_eufixer | 国行小米推送重定向 (XMSF) | eufixer_xmsf_china_fix | false | 小米服务框架 (com.xiaomi.xmsf) | 切换本项，复现并比较 国行小米推送重定向 (XMSF) | 静态登记，待实机 |
| prefs_eufixer | 屏蔽 XMSF 上报 Google 广告 ID | eufixer_xmsf_block_gaid | false | 小米服务框架 (com.xiaomi.xmsf) | 开启 eufixer_xmsf_china_fix 后，切换本项并比较 屏蔽 XMSF 上报 Google 广告 ID | 静态登记，待实机 |
| prefs_eufixer | 恢复 ChatGPT 通知正文显示 | eufixer_chatgpt_notif_preview | false | ChatGPT (com.openai.chatgpt) | 切换本项，复现并比较 恢复 ChatGPT 通知正文显示 | 静态登记，待实机 |
| prefs_eufixer | 修复 Telegram SQLite WAL 崩溃 | eufixer_telegram_wal_fix | false | Telegram (org.telegram.messenger/.web) | 切换本项，复现并比较 修复 Telegram SQLite WAL 崩溃 | 静态登记，待实机 |
| prefs_launcher | 文件夹 | launcher_cat_folders | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 文件夹 | 静态登记，待实机 |
| prefs_launcher | 自动关闭文件夹 | launcher_closefolders | 1 | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 自动关闭文件夹 | 静态登记，待实机 |
| prefs_launcher | 文件夹排列数量 | launcher_folder_cols | 3 | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 文件夹排列数量 | 0.1.23 实机确认文件夹布局 Hook 加载，开关对照待实机 |
| prefs_launcher | 使用整个文件夹的宽度 | launcher_folderwidth | false | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 使用整个文件夹的宽度 | 0.1.23 实机确认文件夹布局 Hook 加载，开关对照待实机 |
| prefs_launcher | 应用标题 | launcher_cat_titles | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 应用标题 | 静态登记，待实机 |
| prefs_launcher | 在底栏显示标题 | launcher_docktitles | false | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 在底栏显示标题 | 静态登记，待实机 |
| prefs_launcher | 字体大小 | launcher_titlefontsize | 5 | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 字体大小 | 静态登记，待实机 |
| prefs_launcher | 附加顶部边距 | launcher_titletopmargin | 0 | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 附加顶部边距 | 静态登记，待实机 |
| prefs_launcher | 自定义应用标题 | launcher_renameapps | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 自定义应用标题 | 静态登记，待实机 |
| prefs_launcher | 修改标题 | launcher_renameapps_list | — | 小米桌面 / 壁纸（按功能） | 开启 launcher_renameapps 后，切换本项并比较 修改标题 | 静态登记，待实机 |
| prefs_launcher | 隐藏应用 | launcher_cat_privacyapps | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 隐藏应用 | 静态登记，待实机 |
| prefs_launcher | 隐藏应用列表 | launcher_privacyapps_list | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 隐藏应用列表 | 静态登记，待实机 |
| prefs_launcher | 禁止通过手势进入隐藏应用文件夹 | launcher_privacyapps_gest | false | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 禁止通过手势进入隐藏应用文件夹 | 静态登记，待实机 |
| prefs_launcher | 手势 | launcher_cat_gestures | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 手势 | 静态登记，待实机 |
| prefs_launcher | 下滑动作(单指) | launcher_swipedown | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 下滑动作(单指) | 0.1.23 实机单指下滑打开通知栏 |
| prefs_launcher | 下滑动作(双指) | launcher_swipedown2 | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 下滑动作(双指) | 0.1.23 实机双指下滑打开控制中心 |
| prefs_launcher | 上滑动作(单指) | launcher_swipeup | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 上滑动作(单指) | 0.1.23 实机单指上滑打开最近任务 |
| prefs_launcher | 上滑动作(双指) | launcher_swipeup2 | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 上滑动作(双指) | 静态登记，待实机 |
| prefs_launcher | 右滑动作 | launcher_swiperight | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 右滑动作 | 静态登记，待实机 |
| prefs_launcher | 左滑动作 | launcher_swipeleft | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 左滑动作 | 静态登记，待实机 |
| prefs_launcher | 摇动动作 | launcher_shake | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 摇动动作 | 静态登记，待实机 |
| prefs_launcher | 双击动作 | launcher_doubletap | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 双击动作 | 0.1.23 实机记录到截屏动作广播，截屏落盘待实机 |
| prefs_launcher | 捏动作 | launcher_pinch | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 捏动作 | 静态登记，待实机 |
| prefs_launcher | 扩展动作 | launcher_spread | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 扩展动作 | 静态登记，待实机 |
| prefs_launcher | 错误修复 | launcher_cat_bugfixes | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 错误修复 | 静态登记，待实机 |
| prefs_launcher | 禁用日志和统计 | launcher_disable_log | true | 小米桌面 / 壁纸（按功能） | 从桌面点击应用图标，核对启动统计入口 | 实机点击应用后，桌面 Hook 拦截该应用启动统计事件 |
| prefs_launcher | 修复应用信息 | launcher_fixlaunch | false | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 修复应用信息 | 静态登记，待实机 |
| prefs_launcher | 其他 | launcher_cat_other | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 其他 | 静态登记，待实机 |
| prefs_launcher | 无限滚动 | launcher_infinitescroll | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 无限滚动 | 静态登记，待实机 |
| prefs_launcher | 状态栏时钟始终显示 | launcher_noclockhide | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 状态栏时钟始终显示 | 静态登记，待实机 |
| prefs_launcher | 禁用仅小部件页面 | launcher_nowidgetonly | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 禁用仅小部件页面 | 静态登记，待实机 |
| prefs_launcher | 自由调整小部件 | system_resizablewidgets | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 自由调整小部件 | 静态登记，待实机 |
| prefs_launcher | 去除解锁动画 | launcher_nounlockanim | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 去除解锁动画 | 静态登记，待实机 |
| prefs_launcher | 禁用壁纸缩放 | launcher_disable_wallpaperscale | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 禁用壁纸缩放 | 静态登记，待实机 |
| prefs_launcher | 强制桌面壁纸颜色模式 | launcher_wallpaper_colormode | 1 | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 强制桌面壁纸颜色模式 | 静态登记，待实机 |
| prefs_launcher | 去除启动动画 | launcher_nozoomanim | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 去除启动动画 | 静态登记，待实机 |
| prefs_launcher | 反向竖屏支持 | launcher_sensorportrait | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 反向竖屏支持 | 静态登记，待实机 |
| prefs_launcher | 动态页面指示器 | launcher_hideseekpoints | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 动态页面指示器 | 静态登记，待实机 |
| prefs_launcher | 仅在编辑模式中显示 | launcher_hideseekpoints_edit | false | 小米桌面 / 壁纸（按功能） | 开启 launcher_hideseekpoints 后，切换本项并比较 仅在编辑模式中显示 | 静态登记，待实机 |
| prefs_launcher | 页面指示器高度 | launcher_indicatorheight | 9 | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 页面指示器高度 | 静态登记，待实机 |
| prefs_launcher | 页面指示器顶部边距 | launcher_indicator_topmargin | 0 | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 页面指示器顶部边距 | 静态登记，待实机 |
| prefs_launcher | 自动关闭应用抽屉 | launcher_closedrawer | false | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 自动关闭应用抽屉 | 静态登记，待实机 |
| prefs_launcher | 桌面网格水平边距 | launcher_horizmargin | 0 | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 桌面网格水平边距 | 静态登记，待实机 |
| prefs_launcher | 桌面网格顶部边距 | launcher_topmargin | 0 | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 桌面网格顶部边距 | 静态登记，待实机 |
| prefs_launcher | Dock栏显示更多图标 | launcher_unlockhotseat | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 Dock栏显示更多图标 | 0.1.23 实机确认 Dock 容量 Hook 加载，增加图标待实机 |
| prefs_launcher | Dock栏高度 | launcher_dock_height | 60 | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 Dock栏高度 | 静态登记，待实机 |
| prefs_launcher | Dock栏底部边距 | launcher_dock_bottommargin | 0 | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 Dock栏底部边距 | 静态登记，待实机 |
| prefs_launcher | 小部件水平间距 | launcher_horizwidgetmargin | 0 | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 小部件水平间距 | 静态登记，待实机 |
| prefs_launcher | 图标缩放 | launcher_iconscale | 45 | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 图标缩放 | 静态登记，待实机 |
| prefs_launcher_cat | 文件夹 | launcher_cat_folders | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 文件夹 | 静态登记，待实机 |
| prefs_launcher_cat | 应用标题 | launcher_cat_titles | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 应用标题 | 静态登记，待实机 |
| prefs_launcher_cat | 隐藏应用 | launcher_cat_privacyapps | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 隐藏应用 | 静态登记，待实机 |
| prefs_launcher_cat | 手势 | launcher_cat_gestures | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 手势 | 静态登记，待实机 |
| prefs_launcher_cat | 错误修复 | launcher_cat_bugfixes | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 错误修复 | 静态登记，待实机 |
| prefs_launcher_cat | 其他 | launcher_cat_other | — | 小米桌面 / 壁纸（按功能） | 切换本项，复现并比较 其他 | 静态登记，待实机 |
| prefs_system | 屏幕 | system_cat_screen | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 屏幕 | 静态登记，待实机 |
| prefs_system | 方向锁定 | system_orientationlock | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 方向锁定 | 静态登记，待实机 |
| prefs_system | 息屏时重置已手动调整的亮度 | system_autobrightness_reset_when_screenoff | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 息屏时重置已手动调整的亮度 | 静态登记，待实机 |
| prefs_system | 自动亮度范围 | system_autobrightness_cat | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 自动亮度范围 | 静态登记，待实机 |
| prefs_system | 充电时不点亮屏幕 | system_nolightuponcharges | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 充电时不点亮屏幕 | 静态登记，待实机 |
| prefs_system | 暗屏时长 | system_dimtime | 0 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 暗屏时长 | 静态登记，待实机 |
| prefs_system | 锁屏屏幕超时 | system_lstimeout | 3 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 锁屏屏幕超时 | 静态登记，待实机 |
| prefs_system | 充电动画显示时间 | system_chargeanimtime | 20 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 充电动画显示时间 | 静态登记，待实机 |
| prefs_system | 关闭动画 | system_screenanim_duration | 0 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 关闭动画 | 静态登记，待实机 |
| prefs_system | 声音 | system_cat_audio | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 声音 | 静态登记，待实机 |
| prefs_system | 禁用高音量警告 | system_nosafevolume | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 禁用高音量警告 | 静态登记，待实机 |
| prefs_system | 禁用闪避 | system_noducking | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 禁用闪避 | 静态登记，待实机 |
| prefs_system | 即时音量调整 | system_firstpress | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 即时音量调整 | 静态登记，待实机 |
| prefs_system | 显示声音百分比 | system_cc_volume_showpct | false | SystemUI | 切换本项，复现并比较 显示声音百分比 | 已适配新版音量状态访问方法，实机拖动出现百分比，关闭后消失 |
| prefs_system | 扩展计时器 | system_volumetimer | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 扩展计时器 | 静态登记，待实机 |
| prefs_system | 隐藏铃声模式按钮 | system_volume_hide_ringermode | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏铃声模式按钮 | 静态登记，待实机 |
| prefs_system | 音乐可视化 | system_visualizer_cat | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 音乐可视化 | 静态登记，待实机 |
| prefs_system | 忽略通话 | system_ignorecalls | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 忽略通话 | 静态登记，待实机 |
| prefs_system | 已选应用 | system_ignorecalls_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_ignorecalls 后，切换本项并比较 已选应用 | 静态登记，待实机 |
| prefs_system | 振动 | system_cat_vibration | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 振动 | 静态登记，待实机 |
| prefs_system | 禁用测试性振动 | system_nosilentvibrate | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 禁用测试性振动 | 静态登记，待实机 |
| prefs_system | 阻止振动 | system_vibration | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 阻止振动 | 静态登记，待实机 |
| prefs_system | 黑&白名单 | system_vibration_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_vibration 后，切换本项并比较 黑&白名单 | 静态登记，待实机 |
| prefs_system | Toast | system_cat_toasts | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 Toast | 静态登记，待实机 |
| prefs_system | 显示时间修改 | system_toasttime | 0 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 显示时间修改 | 静态登记，待实机 |
| prefs_system | 阻止toast | system_blocktoasts | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 阻止toast | 静态登记，待实机 |
| prefs_system | 黑&白名单 | system_blocktoasts_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_blocktoasts 后，切换本项并比较 黑&白名单 | 静态登记，待实机 |
| prefs_system | 状态栏 | system_cat_statusbar | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 状态栏 | 静态登记，待实机 |
| prefs_system | 隐藏图标 | system_statusbaricons_cat | — | SystemUI | 切换本项，复现并比较 隐藏图标 | 静态登记，待实机 |
| prefs_system | 图标位置调整 | system_statusbaricons_atright_cat | — | SystemUI | 切换本项，复现并比较 图标位置调整 | 静态登记，待实机 |
| prefs_system | 移动网络信号图标设置 | system_statusbar_mobile_signal_cat | — | SystemUI | 切换本项，复现并比较 移动网络信号图标设置 | 静态登记，待实机 |
| prefs_system | 隐藏Wi-Fi网络活动指示器 | system_networkindicator_wifi | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏Wi-Fi网络活动指示器 | 静态登记，待实机 |
| prefs_system | 显示Wi-Fi标准 | system_statusbaricons_wifistandard | 1 | SystemUI | 切换本项，复现并比较 显示Wi-Fi标准 | 静态登记，待实机 |
| prefs_system | 时钟设置 | system_statusbar_clocktweak_cat | — | SystemUI | 切换本项，复现并比较 时钟设置 | 静态登记，待实机 |
| prefs_system | 网速相关设置 | system_detailednetspeed_cat | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 网速相关设置 | 静态登记，待实机 |
| prefs_system | 手势控制 | system_statusbarcontrols_cat | — | SystemUI | 切换本项，复现并比较 手势控制 | 静态登记，待实机 |
| prefs_system | 显示电池信息 | system_statusbar_batterytempandcurrent_cat | — | SystemUI | 切换本项，复现并比较 显示电池信息 | 静态登记，待实机 |
| prefs_system | 电量图标样式 | system_statusbar_batterystyle_cat | — | SystemUI | 切换本项，复现并比较 电量图标样式 | 静态登记，待实机 |
| prefs_system | 电池条指示器 | system_batteryindicator_cat | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 电池条指示器 | 静态登记，待实机 |
| prefs_system | 禁用单击状态栏回到顶部 | system_statusbar_disable_taptotop | false | SystemUI 的小米输入管理器 | 在原生支持回顶的滚动页面，对照点按状态栏 | 0.1.23 对照当前 ROM 输入接口接入，应用滚动行为待实机 |
| prefs_system | 使用 Android 原生图标 | system_statusbar_stock_icons | false | SystemUI 的 VPN 图标资源 | VPN 正在连接时，对照原生钥匙样式和明暗主题 | 0.1.23 对照原版恢复 VPN 钥匙图标，连接场景待实机 |
| prefs_system | 双排状态栏 | system_statusbar_dualrows | — | SystemUI | 切换本项，复现并比较 双排状态栏 | 0.1.23 实机确认组合布局显示，各模式的独立对照待实机 |
| prefs_system | 时钟跨双排显示 | system_statusbar_dualrows_clock_span2rows | — | SystemUI | 开启 system_statusbar_dualrows 后，切换本项并比较 时钟跨双排显示 | 0.1.23 组合布局已启用跨排时钟，独立开关对照待实机 |
| prefs_system | 全面屏设备下左侧宽度占比 | system_statusbar_dualrows_left_ratio | 4 | SystemUI | 开启 system_statusbar_dualrows 后，切换本项并比较 全面屏设备下左侧宽度占比 | 静态登记，待实机 |
| prefs_system | 第一排水平边距 | system_statusbar_dualrows_firstrow_horizmargin | — | SystemUI | 开启 system_statusbar_dualrows 后，切换本项并比较 第一排水平边距 | 静态登记，待实机 |
| prefs_system | 左侧间距 | system_statusbar_dualrows_firstrow_horizmargin_left | 0 | SystemUI | 开启 system_statusbar_dualrows_firstrow_horizmargin 后，切换本项并比较 左侧间距 | 静态登记，待实机 |
| prefs_system | 右侧间距 | system_statusbar_dualrows_firstrow_horizmargin_right | 0 | SystemUI | 开启 system_statusbar_dualrows_firstrow_horizmargin 后，切换本项并比较 右侧间距 | 静态登记，待实机 |
| prefs_system | 状态栏高度 | system_statusbarheight | 11 | SystemUI | 切换本项，复现并比较 状态栏高度 | 静态登记，待实机 |
| prefs_system | 图标大小 | system_statusbar_iconsize | 6 | SystemUI | 切换本项，复现并比较 图标大小 | 静态登记，待实机 |
| prefs_system | 状态栏上边距 | system_statusbar_topmargin | — | SystemUI | 切换本项，复现并比较 状态栏上边距 | 静态登记，待实机 |
| prefs_system | 上边距大小 | system_statusbar_topmargin_val | 1 | SystemUI | 开启 system_statusbar_topmargin 后，切换本项并比较 上边距大小 | 静态登记，待实机 |
| prefs_system | 状态栏水平边距 | system_statusbar_horizmargin | — | SystemUI | 切换本项，复现并比较 状态栏水平边距 | 静态登记，待实机 |
| prefs_system | 左侧间距 | system_statusbar_horizmargin_left | 16 | SystemUI | 开启 system_statusbar_horizmargin 后，切换本项并比较 左侧间距 | 静态登记，待实机 |
| prefs_system | 右侧间距 | system_statusbar_horizmargin_right | 16 | SystemUI | 开启 system_statusbar_horizmargin 后，切换本项并比较 右侧间距 | 静态登记，待实机 |
| prefs_system | 双行文本行间距倍数 | system_statusbar_line_spacing_multiplier | 65 | SystemUI | 切换本项，复现并比较 双行文本行间距倍数 | 静态登记，待实机 |
| prefs_system | 截图时隐藏状态栏 | system_hidestatusbar_whenscreenshot | — | SystemUI + 小米截图 | 触发系统截图；确认截图无状态栏且随后恢复 | 原版两种截图通过；Nuwa 系统截图开关对照通过 |
| prefs_system | 录屏时隐藏状态栏 | system_hidestatusbar_whenscreenrecord | — | SystemUI + 小米录屏 | 录屏开始、结束各核对一次；公开菜单隐藏该项 | 静态登记，待实机 |
| prefs_system | 通知图标限制 | system_maxsbicons | 0 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 通知图标限制 | 静态登记，待实机 |
| prefs_system | 背景色同步 | system_statusbarcolor | false | SystemUI | 切换本项，复现并比较 背景色同步 | 静态登记，待实机 |
| prefs_system | 已选应用 | system_statusbarcolor_apps | — | SystemUI | 开启 system_statusbarcolor 后，切换本项并比较 已选应用 | 静态登记，待实机 |
| prefs_system | 通知中心 | system_cat_drawer | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 通知中心 | 静态登记，待实机 |
| prefs_system | 隐藏清除按钮 | system_removedismiss | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏清除按钮 | 静态登记，待实机 |
| prefs_system | 隐藏通知设置图标 | system_drawer_removeshortcut | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏通知设置图标 | 静态登记，待实机 |
| prefs_system | 隐藏暂无通知消息提示 | system_drawer_remove_emptynotify | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏暂无通知消息提示 | 静态登记，待实机 |
| prefs_system | 时钟设置 | system_cc_clocktweak_cat | — | SystemUI | 切换本项，复现并比较 时钟设置 | 静态登记，待实机 |
| prefs_system | 隐藏日期 | system_drawer_hidedate | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏日期 | 静态登记，待实机 |
| prefs_system | 自定义日期格式 | system_drawer_dateformat |  | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_drawer_hidedate 后，切换本项并比较 自定义日期格式 | 静态登记，待实机 |
| prefs_system | 居中显示 | system_drawer_date_centeralign | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_drawer_hidedate 后，切换本项并比较 居中显示 | 静态登记，待实机 |
| prefs_system | 字体大小 | system_drawer_date_fontsize | 12 | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_drawer_hidedate 后，切换本项并比较 字体大小 | 静态登记，待实机 |
| prefs_system | 快捷应用 | system_shortcut_app | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 快捷应用 | 静态登记，待实机 |
| prefs_system | 时钟应用 | system_clock_app | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 时钟应用 | 静态登记，待实机 |
| prefs_system | 日历应用 | system_calendar_app | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 日历应用 | 静态登记，待实机 |
| prefs_system | 背景模糊 | system_drawer_blur | 100 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 背景模糊 | 静态登记，待实机 |
| prefs_system | 通知 | system_cat_notifications | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 通知 | 静态登记，待实机 |
| prefs_system | 保留通知 | system_notifafterunlock | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 保留通知 | 静态登记，待实机 |
| prefs_system | 允许在锁屏上显示 | system_allownotifonkeyguard | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 允许在锁屏上显示 | 静态登记，待实机 |
| prefs_system | 允许作为悬浮通知 | system_allownotiffloat | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 允许作为悬浮通知 | 静态登记，待实机 |
| prefs_system | 允许修改任何应用的通知 | system_disableanynotif | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 允许修改任何应用的通知 | 静态登记，待实机 |
| prefs_system | 开放通知的重要程度 | system_notifimportance | true | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 开放通知的重要程度 | 已同步，系统设置作用域内可打开四级重要程度选择器 |
| prefs_system | 禁止通知折叠为历史通知 | system_notif_disable_fold | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 禁止通知折叠为历史通知 | 静态登记，待实机 |
| prefs_system | 禁用设备通知 | system_notif_disable_strong_toast | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 禁用设备通知 | 静态登记，待实机 |
| prefs_system | 总是 | system_notif_disable_strong_toast_always | true | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 总是 | 静态登记，待实机 |
| prefs_system | 勿扰模式 | system_notif_disable_strong_toast_dnd | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 勿扰模式 | 静态登记，待实机 |
| prefs_system | 移除每个应用只显示10条通知的限制 | system_morenotif | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 移除每个应用只显示10条通知的限制 | 静态登记，待实机 |
| prefs_system | 着色通知卡片 | system_colorizenotifs | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 着色通知卡片 | 静态登记，待实机 |
| prefs_system | 黑&白名单 | system_colorizenotifs_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_colorizenotifs 后，切换本项并比较 黑&白名单 | 静态登记，待实机 |
| prefs_system | 点击通知时以小窗打开 | system_notify_openinfw | false | SystemUI 通知启动器 | 用白名单内外两个应用分别点击测试通知，核对系统任务窗口类型 | 0.1.23 实机白名单内打开小窗，名单外打开全屏 |
| prefs_system | 启用白名单 | system_notify_openinfw_in_whitelist | false | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_notify_openinfw 后，切换本项并比较 启用白名单 | 静态登记，待实机 |
| prefs_system | 已选应用 | system_notify_openinfw_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_notify_openinfw 后，切换本项并比较 已选应用 | 静态登记，待实机 |
| prefs_system | 亮屏时静音 | system_mutevisiblenotif | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 亮屏时静音 | 静态登记，待实机 |
| prefs_system | 扩展通知菜单 | system_notifrowmenu | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 扩展通知菜单 | 静态登记，待实机 |
| prefs_system | 展开通知 | system_expandnotifs | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 展开通知 | 0.1.23 测试应用观察到自动展开，更多渠道和折叠场景待实机 |
| prefs_system | 黑&白名单 | system_expandnotifs_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_expandnotifs 后，切换本项并比较 黑&白名单 | 静态登记，待实机 |
| prefs_system | 还原简约的折叠视图 | system_minimalnotifview | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 还原简约的折叠视图 | 静态登记，待实机 |
| prefs_system | 打开频道设置 | system_notifchannelsettings | false | SystemUI 通知菜单 + 系统设置 | 长按测试通知并点击设置图标，核对应用和渠道 | 0.1.23 已接入系统通知渠道入口，菜单跳转待实机 |
| prefs_system | 控制中心 | system_cat_qs | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 控制中心 | 静态登记，待实机 |
| prefs_system | 主题样式配置 | system_cc_tile_style_cat | — | SystemUI | 切换本项，复现并比较 主题样式配置 | 静态登记，待实机 |
| prefs_system | 5G开关 | system_fivegtile | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 5G开关 | 静态登记，待实机 |
| prefs_system | 时间悬浮窗开关 | system_cc_floatingtimetile | — | SystemUI | 切换本项，复现并比较 时间悬浮窗开关 | 静态登记，待实机 |
| prefs_system | 刷新频率开关 | system_cc_fpstile | false | SystemUI | 切换本项，复现并比较 刷新频率开关 | 静态登记，待实机 |
| prefs_system | 隐藏日期 | system_cc_hidedate | — | SystemUI | 切换本项，复现并比较 隐藏日期 | 静态登记，待实机 |
| prefs_system | 自定义日期格式 | system_cc_dateformat |  | SystemUI | 开启 system_cc_hidedate 后，切换本项并比较 自定义日期格式 | 静态登记，待实机 |
| prefs_system | 隐藏运营商名称 | system_qs_hideoperator | false | SystemUI | 切换本项，复现并比较 隐藏运营商名称 | 同一进程重建布局后实机确认运营商名称隐藏 |
| prefs_system | 隐藏运营商名称之间的分隔线 | system_cc_hideoperator_delimiter | false | SystemUI | 切换本项，复现并比较 隐藏运营商名称之间的分隔线 | 实机隐藏分隔线并保留运营商名称 |
| prefs_system | 显示步数 | system_cc_show_stepcount | false | SystemUI + 小米健康授权组件 / Health Connect | 打开控制中心；对照步数提供方与显示值 | 小米健康首页、授权组件和控制中心步数一致，开关对照通过 |
| prefs_system | 点击磁贴后自动收起 | system_cc_collapse_after_clicked | false | SystemUI | 切换本项，复现并比较 点击磁贴后自动收起 | 静态登记，待实机 |
| prefs_system | 长按磁贴时以小窗打开 | system_cc_freeform_when_longclick | false | SystemUI | 切换本项，复现并比较 长按磁贴时以小窗打开 | 静态登记，待实机 |
| prefs_system | 隐藏编辑按钮 | system_cc_hide_edit | false | SystemUI | 切换本项，复现并比较 隐藏编辑按钮 | 控制中心底部编辑按钮隐藏与恢复对照通过 |
| prefs_system | 隐藏安全提示 | system_cc_hide_profile_monitoring | false | SystemUI | 切换本项，复现并比较 隐藏安全提示 | 静态登记，待实机 |
| prefs_system | 列数 | system_ccgridcolumns | 4 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 列数 | 静态登记，待实机 |
| prefs_system | 显示亮度百分比 | system_showpct | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 显示亮度百分比 | 静态登记，待实机 |
| prefs_system | 百分比面板的上边距 | system_showpct_top | 26 | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_showpct 后，切换本项并比较 百分比面板的上边距 | 静态登记，待实机 |
| prefs_system | 强制开启控制中心样式切换 | system_cc_enable_style_switch | false | SystemUI | 切换本项，复现并比较 强制开启控制中心样式切换 | 静态登记，待实机 |
| prefs_system | 对调控制中心与通知中心 | system_cc_switch_qsandnotification | — | SystemUI | 切换本项，复现并比较 对调控制中心与通知中心 | 静态登记，待实机 |
| prefs_system | 磁贴振动 | system_qshaptics | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 磁贴振动 | 静态登记，待实机 |
| prefs_system | 忽略系统设置 | system_qshaptics_ignore | false | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_qshaptics 后，切换本项并比较 忽略系统设置 | 静态登记，待实机 |
| prefs_system | 最近任务 | system_cat_recents | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 最近任务 | 静态登记，待实机 |
| prefs_system | 禁用壁纸缩放 | system_recents_disable_wallpaperscale | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 禁用壁纸缩放 | 静态登记，待实机 |
| prefs_system | 隐藏状态栏 | system_recents_hide_statusbar | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏状态栏 | 静态登记，待实机 |
| prefs_system | 移除清理按钮 | system_removecleaner | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 移除清理按钮 | 静态登记，待实机 |
| prefs_system | 清空所有任务 | system_clearalltasks | false | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_removecleaner 后，切换本项并比较 清空所有任务 | 静态登记，待实机 |
| prefs_system | 隐藏最近 | system_hidefromrecents | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏最近 | 静态登记，待实机 |
| prefs_system | 已选应用 | system_hidefromrecents_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_hidefromrecents 后，切换本项并比较 已选应用 | 静态登记，待实机 |
| prefs_system | 背景模糊 | system_recents_blur | 100 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 背景模糊 | 静态登记，待实机 |
| prefs_system | 浮动通知 | system_cat_betterpopups | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 浮动通知 | 静态登记，待实机 |
| prefs_system | 居中显示 | system_betterpopups_center | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 居中显示 | 静态登记，待实机 |
| prefs_system | 通知显示在屏幕顶部 | system_betterpopups_top | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 通知显示在屏幕顶部 | 静态登记，待实机 |
| prefs_system | 展开通知 | system_expandheadups | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 展开通知 | 静态登记，待实机 |
| prefs_system | 黑&白名单 | system_expandheadups_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_expandheadups 后，切换本项并比较 黑&白名单 | 静态登记，待实机 |
| prefs_system | 自动隐藏展开的通知 | system_betterpopups_autoclose_expanded | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 自动隐藏展开的通知 | 静态登记，待实机 |
| prefs_system | 允许浮窗中打开 | system_betterpopups_allowfloat | false | SystemUI 悬浮通知小窗管理器 | 在悬浮通知上触发下拉动作，检查配置名单与原生小窗条件 | 0.1.23 适配当前 ROM 的悬浮通知管理器，下拉待实机 |
| prefs_system | 黑&白名单 | system_betterpopups_allowfloat_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_betterpopups_allowfloat 后，切换本项并比较 黑&白名单 | 静态登记，待实机 |
| prefs_system | 静音时禁止浮动通知 | system_betterpopups_disablewhenmute | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 静音时禁止浮动通知 | 静态登记，待实机 |
| prefs_system | 浮动窗口与分屏 | system_cat_floatingwindows | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 浮动窗口与分屏 | 静态登记，待实机 |
| prefs_system | 记住通知小窗位置 | system_fw_remember_notification_window | false | SystemUI + 小米小窗服务 | 拖动由通知打开的小窗，再次打开并核对位置。横竖屏各验一次 | 0.1.23 实机竖屏拖动、关闭及重开的坐标一致，横屏待实机 |
| prefs_system | 禁用黑名单 | system_fw_noblacklist | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 禁用黑名单 | 静态登记，待实机 |
| prefs_system | 多窗口 | system_fw_splitscreen | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 多窗口 | 静态登记，待实机 |
| prefs_system | 应用间流转以小窗打开 | system_fw_forcein_actionsend | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 应用间流转以小窗打开 | 静态登记，待实机 |
| prefs_system | 启用白名单 | system_fw_forcein_actionsend_in_whitelist | false | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_fw_forcein_actionsend 后，切换本项并比较 启用白名单 | 静态登记，待实机 |
| prefs_system | 已选应用 | system_fw_forcein_actionsend_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_fw_forcein_actionsend 后，切换本项并比较 已选应用 | 静态登记，待实机 |
| prefs_system | 应用锁 | system_cat_applock | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 应用锁 | 静态登记，待实机 |
| prefs_system | 乱序PIN | system_applock_scramblepin | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 乱序PIN | 静态登记，待实机 |
| prefs_system | 不严格的应用锁 | system_applock | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 不严格的应用锁 | 静态登记，待实机 |
| prefs_system | 应用锁超时 | system_applock_timeout | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 应用锁超时 | 静态登记，待实机 |
| prefs_system | 锁定应用列表 | system_applock_list | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 锁定应用列表 | 静态登记，待实机 |
| prefs_system | 跳过应用锁定 | system_applock_skip | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 跳过应用锁定 | 静态登记，待实机 |
| prefs_system | 已选中活动 | system_applock_skip_activities | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_applock_skip 后，切换本项并比较 已选中活动 | 静态登记，待实机 |
| prefs_system | 锁屏 | system_cat_lockscreen | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 锁屏 | 静态登记，待实机 |
| prefs_system | 隐藏状态栏 | system_hidelsstatusbar | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏状态栏 | 静态登记，待实机 |
| prefs_system | 隐藏顶部区域 | system_hidelsclock | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏顶部区域 | 静态登记，待实机 |
| prefs_system | 隐藏勿扰模式通知 | system_lockscreen_hidezenmode | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏勿扰模式通知 | 静态登记，待实机 |
| prefs_system | 移除紧急呼叫 | system_nosos | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 移除紧急呼叫 | 静态登记，待实机 |
| prefs_system | 点击解锁 | system_taptounlock | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 点击解锁 | 静态登记，待实机 |
| prefs_system | 双击熄屏 | system_dttosleep | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 双击熄屏 | 静态登记，待实机 |
| prefs_system | 显示充电数据 | system_charginginfo_cat | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 显示充电数据 | 静态登记，待实机 |
| prefs_system | 显示下次闹钟 | system_lsalarm_cat | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 显示下次闹钟 | 静态登记，待实机 |
| prefs_system | 图标动作 | system_lockscreenshortcuts_cat | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 图标动作 | 静态登记，待实机 |
| prefs_system | 专辑封面设为壁纸 | system_albumartonlock_cat | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 专辑封面设为壁纸 | 静态登记，待实机 |
| prefs_system | 增强屏幕锁 | system_securelock | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 增强屏幕锁 | 静态登记，待实机 |
| prefs_system | 加固快速设置 | system_secureqs_cat | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 加固快速设置 | 静态登记，待实机 |
| prefs_system | 乱序PIN | system_scramblepin | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 乱序PIN | 静态登记，待实机 |
| prefs_system | 开机免密 | system_nopassword | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 开机免密 | 静态登记，安全设置专项 |
| prefs_system | 取消每72小时执行一次强认证的要求 | system_lockscreen_disable_strongauth_72h | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 取消每72小时执行一次强认证的要求 | 静态登记，安全设置专项 |
| prefs_system | 禁用屏幕锁 | system_noscreenlock_cat | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 禁用屏幕锁 | 静态登记，待实机 |
| prefs_system | 解锁证书 | system_credentials | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 解锁证书 | 静态登记，待实机 |
| prefs_system | 其他 | system_cat_other | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 其他 | 静态登记，待实机 |
| prefs_system | 允许所有应用强制开启深色模式 | system_force_darken_allapps | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 允许所有应用强制开启深色模式 | 静态登记，待实机 |
| prefs_system | 查看已保存Wi-Fi密码 | system_wifipassword | true | com.android.settings（MiuiSavedAccessPointsWifiSettings） | 打开已保存 Wi-Fi 列表确认按钮替换与弹窗打开 | 候选 12 Stage 1 PASS（纳入 `VERIFIED_KEYS`）：DEX 签名全匹配，实机 11 个 `btn_delete` 替换为「查看」并可打开/关闭透明弹窗，零崩溃零敏感记录；保留限制：dialog DOM/可选中性待人工抽检 |
| prefs_system | 扩展电源菜单 | system_epm | false | SystemUI 电源菜单 | 打开电源菜单；核对选项文本，确认和取消分开验证 | 静态登记，待实机 |
| prefs_system | 允许降级 | system_downgrade | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 允许降级 | 静态登记，安全设置专项 |
| prefs_system | 禁用签名认证 | system_apksign | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 禁用签名认证 | 静态登记，待实机 |
| prefs_system | 禁用系统完整性检查 | system_disableintegrity | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 禁用系统完整性检查 | 静态登记，安全设置专项 |
| prefs_system | 禁用弹性滚动 | system_nooverscroll | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 禁用弹性滚动 | 静态登记，待实机 |
| prefs_system | 已选应用 | system_nooverscroll_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_nooverscroll 后，切换本项并比较 已选应用 | 静态登记，待实机 |
| prefs_system | 禁用安全内容保护 | system_removesecure | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 禁用安全内容保护 | 静态登记，安全设置专项 |
| prefs_system | 移除启动应用确认 | system_remove_startactconfirm | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 移除启动应用确认 | 静态登记，待实机 |
| prefs_system | 隐藏低电量警告 | system_hidelowbatwarn | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏低电量警告 | 静态登记，待实机 |
| prefs_system | 隐藏禁用触摸的警告 | system_hideproxywarn | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏禁用触摸的警告 | 静态登记，待实机 |
| prefs_system | 壁纸缩放级别 | system_other_wallpaper_scale | 6 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 壁纸缩放级别 | 静态登记，待实机 |
| prefs_system | 清理共享菜单 | system_cleanshare | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 清理共享菜单 | 静态登记，待实机 |
| prefs_system | 已选应用 | system_cleanshare_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_cleanshare 后，切换本项并比较 已选应用 | 静态登记，待实机 |
| prefs_system | 测试菜单 | system_cleanshare_test | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_cleanshare 后，切换本项并比较 测试菜单 | 静态登记，待实机 |
| prefs_system | 清理打开方式菜单 | system_cleanopenwith | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 清理打开方式菜单 | 静态登记，待实机 |
| prefs_system | 已选应用 | system_cleanopenwith_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_cleanopenwith 后，切换本项并比较 已选应用 | 静态登记，待实机 |
| prefs_system | 测试菜单 | system_cleanopenwith_test | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_cleanopenwith 后，切换本项并比较 测试菜单 | 静态登记，待实机 |
| prefs_system | 阻止应用强制关闭 | system_forceclose | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 阻止应用强制关闭 | 静态登记，待实机 |
| prefs_system | 已选应用 | system_forceclose_apps | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_forceclose 后，切换本项并比较 已选应用 | 静态登记，待实机 |
| prefs_system | 截图配置 | system_screenshot_cat | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 截图配置 | 静态登记，待实机 |
| prefs_system | 截图时隐藏叠加层 | system_screenshot_overlay | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 截图时隐藏叠加层 | 静态登记，待实机 |
| prefs_system | 相册截图目录 | system_gallery_screenshots_path | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 相册截图目录 | 静态登记，待实机 |
| prefs_system | 折叠对话框 | system_volumeblur_collapsed | 0 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 折叠对话框 | 静态登记，待实机 |
| prefs_system | 展开对话框 | system_volumeblur_expanded | 0 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 展开对话框 | 静态登记，待实机 |
| prefs_system_alarmonlock | 启用模块 | system_lsalarm | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 启用模块 | 已同步并实机确认显示下一次闹钟 |
| prefs_system_alarmonlock | 显示全部闹钟 | system_lsalarm_all | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 显示全部闹钟 | 静态登记，待实机 |
| prefs_system_alarmonlock | 显示格式 | system_lsalarm_format | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 显示格式 | 静态登记，待实机 |
| prefs_system_albumartonlock | 启用模块 | system_albumartonlock | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 启用模块 | 静态登记，待实机 |
| prefs_system_albumartonlock | 灰度 | system_albumartonlock_gray | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 灰度 | 静态登记，待实机 |
| prefs_system_albumartonlock | 专辑封面模糊 | system_albumartonlock_blur | 0 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 专辑封面模糊 | 静态登记，待实机 |
| prefs_system_albumartonlock | 专辑封面缩放 | system_albumartonlock_scale | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 专辑封面缩放 | 静态登记，待实机 |
| prefs_system_autobrightness | 启用模块 | system_autobrightness | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 启用模块 | 静态登记，待实机 |
| prefs_system_autobrightness | 自动亮度最小值 | system_autobrightness_limitmin | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 自动亮度最小值 | 静态登记，待实机 |
| prefs_system_autobrightness | system_autobrightness_min | system_autobrightness_min | 25 | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_autobrightness_limitmin 后，切换本项并比较 system_autobrightness_min | 静态登记，待实机 |
| prefs_system_autobrightness | 最大自动亮度 | system_autobrightness_limitmax | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 最大自动亮度 | 静态登记，待实机 |
| prefs_system_autobrightness | system_autobrightness_max | system_autobrightness_max | 75 | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_autobrightness_limitmax 后，切换本项并比较 system_autobrightness_max | 静态登记，待实机 |
| prefs_system_batteryindicator | 启用模块 | system_batteryindicator | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 启用模块 | 静态登记，待实机 |
| prefs_system_batteryindicator | 垂直对齐 | system_batteryindicator_align | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 垂直对齐 | 静态登记，待实机 |
| prefs_system_batteryindicator | 限制可见性 | system_batteryindicator_limitvis | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 限制可见性 | 静态登记，待实机 |
| prefs_system_batteryindicator | 圆角 | system_batteryindicator_rounded | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 圆角 | 静态登记，待实机 |
| prefs_system_batteryindicator | @string/array_align_center | system_batteryindicator_centered | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 @string/array_align_center | 静态登记，待实机 |
| prefs_system_batteryindicator | 电量条高度 | system_batteryindicator_height | 5 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 电量条高度 | 静态登记，待实机 |
| prefs_system_batteryindicator | 水平边距 | system_batteryindicator_padding | 0 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 水平边距 | 静态登记，待实机 |
| prefs_system_batteryindicator | 透明度 | system_batteryindicator_transp | 0 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 透明度 | 静态登记，待实机 |
| prefs_system_batteryindicator | 发光 | system_batteryindicator_glow | 0 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 发光 | 静态登记，待实机 |
| prefs_system_batteryindicator | 颜色 | system_batteryindicator_color | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 颜色 | 静态登记，待实机 |
| prefs_system_batteryindicator | 满电颜色 | system_batteryindicator_colorval1 | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 满电颜色 | 静态登记，待实机 |
| prefs_system_batteryindicator | 低电量颜色 | system_batteryindicator_colorval2 | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 低电量颜色 | 静态登记，待实机 |
| prefs_system_batteryindicator | 省电模式颜色 | system_batteryindicator_colorval3 | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 省电模式颜色 | 静态登记，待实机 |
| prefs_system_batteryindicator | 充电颜色 | system_batteryindicator_colorval4 | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 充电颜色 | 静态登记，待实机 |
| prefs_system_batteryindicator | 低电量水平 | system_batteryindicator_lowlevel | 15 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 低电量水平 | 静态登记，待实机 |
| prefs_system_batteryindicator | 测试 | system_batteryindicator_test | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 测试 | 静态登记，待实机 |
| prefs_system_cat | 屏幕 | system_cat_screen | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 屏幕 | 静态登记，待实机 |
| prefs_system_cat | 声音 | system_cat_audio | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 声音 | 静态登记，待实机 |
| prefs_system_cat | 振动 | system_cat_vibration | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 振动 | 静态登记，待实机 |
| prefs_system_cat | Toast | system_cat_toasts | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 Toast | 静态登记，待实机 |
| prefs_system_cat | 状态栏 | system_cat_statusbar | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 状态栏 | 静态登记，待实机 |
| prefs_system_cat | 通知中心 | system_cat_drawer | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 通知中心 | 静态登记，待实机 |
| prefs_system_cat | 通知 | system_cat_notifications | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 通知 | 静态登记，待实机 |
| prefs_system_cat | 控制中心 | system_cat_qs | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 控制中心 | 静态登记，待实机 |
| prefs_system_cat | 最近任务 | system_cat_recents | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 最近任务 | 静态登记，待实机 |
| prefs_system_cat | 浮动通知 | system_cat_betterpopups | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 浮动通知 | 静态登记，待实机 |
| prefs_system_cat | 浮动窗口与分屏 | system_cat_floatingwindows | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 浮动窗口与分屏 | 静态登记，待实机 |
| prefs_system_cat | 应用锁 | system_cat_applock | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 应用锁 | 静态登记，待实机 |
| prefs_system_cat | 锁屏 | system_cat_lockscreen | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 锁屏 | 静态登记，待实机 |
| prefs_system_cat | 其他 | system_cat_other | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 其他 | 静态登记，待实机 |
| prefs_system_charginginfo | 启用模块 | system_charginginfo | false | SystemUI 锁屏充电提示 | 锁屏实际插线、拔线和重插；核对原生提示和单项读数 | 锁屏显示四项读数，实际拔线消失，重插后恢复 |
| prefs_system_charginginfo | 显示方式 | system_charginginfo_view | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 显示方式 | 静态登记，待实机 |
| prefs_system_charginginfo | 充电电流 | system_charginginfo_current | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 充电电流 | 锁屏实机已显示安培读数 |
| prefs_system_charginginfo | 电池电压 | system_charginginfo_voltage | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 电池电压 | 锁屏实机已显示电池侧电压 |
| prefs_system_charginginfo | 功率 | system_charginginfo_wattage | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 功率 | 锁屏实机已显示电池侧功率 |
| prefs_system_charginginfo | 电池温度 | system_charginginfo_temp | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 电池温度 | 锁屏实机已显示电池温度 |
| prefs_system_controlcenter_clock | 时钟强制使用系统字体 | system_qs_force_systemfonts | false | SystemUI | 切换本项，复现并比较 时钟强制使用系统字体 | 静态登记，待实机 |
| prefs_system_controlcenter_clock | 下拉时关闭时钟动画 | system_qs_disable_fakeclock_anim | — | SystemUI | 切换本项，复现并比较 下拉时关闭时钟动画 | 静态登记，待实机 |
| prefs_system_controlcenter_clock | 居中显示 | system_cc_clock_centeralign | false | SystemUI | 切换本项，复现并比较 居中显示 | 静态登记，待实机 |
| prefs_system_controlcenter_clock | 启用模块 | system_cc_clocktweak | false | SystemUI | 切换本项，复现并比较 启用模块 | 静态登记，待实机 |
| prefs_system_controlcenter_clock | 字体大小 | system_cc_clock_fontsize | 9 | SystemUI | 切换本项，复现并比较 字体大小 | 静态登记，待实机 |
| prefs_system_controlcenter_clock | 上下偏移量 | system_cc_clock_verticaloffset | 10 | SystemUI | 切换本项，复现并比较 上下偏移量 | 静态登记，待实机 |
| prefs_system_controlcenter_clock | 设置格式 | system_cc_clock_customformat |  | SystemUI | 切换本项，复现并比较 设置格式 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 圆角矩形磁贴 | system_cc_tile_roundedrect | false | SystemUI | 切换本项，复现并比较 圆角矩形磁贴 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 蓝牙和手电筒以大磁贴显示 | system_cc_btandtorch_ascard | false | SystemUI | 切换本项，复现并比较 蓝牙和手电筒以大磁贴显示 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 已启用磁贴 | system_cc_tile_enabled_color | — | SystemUI | 切换本项，复现并比较 已启用磁贴 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 动态颜色 | system_cc_tile_enabled_color_usemonet | — | SystemUI | 开启 system_cc_tile_enabled_color 后，切换本项并比较 动态颜色 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 背景色 | system_cc_tile_enabled_color_custom | — | SystemUI | 开启 system_cc_tile_enabled_color_usemonet 后，切换本项并比较 背景色 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 图标颜色 | system_cc_tile_enabled_iconcolor_custom | — | SystemUI | 开启 system_cc_tile_enabled_color 后，切换本项并比较 图标颜色 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 已启用大磁贴 | system_cc_card_enabled_color | — | SystemUI | 切换本项，复现并比较 已启用大磁贴 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 背景色 | system_cc_card_enabled_color_custom | — | SystemUI | 开启 system_cc_card_enabled_color 后，切换本项并比较 背景色 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 图标颜色 | system_cc_card_enabled_iconcolor_custom | — | SystemUI | 开启 system_cc_card_enabled_color 后，切换本项并比较 图标颜色 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 主文字颜色 | system_cc_card_enabled_primary_textcolor | — | SystemUI | 开启 system_cc_card_enabled_color 后，切换本项并比较 主文字颜色 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 辅助文本颜色 | system_cc_card_enabled_secondary_textcolor | — | SystemUI | 开启 system_cc_card_enabled_color 后，切换本项并比较 辅助文本颜色 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 音量和亮度滑块 | system_cc_slider_color_enable | — | SystemUI | 切换本项，复现并比较 音量和亮度滑块 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 进度条颜色 | system_cc_slider_progress_color | — | SystemUI | 开启 system_cc_slider_color_enable 后，切换本项并比较 进度条颜色 | 静态登记，待实机 |
| prefs_system_controlcenter_themestyle | 图标颜色 | system_cc_slider_icon_color | — | SystemUI | 开启 system_cc_slider_color_enable 后，切换本项并比较 图标颜色 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 米客网速指示器 | system_netspeed_independent | false | SystemUI 右侧状态栏 | 关闭原生网速，分别在 Wi-Fi 与移动数据下确认右侧读数更新 | 系统原生网速关闭，Wi-Fi 与移动数据右侧读数均更新 |
| prefs_system_detailednetspeed | 网速更新间隔 | system_netspeedinterval | 4 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 网速更新间隔 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 样式 | system_detailednetspeed_style | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 样式 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 指示器图标 | system_detailednetspeed_icon | 2 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 指示器图标 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 网速隐藏 B/s 单位 | system_detailednetspeed_secunit | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 网速隐藏 B/s 单位 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 慢速水平 | system_detailednetspeed_lowlevel | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 慢速水平 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 隐藏慢速 | system_detailednetspeed_low | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏慢速 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 文字样式与时钟保持一致 | system_netspeed_use_clock_style | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 文字样式与时钟保持一致 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 加粗 | system_netspeed_boldfont | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 加粗 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 网速字体大小 | system_netspeed_fontsize | 13 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 网速字体大小 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 固定宽度以防相邻元素左右抖动 | system_netspeed_fixedcontent_width | 10 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 固定宽度以防相邻元素左右抖动 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 左侧间距 | system_netspeed_leftmargin | 0 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 左侧间距 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 右侧间距 | system_netspeed_rightmargin | 0 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 右侧间距 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 上下偏移量 | system_netspeed_verticaloffset | 8 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 上下偏移量 | 静态登记，待实机 |
| prefs_system_detailednetspeed | 水平对齐 | system_detailednetspeed_align | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 水平对齐 | 静态登记，待实机 |
| prefs_system_hideicons | 电池图片 | system_statusbaricons_battery1 | false | SystemUI 电池视图 | 切换本项，复现并比较 电池图片 | Nuwa 0.1.1 实机确认电池图片可隐藏 |
| prefs_system_hideicons | 电池百分比符号 | system_statusbaricons_battery4 | false | SystemUI 电池视图 | 切到外置电量样式，对照数字和百分号 | 实机外置电量样式中，开启后仅隐藏百分号 |
| prefs_system_hideicons | 隐藏电量文字但显示在控制中心 | system_statusbaricons_battery2 | false | SystemUI 电池视图 | 切换本项，复现并比较 隐藏电量文字但显示在控制中心 | 状态栏及锁屏保留电池轮廓并隐藏内嵌数字，控制中心仍显示电量 |
| prefs_system_hideicons | 充电指示器 | system_statusbaricons_battery3 | false | SystemUI 电池视图 | 切换本项，复现并比较 充电指示器 | 实机充电时确认闪电图标可隐藏 |
| prefs_system_hideicons | 隐私指示 | system_statusbaricons_privacy_prompt | — | SystemUI | 切换本项，复现并比较 隐私指示 | 静态登记，待实机 |
| prefs_system_hideicons | 时钟 | system_statusbaricons_clock | false | SystemUI | 切换本项，复现并比较 时钟 | 静态登记，待实机 |
| prefs_system_hideicons | 闹钟 | system_statusbaricons_alarm | false | SystemUI | 切换本项，复现并比较 闹钟 | 静态登记，待实机 |
| prefs_system_hideicons | 选择闹钟图标的可见性 | system_statusbaricons_alarmn | 0 | SystemUI | 开启 system_statusbaricons_alarm 后，切换本项并比较 选择闹钟图标的可见性 | 静态登记，待实机 |
| prefs_system_hideicons | 蓝牙 | system_statusbaricons_bluetoothicn | false | SystemUI 蓝牙槽位 | 蓝牙图标可见时，开关前后读取槽位可见性 | 原版恢复通过；Nuwa 蓝牙槽位开关对照通过 |
| prefs_system_hideicons | 蓝牙电量 | system_statusbaricons_btbattery | false | SystemUI 蓝牙电量槽位 | 连接能上报电量的耳机，对照蓝牙电量槽位 | 耳机实际报告电量，隐藏开关关闭时槽位可见，开启时不可见 |
| prefs_system_hideicons | 蓝牙设备解锁 | system_statusbaricons_ble_unlock | false | SystemUI | 切换本项，复现并比较 蓝牙设备解锁 | 静态登记，安全设置专项 |
| prefs_system_hideicons | 移动网络信号 | system_statusbaricons_signal | false | SystemUI 移动信号视图 | 双卡在线；分别核对 Wi-Fi 连上和断开 | Wi-Fi 条件下双卡视图开关对照通过；始终隐藏模式待验 |
| prefs_system_hideicons | 仅连接至Wi-Fi时 | system_statusbaricons_signal_wificonnected | false | SystemUI | 双卡在线并开启信号隐藏；同进程核对 Wi-Fi 连接、断开、重连 | 开启时连接隐藏、断开恢复、重连隐藏；关闭后三态均可见 |
| prefs_system_hideicons | 非上网卡 | system_statusbaricons_sim_nodata | false | SystemUI | 切换本项，复现并比较 非上网卡 | 静态登记，待实机 |
| prefs_system_hideicons | 无SIM卡 | system_statusbaricons_nosims | false | SystemUI | 切换本项，复现并比较 无SIM卡 | 静态登记，待实机 |
| prefs_system_hideicons | Wi-Fi | system_statusbaricons_wifi | false | SystemUI Wi-Fi ViewModel | Wi-Fi 已连接时，开关前后核对图标 | 保持 Wi-Fi 连接，图标隐藏与恢复对照通过 |
| prefs_system_hideicons | 辅助 WLAN | system_statusbaricons_dualwifi | false | SystemUI | 切换本项，复现并比较 辅助 WLAN | 静态登记，待实机 |
| prefs_system_hideicons | VoWiFi | system_statusbaricons_vowifi | false | SystemUI | 切换本项，复现并比较 VoWiFi | 静态登记，待实机 |
| prefs_system_hideicons | 漫游 | system_statusbaricons_roaming | false | SystemUI | 切换本项，复现并比较 漫游 | 静态登记，待实机 |
| prefs_system_hideicons | 飞行模式 | system_statusbaricons_airplane | false | SystemUI | 切换本项，复现并比较 飞行模式 | 静态登记，待实机 |
| prefs_system_hideicons | HD图标 | system_statusbaricons_volte | false | SystemUI 运营商策略 | 运营商启用 VoLTE 且图标可见时，比较开关前后 | 原开关对照使运营商策略 hideVolte 生效；独立图标外观待验 |
| prefs_system_hideicons | VPN | system_statusbaricons_vpn | false | SystemUI | 切换本项，复现并比较 VPN | 静态登记，待实机 |
| prefs_system_hideicons | NFC | system_statusbaricons_nfc | false | SystemUI | 切换本项，复现并比较 NFC | 静态登记，待实机 |
| prefs_system_hideicons | GPS | system_statusbaricons_gps | false | SystemUI | 切换本项，复现并比较 GPS | 静态登记，待实机 |
| prefs_system_hideicons | 热点 | system_statusbaricons_hotspot | false | SystemUI | 切换本项，复现并比较 热点 | 静态登记，待实机 |
| prefs_system_hideicons | 工作配置 | system_statusbaricons_profile | false | SystemUI | 切换本项，复现并比较 工作配置 | 静态登记，待实机 |
| prefs_system_hideicons | 声音情景 | system_statusbaricons_sound | false | SystemUI | 切换本项，复现并比较 声音情景 | 静态登记，待实机 |
| prefs_system_hideicons | 勿扰模式 | system_statusbaricons_dnd | false | SystemUI | 切换本项，复现并比较 勿扰模式 | 静态登记，待实机 |
| prefs_system_hideicons | 手机分身 | system_statusbaricons_secondspace | false | SystemUI | 切换本项，复现并比较 手机分身 | 静态登记，待实机 |
| prefs_system_hideicons | 隐身模式 | system_statusbaricons_privacy | false | SystemUI | 切换本项，复现并比较 隐身模式 | 静态登记，待实机 |
| prefs_system_hideicons | 耳机 | system_statusbaricons_headset | false | SystemUI | 切换本项，复现并比较 耳机 | 静态登记，待实机 |
| prefs_system_hideicons | 无线耳机 | system_statusbaricons_wireless_headset | false | SystemUI | 切换本项，复现并比较 无线耳机 | 静态登记，待实机 |
| prefs_system_hideicons | 通话：麦克风静音 | system_statusbaricons_mute | false | SystemUI | 切换本项，复现并比较 通话：麦克风静音 | 静态登记，待实机 |
| prefs_system_hideicons | 通话：免提 | system_statusbaricons_speaker | false | SystemUI | 切换本项，复现并比较 通话：免提 | 静态登记，待实机 |
| prefs_system_hideicons | 通话：录音 | system_statusbaricons_record | false | SystemUI | 切换本项，复现并比较 通话：录音 | 静态登记，待实机 |
| prefs_system_lockscreenshortcuts | 启用模块 | system_lockscreenshortcuts | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 启用模块 | 静态登记，待实机 |
| prefs_system_lockscreenshortcuts | 长按右侧图标动作 | system_lockscreenshortcuts_right | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 长按右侧图标动作 | 静态登记，待实机 |
| prefs_system_lockscreenshortcuts | 长按左侧图标时切换手电筒 | system_lockscreenshortcuts_left_tapaction | — | SystemUI / 系统框架 / 系统应用（按功能） | 开启 system_lockscreenshortcuts 后，切换本项并比较 长按左侧图标时切换手电筒 | 静态登记，待实机 |
| prefs_system_noscreenlock | 启用模块 | system_noscreenlock_act | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 启用模块 | 静态登记，待实机 |
| prefs_system_noscreenlock | 禁用屏幕锁 | system_noscreenlock | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 禁用屏幕锁 | 静态登记，待实机 |
| prefs_system_noscreenlock | 开机后需要验证 | system_noscreenlock_req | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 开机后需要验证 | 静态登记，待实机 |
| prefs_system_noscreenlock | 可信Wi-Fi网络 | system_noscreenlock_wifi | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 可信Wi-Fi网络 | 静态登记，待实机 |
| prefs_system_noscreenlock | 可信蓝牙设备 | system_noscreenlock_bt | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 可信蓝牙设备 | 静态登记，待实机 |
| prefs_system_screenshot | 启用模块 | system_screenshot | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 启用模块 | 静态登记，待实机 |
| prefs_system_screenshot | 存放目录 | system_screenshot_path | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 存放目录 | 静态登记，待实机 |
| prefs_system_secureqs | 启用模块 | system_secureqs | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 启用模块 | 静态登记，待实机 |
| prefs_system_secureqs | 保持打开 | system_secureqs_keepopened | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 保持打开 | 静态登记，待实机 |
| prefs_system_secureqs | Wi-Fi | system_secureqs_wifi | true | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 Wi-Fi | 静态登记，待实机 |
| prefs_system_secureqs | 蓝牙 | system_secureqs_bt | true | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 蓝牙 | 静态登记，待实机 |
| prefs_system_secureqs | 移动数据 | system_secureqs_mobiledata | true | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 移动数据 | 静态登记，待实机 |
| prefs_system_secureqs | 飞行模式 | system_secureqs_airplane | true | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 飞行模式 | 静态登记，待实机 |
| prefs_system_secureqs | 位置 | system_secureqs_location | true | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 位置 | 静态登记，待实机 |
| prefs_system_secureqs | 热点 | system_secureqs_hotspot | true | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 热点 | 静态登记，待实机 |
| prefs_system_secureqs | NFC | system_secureqs_nfc | true | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 NFC | 静态登记，待实机 |
| prefs_system_secureqs | 同步 | system_secureqs_sync | true | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 同步 | 静态登记，待实机 |
| prefs_system_secureqs | 所有第三方磁贴 | system_secureqs_custom | true | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 所有第三方磁贴 | 静态登记，待实机 |
| prefs_system_statusbar_batterystyle | 启用模块 | system_statusbar_batterystyle | false | SystemUI | 切换本项，复现并比较 启用模块 | 静态登记，待实机 |
| prefs_system_statusbar_batterystyle | 交换电池的图标和百分比位置 | system_statusbaricons_swap_batteryicon_percentage | false | SystemUI | 开启 system_statusbar_batterystyle 后，切换本项并比较 交换电池的图标和百分比位置 | 静态登记，待实机 |
| prefs_system_statusbar_batterystyle | 字体大小 | system_statusbar_batterystyle_fontsize | 15 | SystemUI | 切换本项，复现并比较 字体大小 | 静态登记，待实机 |
| prefs_system_statusbar_batterystyle | 百分比符号字体大小 | system_statusbar_batterystyle_mark_fontsize | 15 | SystemUI | 切换本项，复现并比较 百分比符号字体大小 | 静态登记，待实机 |
| prefs_system_statusbar_batterystyle | 加粗 | system_statusbar_batterystyle_bold | false | SystemUI | 切换本项，复现并比较 加粗 | 静态登记，待实机 |
| prefs_system_statusbar_batterystyle | 左侧间距 | system_statusbar_batterystyle_leftmargin | 0 | SystemUI | 切换本项，复现并比较 左侧间距 | 静态登记，待实机 |
| prefs_system_statusbar_batterystyle | 右侧间距 | system_statusbar_batterystyle_rightmargin | 0 | SystemUI | 切换本项，复现并比较 右侧间距 | 静态登记，待实机 |
| prefs_system_statusbar_batterystyle | 上下偏移量 | system_statusbar_batterystyle_verticaloffset | 8 | SystemUI | 切换本项，复现并比较 上下偏移量 | 静态登记，待实机 |
| prefs_system_statusbar_batterystyle | 百分比符号上下偏移量 | system_statusbar_batterystyle_mark_verticaloffset | 17 | SystemUI | 切换本项，复现并比较 百分比符号上下偏移量 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 启用模块 | system_statusbar_batterytempandcurrent | false | SystemUI 状态栏 | 对照同时段的电池电流、电压和显示的功率 | 实机右侧电流与功率模式显示 |
| prefs_system_statusbar_batterytempandcurrent | 显示内容 | system_statusbar_batterytempandcurrent_content | 1 | SystemUI | 切换本项，复现并比较 显示内容 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 隐藏单位 | system_statusbar_batterytempandcurrent_hideunit | 0 | SystemUI | 切换本项，复现并比较 隐藏单位 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 右侧显示 | system_statusbar_batterytempandcurrent_atright | false | SystemUI | 切换本项，复现并比较 右侧显示 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 温度总显示成小数 | system_statusbar_batterytempandcurrent_temp_decimal | false | SystemUI | 切换本项，复现并比较 温度总显示成小数 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 电流总显示正值 | system_statusbar_batterytempandcurrent_positive | false | SystemUI | 切换本项，复现并比较 电流总显示正值 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 修复某些设备的电流值比例 | system_statusbar_batterytempandcurrent_fixcurrentratio | false | SystemUI | 切换本项，复现并比较 修复某些设备的电流值比例 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 单排显示 | system_statusbar_batterytempandcurrent_singlerow | false | SystemUI | 切换本项，复现并比较 单排显示 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 反序 | system_statusbar_batterytempandcurrent_reverseorder | false | SystemUI | 切换本项，复现并比较 反序 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 仅在充电时显示 | system_statusbar_batterytempandcurrent_incharge | false | SystemUI | 切换本项，复现并比较 仅在充电时显示 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 字体大小 | system_statusbar_batterytempandcurrent_fontsize | 16 | SystemUI | 切换本项，复现并比较 字体大小 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 加粗 | system_statusbar_batterytempandcurrent_bold | false | SystemUI | 切换本项，复现并比较 加粗 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 水平对齐 | system_statusbar_batterytempandcurrent_align | 1 | SystemUI | 切换本项，复现并比较 水平对齐 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 固定宽度以防相邻元素左右抖动 | system_statusbar_batterytempandcurrent_fixedcontent_width | 10 | SystemUI | 切换本项，复现并比较 固定宽度以防相邻元素左右抖动 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 左侧间距 | system_statusbar_batterytempandcurrent_leftmargin | 8 | SystemUI | 切换本项，复现并比较 左侧间距 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 右侧间距 | system_statusbar_batterytempandcurrent_rightmargin | 8 | SystemUI | 切换本项，复现并比较 右侧间距 | 静态登记，待实机 |
| prefs_system_statusbar_batterytempandcurrent | 上下偏移量 | system_statusbar_batterytempandcurrent_verticaloffset | 8 | SystemUI | 切换本项，复现并比较 上下偏移量 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 格式中使用tq显示天气信息 | system_statusbar_enable_weather_param | — | SystemUI + com.miui.weather2 | 启用自定义时钟格式含 `tq` 后核对状态栏/CC 时钟天气文本 | 候选 12 Phase B PASS：实测 `HH:mm:ss tq` 在状态栏渲染 `14:26:45 小雨 8°C`（非字面 `tq`），LSPosed 零错误；宽格式在灵动岛旁尾部温度略有裁切（宽度限制） |
| prefs_system_statusbar_clock | 启用模块 | system_statusbar_clocktweak | false | SystemUI | 切换本项，复现并比较 启用模块 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 字体大小 | system_statusbar_clock_fontsize | 13 | SystemUI | 切换本项，复现并比较 字体大小 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 双行文本行间距倍数 | system_statusbar_clock_line_spacing_multiplier | 65 | SystemUI | 切换本项，复现并比较 双行文本行间距倍数 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 水平对齐 | system_statusbar_clock_align | 1 | SystemUI | 切换本项，复现并比较 水平对齐 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 加粗 | system_statusbar_clock_bold | false | SystemUI | 切换本项，复现并比较 加粗 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 显示彩色背景 | system_statusbar_clock_chip | false | SystemUI | 切换本项，复现并比较 显示彩色背景 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 动态颜色 | system_statusbar_clock_chip_usemonet | — | SystemUI | 开启 system_statusbar_clock_chip 后，切换本项并比较 动态颜色 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 垂直渐变 | system_statusbar_clock_chip_orientation_vertical | — | SystemUI | 开启 system_statusbar_clock_chip 后，切换本项并比较 垂直渐变 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 开始颜色 | system_statusbar_clock_chip_startcolor | — | SystemUI | 开启 system_statusbar_clock_chip 后，切换本项并比较 开始颜色 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 结束颜色 | system_statusbar_clock_chip_endcolor | — | SystemUI | 开启 system_statusbar_clock_chip 后，切换本项并比较 结束颜色 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 自定义文字颜色 | system_statusbar_clock_chip_customtextcolor | — | SystemUI | 开启 system_statusbar_clock_chip_usemonet 后，切换本项并比较 自定义文字颜色 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 自定义颜色 | system_statusbar_clock_chip_textcolor | — | SystemUI | 开启 system_statusbar_clock_chip_customtextcolor 后，切换本项并比较 自定义颜色 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 水平边距 | system_statusbar_clock_chip_horizpadding | 0 | SystemUI | 开启 system_statusbar_clock_chip 后，切换本项并比较 水平边距 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 垂直边距 | system_statusbar_clock_chip_verticalpadding | 0 | SystemUI | 开启 system_statusbar_clock_chip 后，切换本项并比较 垂直边距 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 圆角半径 | system_statusbar_clock_chip_radius | 0 | SystemUI | 开启 system_statusbar_clock_chip 后，切换本项并比较 圆角半径 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 左侧间距 | system_statusbar_clock_leftmargin | 0 | SystemUI | 切换本项，复现并比较 左侧间距 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 右侧间距 | system_statusbar_clock_rightmargin | 0 | SystemUI | 切换本项，复现并比较 右侧间距 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 上下偏移量 | system_statusbar_clock_verticaloffset | 8 | SystemUI | 切换本项，复现并比较 上下偏移量 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 显示秒 | system_statusbar_clock_show_seconds | false | SystemUI | 切换本项，复现并比较 显示秒 | 实机状态栏秒数正常刷新 |
| prefs_system_statusbar_clock | 固定宽度以防相邻元素左右抖动 | system_statusbar_clock_fixedcontent_width | 10 | SystemUI | 切换本项，复现并比较 固定宽度以防相邻元素左右抖动 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 24小时制 | system_statusbar_clock_24hour_format | false | SystemUI | 切换本项，复现并比较 24小时制 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 显示时段 | system_statusbar_clock_show_ampm | false | SystemUI | 切换本项，复现并比较 显示时段 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 小时补0 | system_statusbar_clock_leadingzero | false | SystemUI | 切换本项，复现并比较 小时补0 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 开启自定义格式 | system_statusbar_clock_customformat_enable | — | SystemUI | 切换本项，复现并比较 开启自定义格式 | 静态登记，待实机 |
| prefs_system_statusbar_clock | 设置格式 | system_statusbar_clock_customformat |  | SystemUI | 开启 system_statusbar_clock_customformat_enable 后，切换本项并比较 设置格式 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 完全隐藏 | system_statusbar_mobiletype_show_never | — | SystemUI | 切换本项，复现并比较 完全隐藏 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | Wi-Fi连接时也显示 | system_statusbar_mobiletype_show_wificonnected | — | SystemUI | 切换本项，复现并比较 Wi-Fi连接时也显示 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 隐藏移动网络活动指示器 | system_networkindicator_mobile | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 隐藏移动网络活动指示器 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 4G显示LTE图标 | system_4gtolte | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 4G显示LTE图标 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 移动网络类型单独显示 | system_statusbar_mobiletype_single | — | SystemUI 移动信号 | 移动数据在线；核对网标位置及重复图标 | 0.1.23 实机断开 Wi-Fi 后显示独立 5G 网标，数据卡切换待实机 |
| prefs_system_statusbar_mobilesignal | 显示在信号左侧 | system_statusbar_mobiletype_single_atleft | — | SystemUI | 开启 system_statusbar_mobiletype_single 后，切换本项并比较 显示在信号左侧 | 0.1.23 实机确认网标视图已置于信号左侧，数据图标外观待实机 |
| prefs_system_statusbar_mobilesignal | 自定义移动网络类型 | system_statusbar_mobile_showname |  | SystemUI | 开启 system_statusbar_mobiletype_single 后，切换本项并比较 自定义移动网络类型 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 字体大小 | system_statusbar_mobiletype_single_fontsize | 27 | SystemUI | 开启 system_statusbar_mobiletype_single 后，切换本项并比较 字体大小 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 加粗 | system_statusbar_mobiletype_single_bold | false | SystemUI | 开启 system_statusbar_mobiletype_single 后，切换本项并比较 加粗 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 左侧间距 | system_statusbar_mobiletype_single_leftmargin | 7 | SystemUI | 开启 system_statusbar_mobiletype_single 后，切换本项并比较 左侧间距 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 右侧间距 | system_statusbar_mobiletype_single_rightmargin | 0 | SystemUI | 开启 system_statusbar_mobiletype_single 后，切换本项并比较 右侧间距 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 上下偏移量 | system_statusbar_mobiletype_single_verticaloffset | 8 | SystemUI | 开启 system_statusbar_mobiletype_single 后，切换本项并比较 上下偏移量 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 双排信号栏 | system_statusbar_dualsimin2rows | false | SystemUI 移动信号 | 双卡在线；核对两路信号样式及数据卡切换 | 0.1.23 实机确认双卡渲染挂载，数据卡切换待实机 |
| prefs_system_statusbar_mobilesignal | 图标样式 | system_statusbar_dualsimin2rows_style |  | SystemUI | 开启 system_statusbar_dualsimin2rows 后，切换本项并比较 图标样式 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 图标缩放 | system_statusbar_dualsimin2rows_scale | 10 | SystemUI | 开启 system_statusbar_dualsimin2rows 后，切换本项并比较 图标缩放 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 左侧间距 | system_statusbar_dualsimin2rows_leftmargin | 0 | SystemUI | 开启 system_statusbar_dualsimin2rows 后，切换本项并比较 左侧间距 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 右侧间距 | system_statusbar_dualsimin2rows_rightmargin | 0 | SystemUI | 开启 system_statusbar_dualsimin2rows 后，切换本项并比较 右侧间距 | 静态登记，待实机 |
| prefs_system_statusbar_mobilesignal | 上下偏移量 | system_statusbar_dualsimin2rows_verticaloffset | 8 | SystemUI | 开启 system_statusbar_dualsimin2rows 后，切换本项并比较 上下偏移量 | 静态登记，待实机 |
| prefs_system_statusbar_righticons | 移动信号和Wi-Fi移至左侧显示 | system_statusbaricons_wifi_mobile_atleft | false | SystemUI | 切换本项，复现并比较 移动信号和Wi-Fi移至左侧显示 | 静态登记，待实机 |
| prefs_system_statusbar_righticons | 交换移动信号和Wi-Fi位置 | system_statusbaricons_swap_wifi_mobile | false | SystemUI | 切换本项，复现并比较 交换移动信号和Wi-Fi位置 | 静态登记，待实机 |
| prefs_system_statusbar_righticons | 时钟 | system_statusbar_clock_position | 1 | SystemUI | 切换本项，复现并比较 时钟 | 静态登记，待实机 |
| prefs_system_statusbar_righticons | 闹钟 | system_statusbar_alarm_atright | false | SystemUI | 切换本项，复现并比较 闹钟 | 静态登记，待实机 |
| prefs_system_statusbar_righticons | 蓝牙电量 | system_statusbar_btbattery_atright | false | SystemUI | 切换本项，复现并比较 蓝牙电量 | 静态登记，待实机 |
| prefs_system_statusbar_righticons | NFC | system_statusbar_nfc_atright | false | SystemUI | 切换本项，复现并比较 NFC | 静态登记，待实机 |
| prefs_system_statusbar_righticons | 耳机 | system_statusbar_headset_atright | false | SystemUI | 切换本项，复现并比较 耳机 | 静态登记，待实机 |
| prefs_system_statusbar_righticons | 锁屏下也移至左侧 | system_statusbar_icons_atleft_onkeyguard | — | SystemUI | 切换本项，复现并比较 锁屏下也移至左侧 | 静态登记，待实机 |
| prefs_system_statusbar_righticons | 网速 | system_statusbar_netspeed_atleft | false | SystemUI | 切换本项，复现并比较 网速 | 原生网速位置选项，米客独立指示器固定在右侧 |
| prefs_system_statusbar_righticons | 闹钟 | system_statusbar_alarm_atleft | false | SystemUI | 切换本项，复现并比较 闹钟 | 静态登记，待实机 |
| prefs_system_statusbar_righticons | 声音情景 | system_statusbar_sound_atleft | false | SystemUI | 切换本项，复现并比较 声音情景 | 静态登记，待实机 |
| prefs_system_statusbar_righticons | 勿扰模式 | system_statusbar_dnd_atleft | false | SystemUI | 切换本项，复现并比较 勿扰模式 | 静态登记，待实机 |
| prefs_system_statusbar_righticons | GPS | system_statusbar_gps_atleft | false | SystemUI | 切换本项，复现并比较 GPS | 静态登记，待实机 |
| prefs_system_statusbar_righticons | 网速 | system_statusbar_netspeed_atsecondrow | false | SystemUI | 切换本项，复现并比较 网速 | 静态登记，待实机 |
| prefs_system_statusbar_showdevicetemperature | 启用模块 | system_statusbar_showdevicetemperature | false | SystemUI 状态栏 | 对照电池和 CPU 读数；关闭原生网速后复测 | 右侧双温度模式显示，关闭系统网速后仍显示，单温度模式待验 |
| prefs_system_statusbar_showdevicetemperature | 显示内容 | system_statusbar_showdevicetemperature_content | 1 | SystemUI | 切换本项，复现并比较 显示内容 | 静态登记，待实机 |
| prefs_system_statusbar_showdevicetemperature | 隐藏单位 | system_statusbar_showdevicetemperature_hideunit | false | SystemUI | 切换本项，复现并比较 隐藏单位 | 静态登记，待实机 |
| prefs_system_statusbar_showdevicetemperature | 右侧显示 | system_statusbar_showdevicetemperature_atright | false | SystemUI | 切换本项，复现并比较 右侧显示 | 静态登记，待实机 |
| prefs_system_statusbar_showdevicetemperature | 单排显示 | system_statusbar_showdevicetemperature_singlerow | false | SystemUI | 切换本项，复现并比较 单排显示 | 静态登记，待实机 |
| prefs_system_statusbar_showdevicetemperature | 反序 | system_statusbar_showdevicetemperature_reverseorder | false | SystemUI | 切换本项，复现并比较 反序 | 静态登记，待实机 |
| prefs_system_statusbar_showdevicetemperature | 字体大小 | system_statusbar_showdevicetemperature_fontsize | 16 | SystemUI | 切换本项，复现并比较 字体大小 | 静态登记，待实机 |
| prefs_system_statusbar_showdevicetemperature | 加粗 | system_statusbar_showdevicetemperature_bold | false | SystemUI | 切换本项，复现并比较 加粗 | 静态登记，待实机 |
| prefs_system_statusbar_showdevicetemperature | 水平对齐 | system_statusbar_showdevicetemperature_align | 1 | SystemUI | 切换本项，复现并比较 水平对齐 | 静态登记，待实机 |
| prefs_system_statusbar_showdevicetemperature | 固定宽度以防相邻元素左右抖动 | system_statusbar_showdevicetemperature_fixedcontent_width | 10 | SystemUI | 切换本项，复现并比较 固定宽度以防相邻元素左右抖动 | 静态登记，待实机 |
| prefs_system_statusbar_showdevicetemperature | 左侧间距 | system_statusbar_showdevicetemperature_leftmargin | 8 | SystemUI | 切换本项，复现并比较 左侧间距 | 静态登记，待实机 |
| prefs_system_statusbar_showdevicetemperature | 右侧间距 | system_statusbar_showdevicetemperature_rightmargin | 8 | SystemUI | 切换本项，复现并比较 右侧间距 | 静态登记，待实机 |
| prefs_system_statusbar_showdevicetemperature | 上下偏移量 | system_statusbar_showdevicetemperature_verticaloffset | 8 | SystemUI | 切换本项，复现并比较 上下偏移量 | 静态登记，待实机 |
| prefs_system_statusbarcontrols | 启用模块 | system_statusbarcontrols | false | SystemUI | 切换本项，复现并比较 启用模块 | 静态登记，待实机 |
| prefs_system_statusbarcontrols | 亮度 | system_statusbarcontrols_sens_bright | 2 | SystemUI | 切换本项，复现并比较 亮度 | 静态登记，待实机 |
| prefs_system_statusbarcontrols | 音量 | system_statusbarcontrols_sens_vol | 2 | SystemUI | 切换本项，复现并比较 音量 | 静态登记，待实机 |
| prefs_system_statusbarcontrols | 单指水平滑动 | system_statusbarcontrols_single | 1 | SystemUI | 切换本项，复现并比较 单指水平滑动 | 静态登记，待实机 |
| prefs_system_statusbarcontrols | 双指水平滑动 | system_statusbarcontrols_dual | 1 | SystemUI | 切换本项，复现并比较 双指水平滑动 | 静态登记，待实机 |
| prefs_system_statusbarcontrols | 双击动作 | system_statusbarcontrols_dt | — | SystemUI | 切换本项，复现并比较 双击动作 | 静态登记，待实机 |
| prefs_system_statusbarcontrols | 双击左上角动作 | system_statusbarcontrols_dt_left | false | SystemUI | 切换本项，复现并比较 双击左上角动作 | 静态登记，待实机 |
| prefs_system_statusbarcontrols | 双击右上角动作 | system_statusbarcontrols_dt_right | false | SystemUI | 切换本项，复现并比较 双击右上角动作 | 静态登记，待实机 |
| prefs_system_statusbarcontrols | 长按动作 | system_statusbarcontrols_longpress | false | SystemUI | 切换本项，复现并比较 长按动作 | 静态登记，待实机 |
| prefs_system_statusbarcontrols | 长按振动 | system_statusbarcontrols_longpress_vibrate | false | SystemUI | 切换本项，复现并比较 长按振动 | 静态登记，待实机 |
| prefs_system_statusbarcontrols | 系统触感关闭时依然振动 | system_statusbarcontrols_longpress_vibrate_ignoreoff | false | SystemUI | 开启 system_statusbarcontrols_longpress_vibrate 后，切换本项并比较 系统触感关闭时依然振动 | 静态登记，待实机 |
| prefs_system_visualizer | 启用模块 | system_visualizer | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 启用模块 | 静态登记，待实机 |
| prefs_system_visualizer | 在自定义锁屏上显示 | system_visualizer_custom | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 在自定义锁屏上显示 | 静态登记，待实机 |
| prefs_system_visualizer | 在通知中心显示 | system_visualizer_drawer | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 在通知中心显示 | 静态登记，待实机 |
| prefs_system_visualizer | 仅媒体控制器存在时显示 | system_visualizer_controller | false | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 仅媒体控制器存在时显示 | 静态登记，待实机 |
| prefs_system_visualizer | 动画时长 | system_visualizer_animdur | 65 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 动画时长 | 静态登记，待实机 |
| prefs_system_visualizer | 透明度 | system_visualizer_transp | 40 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 透明度 | 静态登记，待实机 |
| prefs_system_visualizer | 发光 | system_visualizer_glowlevel | 50 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 发光 | 静态登记，待实机 |
| prefs_system_visualizer | 渲染模式 | system_visualizer_render | 0 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 渲染模式 | 静态登记，待实机 |
| prefs_system_visualizer | 样式 | system_visualizer_style | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 样式 | 静态登记，待实机 |
| prefs_system_visualizer | 颜色 | system_visualizer_color | 1 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 颜色 | 静态登记，待实机 |
| prefs_system_visualizer | 动态颜色变化间隔 | system_visualizer_dyntime | 10 | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 动态颜色变化间隔 | 静态登记，待实机 |
| prefs_system_visualizer | 选择自定义颜色 | system_visualizer_colorval | — | SystemUI / 系统框架 / 系统应用（按功能） | 切换本项，复现并比较 选择自定义颜色 | 静态登记，待实机 |
| prefs_various | 隐藏特性 | various_hiddenfeatures_cat | — | 系统框架 / 对应系统应用 | 切换本项，复现并比较 隐藏特性 | 静态登记，待实机 |
| prefs_various | 关闭访问设备日志确认 | various_disable_access_devicelogs | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 关闭访问设备日志确认 | 静态登记，待实机 |
| prefs_various | 允许不受信任的触摸操作 | various_allow_untrusted_touch | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 允许不受信任的触摸操作 | 静态登记，安全设置专项 |
| prefs_various | 将电池优化设置持久化 | various_persist_batteryoptimization | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 将电池优化设置持久化 | 静态登记，待实机 |
| prefs_various | 扫描时禁止应用远程检测 | various_disable_defraud_apps_detect | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 扫描时禁止应用远程检测 | 静态登记，安全设置专项 |
| prefs_various | 允许其更新系统应用 | various_miuiinstaller | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 允许其更新系统应用 | 静态登记，安全设置专项 |
| prefs_various | 显示安装包信息 | various_installappinfo | false | 小米安装器预览页 | 打开已知 APK 的系统安装预览，核对版本代码与 SDK | 0.1.15 实机更新预览显示原生版本名、版本代码与 SDK 范围 |
| prefs_various | 净化安装过程 | various_installer_purify | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 净化安装过程 | 静态登记，安全设置专项 |
| prefs_various | 跳过开启特殊权限的倒计时 | various_skip_interceptperm | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 跳过开启特殊权限的倒计时 | 静态登记，安全设置专项 |
| prefs_various | 默认打开 | various_replace_defaultopen_with_openbydefault | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 默认打开 | 静态登记，待实机 |
| prefs_various | 跳过安全体检 | various_skip_securityscan | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 跳过安全体检 | 静态登记，安全设置专项 |
| prefs_various | 电池页面显示温度值 | various_show_battery_temperature | false | 手机管家电池页 | 打开手机管家电池页，对照系统电池温度 | 维护版临时作用域实测电池页显示模块格式的温度 |
| prefs_various | 禁用侧边栏应用推荐黑名单 | various_disable_freeform_suggest_blacklist | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 禁用侧边栏应用推荐黑名单 | 静态登记，待实机 |
| prefs_various | 侧边栏不显示推荐应用 | various_disable_dock_suggest | false | 手机管家侧边栏 | 打开原生有推荐的侧边栏，对照开关 | 实机确认隐藏推荐项，常用项和添加按钮保留 |
| prefs_various | 禁止重置模糊预览图列表 | various_disable_reset_recents_privacy_blur | — | 系统框架 / 对应系统应用 | 切换本项，复现并比较 禁止重置模糊预览图列表 | 静态登记，待实机 |
| prefs_various | 隐藏侧边栏 | various_enable_expand_sidebar | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 隐藏侧边栏 | 静态登记，待实机 |
| prefs_various | 保留侧滑展开 | various_swipe_expand_sidebar | false | 系统框架 / 对应系统应用 | 开启 various_enable_expand_sidebar 后，切换本项并比较 保留侧滑展开 | 静态登记，待实机 |
| prefs_various | 从浮动通知接听电话时不进入全屏(除桌面) | various_answerinheadup | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 从浮动通知接听电话时不进入全屏(除桌面) | 静态登记，待实机 |
| prefs_various | 显示通话界面 | various_showcallui | 0 | 系统框架 / 对应系统应用 | 切换本项，复现并比较 显示通话界面 | 静态登记，待实机 |
| prefs_various | 通话时屏幕亮度 | various_calluibright_cat | — | 系统框架 / 对应系统应用 | 切换本项，复现并比较 通话时屏幕亮度 | 静态登记，待实机 |
| prefs_various | 全限制 | various_restrictapp | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 全限制 | 静态登记，安全设置专项 |
| prefs_various | 应用状态控制 | various_disableapp | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 应用状态控制 | 静态登记，安全设置专项 |
| prefs_various | 隐藏应用信息页面的举报按钮 | various_hide_report_ondetails | false | 手机管家应用管理 | 打开原生菜单有举报项的应用详情，对照开关 | 隐藏待渐进适配（默认隐藏、宿主与 `ScopeAudit` 暂停，原值保留；基线 `before-prefs.xml` 计入暂停旧配置 1 项）；当前 ROM 缺少原版显示举报项所需的应用商店入口 |
| prefs_various | 显示附加应用详情 | various_appdetails | false | 手机管家应用详情 | 从应用管理打开应用详情，核对版本代码与目标 SDK | 维护版临时作用域实测显示版本代码和目标 SDK |
| prefs_various | 已安装应用的初始排列顺序 | various_appsort | 1 | 系统框架 / 对应系统应用 | 切换本项，复现并比较 已安装应用的初始排列顺序 | 静态登记，待实机 |
| prefs_various | 竖屏时底部填充 | various_gboardpadding_port | 0 | 系统框架 / 对应系统应用 | 切换本项，复现并比较 竖屏时底部填充 | 静态登记，待实机 |
| prefs_various | 横屏时底部填充 | various_gboardpadding_land | 0 | 系统框架 / 对应系统应用 | 切换本项，复现并比较 横屏时底部填充 | 静态登记，待实机 |
| prefs_various_calluibright | 启用模块 | various_calluibright | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 启用模块 | 静态登记，待实机 |
| prefs_various_calluibright | 通话类型 | various_calluibright_type | 1 | 系统框架 / 对应系统应用 | 切换本项，复现并比较 通话类型 | 静态登记，待实机 |
| prefs_various_calluibright | 亮度值 | various_calluibright_val | 0 | 系统框架 / 对应系统应用 | 切换本项，复现并比较 亮度值 | 静态登记，待实机 |
| prefs_various_calluibright | 深色模式 | various_calluibright_night | false | 系统框架 / 对应系统应用 | 切换本项，复现并比较 深色模式 | 静态登记，待实机 |
| prefs_various_calluibright | 开始 | various_calluibright_night_start | — | 系统框架 / 对应系统应用 | 开启 various_calluibright_night 后，切换本项并比较 开始 | 静态登记，待实机 |
| prefs_various_calluibright | 结束 | various_calluibright_night_end | — | 系统框架 / 对应系统应用 | 开启 various_calluibright_night 后，切换本项并比较 结束 | 静态登记，待实机 |
| prefs_various_hiddenfeatures | 正在运行的服务 | various_runningservices | — | 系统框架 / 对应系统应用 | 切换本项，复现并比较 正在运行的服务 | 静态登记，待实机 |
| prefs_various_hiddenfeatures | 电池优化 | various_batteryoptimization | — | 系统框架 / 对应系统应用 | 切换本项，复现并比较 电池优化 | 静态登记，待实机 |
| prefs_various_hiddenfeatures | 内存统计 | various_memorystats | — | 系统框架 / 对应系统应用 | 切换本项，复现并比较 内存统计 | 静态登记，待实机 |
| prefs_various_hiddenfeatures | 使用统计 | various_appusagestats | — | 系统框架 / 对应系统应用 | 切换本项，复现并比较 使用统计 | 静态登记，待实机 |
| prefs_various_hiddenfeatures | 应用通知 | various_aospnotif | — | 系统框架 / 对应系统应用 | 切换本项，复现并比较 应用通知 | 静态登记，待实机 |
| prefs_various_hiddenfeatures | 通知记录 | various_aospnotiflog | — | 系统框架 / 对应系统应用 | 切换本项，复现并比较 通知记录 | 静态登记，待实机 |
| 作用域诊断（任务 1.1） | 已启用功能对照作用域 | ScopeAudit 注册表 | — | 按实际启用条件登记：通知/控制中心/电池/可视化→SystemUI；桌面/返回/最近→桌面；系统亮度/硬键/分享→系统框架；手机管家四项→手机管家；安装器附加信息→安装器；另按实际条件登记设置、桌面解锁壁纸、分屏、小窗、媒体播放器、光标输入法与动态应用名单；全量偏好快照按 MainModule 默认值 1 有效化 `miuizer_settingsiconpos`（>0 均需设置），`launcher_disable_log` 显式 true 需桌面；当前输入法由应用 Context 经 `Settings.Secure` 读取，Gboard 非当前输入法列入待核对 | 首页与设置页读取 LSPosed `getScope()` 后比较；断连、异常或 null 返回为未知（空包列表是已知空作用域）；`scope.list` 新增手机管家与安装器仅为推荐，不代表已授权；本地 `ScopeAuditTest` 21 项、`PreferenceSyncTest` 12 项通过 | 本地实现，待实机 |
| 首页与设置页作用域提示（任务 1.2） | 缺失作用域分组与目标/重启提示 | ScopeHint + MainFragment + PreferenceFragmentBase | — | 首页按包分组显示缺失作用域及功能名称（如手机管家 4 项、应用包安装器 1 项）；断连显示「暂时无法读取作用域」，输入法待核对不显示为健康；设置行始终从 ScopeAudit 注册表列所需应用与「重新启动目标应用」或「需重启系统」，不从缺失集合反推；提示仅写入视图摘要，不持久化、不进备份，不自动授权或重启 | 本地 `ScopeHintTest` 10 项、`PreferenceSyncTest` 12 项、`PreferenceBackupTest` 2 项及全量测试通过（详见任务 1.2 报告）；实机旋转、切语言、返回、恢复备份待验证 | 本地实现，待实机 |
| 作用域诊断 · 任务 1.1 实机追加（`7aaaea1`） | 只读首页缺失摘要 | ScopeAudit 注册表 | — | nuwa（Android 16 / API 36）：A 原安装 v28 首页无诊断；同签名 B 构建 `7aaaea1`（`0.2.0-butian.2`，`versionCode 28`，APK SHA-256 `f4a8001274f220b48b3d1bcb6733c90143909c55233c9bc5a2e079b1e72f5815`）首页显示「缺少作用域：手机管家（4 项）、应用包安装器（1 项）」及两组功能名 | 只读 `getScope()` 摘要；未改作用域、未重启。证据：`.superpowers/sdd/2026-12-17-butian-upstream/device/` 的 `home-original.png`、`home-7aaaea1.png` | 实机通过已列场景（`7aaaea1`）；服务断连/未知场景待实测；`dee5888` 未实机复核 |
| 首页与设置页作用域提示 · 任务 1.2 实机追加（`7aaaea1`） | 设置行目标/重启提示与动态摘要保留 | ScopeHint + MainFragment + PreferenceFragmentBase | — | 设置行显示「所需作用域：系统框架；需重启系统」或「所需作用域：…；重新启动目标应用」；原有「显示安装中应用的相关信息」等行摘要与「靠近顶部」等动态值保留；首页为 4+1，临时关闭「显示安装包信息」后仅剩手机管家 4 项，恢复后回到 4+1 | 只读提示；未改作用域、未重启；对照后 231 条本地设置的值和类型全部恢复（XML 字节非完全相同）。`dee5888` 本地修复未解析输入法的行提示：全量单测 78/78、R8 构建成功，尚未实机复核 | 实机通过已列场景（`7aaaea1`）；从管理器返回、旋转、切换语言、恢复备份、点击提示不改权限及 `dee5888` 待实机 |
