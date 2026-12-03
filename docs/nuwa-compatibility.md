# 小米 13 Pro 的 Android 16 兼容性

实机基线为 Xiaomi.eu OS3.0.312.0.WMBCNXM、Android 16、SystemUI 16.03.251211.r、米客 26.08.08-test、LSPosed 2.2.1（框架报告 API 102，模块使用 API 101）。国行同版 SystemUI 用于静态对照。历史国行安装版本无法确定。

## 原版问题与恢复

| 功能 | 失败证据 | 修复后实机结果 |
|---|---|---|
| 截图时隐藏状态栏 | 本地开启，LSPosed 远程键缺失，基线截图保留状态栏 | 在米客里关开后远程值为 true，重载 SystemUI 后，实体按键、三指下滑两种截图均隐藏状态栏 |
| 隐藏蓝牙图标 | 本地开启，LSPosed 远程键缺失，SystemUI 报告蓝牙槽位可见 | 在米客里补写远程值后重载 SystemUI，蓝牙槽位报告 HIDDEN |
| 电池、移动信号、HD 等图标 | 部分本地开启项在原版的远程快照中缺失 | 配置差异已确认，具体开关及图标需继续做独立 A/B |
| 网标单独显示 | 国行同版及欧改的信号栏布局均无旧资源 mobile_container_left | 维护版在资源缺失时跳过旧容器操作，设备上的布局效果另行验收 |
| 控制中心步数 | 手机使用更新版小米健康，Shell 对其步数接口的查询被拒 | Shell 身份和 SystemUI 身份不同，需要捕获 SystemUI 自身的访问结果 |

原版两项故障在同一 ROM 上可通过补写远程设置恢复，因此本次根因定位到了设置未同步。逐项对照本地 229 个功能配置与 LSPosed 快照，补写两项后仍有 45 个本地为开启的布尔项缺少对应远程键。缺键并不直接等同于视觉失效，仍要结合默认值和实际触发条件。无法追溯最初漏写发生在刷机、恢复备份还是服务连接时。

## Nuwa 维护版实机

| 检查 | 结果 |
|---|---|
| 设置导入与同步 | 预览列出两项布尔设置；确认后在 LSPosed 持久库中读到两个 true |
| SystemUI 与小米截图 | 两个米客模块的这两个作用域没有重叠；重载后新 SystemUI 进程加载维护版 |
| 隐藏蓝牙 | SystemUI 稳定后，开关关闭时为 ICON，开启时为 HIDDEN |
| 截图时隐藏状态栏 | 开启时系统截图不含状态栏，下一帧确认状态栏已恢复；关闭时系统截图保留状态栏 |
| 控制中心插件 | 旧源码查找无参 createPlugin，当前 SystemUI 实际方法有一个 PluginInstance 参数；兼容分支匹配当前方法，重载并展开控制中心后日志确认加载器已连接；开关对照确认控制中心底部编辑按钮可隐藏与恢复 |
| 隐藏 Wi-Fi 图标 | 保持 Wi-Fi 连接，开启隐藏时无 Wi-Fi 槽位，恢复后槽位报告 ICON |
| 电池图片 | 0.1.1 命中当前 updateAll 与充电文字更新入口；对照画面确认原生电池图片隐藏。电量文字与充电提示子项还需单独验收 |
| HD 图标 | 实机运营商策略的 hideVolte 随开关更新；图片外观仍取决于运营商和场景 |
| Wi-Fi 连接时隐藏移动信号 | 信号模型升级为 Kotlin Pair，旧 Hook 抛出类型转换异常。0.1.1 遇到未支持的形状会让系统继续处理。验证发现重新连接 Wi-Fi 后双卡图标仍可能显示，因此保留为待修项 |
| 构建 | 签名发行构建与 Android lintVital 通过；4 个配置差异单元测试通过 |

## 维护版与回退

- 项目使用公开 API 101 源码移植到 Android 16。安装包 ID 为 `com.sheldon.pengeek.nuwa`，默认仅推荐 SystemUI 和小米截图作用域。
- 使用 JDK 17、Android SDK 36，执行 `./gradlew :app:testDebugUnitTest :app:assembleRelease`。发行包签名通过环境变量 `PENGEEK_SIGNING_PROPERTIES` 指向本地 UTF-8 properties 文件，包含 `storeFile`、`storePassword`、`keyAlias`、`keyPassword`。
- 维护版的备份使用 `pengeek-settings-v1` JSON。恢复界面预览实际修改，跳过无法识别或类型不匹配的键。原版 DataStore 备份可用 `python3 tools/convert_datastore.py SOURCE DESTINATION` 转换，再按导入预览选择是否应用；原始文件保留以便核对。
- 在 LSPosed 中先从原版移出测试的两个作用域，再给维护版启用对应作用域。核对当前应用 ID、远程设置写入和目标进程重载以后复测。
- 回退时在 LSPosed 停用维护版，为原版恢复 `com.android.systemui` 和 `com.miui.screenshot` 的作用域，然后重启 SystemUI。截图进程若仍在运行，由 Android 重新启动即可。原版与维护版设置位置彼此独立。
- [完整静态功能矩阵](feature-matrix.md) 含默认关闭项。需要具备外设、网络、硬件或者其他权限的项目按实机条件验收。目前完整矩阵已静态登记，表中列出的项目才有相应实机证据。
