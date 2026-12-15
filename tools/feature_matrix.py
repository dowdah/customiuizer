#!/usr/bin/env python3
"""Generate the static Nuwa test inventory from the public preference catalog."""
from pathlib import Path
from xml.etree import ElementTree


ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
ANDROID = "{http://schemas.android.com/apk/res/android}"
PRODUCT_PREFIXES = ("system_", "controls_", "launcher_", "various_", "eufixer_")
DEVICES = {
    "controls": "系统框架 / SystemUI / 桌面（按功能）",
    "eufixer": "系统框架 / 天气 / 负一屏 / 设置 / XMSF / 三方应用（按功能）",
    "launcher": "小米桌面 / 壁纸（按功能）",
    "system": "SystemUI / 系统框架 / 系统应用（按功能）",
    "various": "系统框架 / 对应系统应用",
}
TARGETS = {
    "controls_gesture_double_backtap": "系统框架的小米快捷动作服务",
    "controls_gesture_triple_backtap": "系统框架的小米快捷动作服务",
    "system_statusbar_disable_taptotop": "SystemUI 的小米输入管理器",
    "system_statusbar_stock_icons": "SystemUI 的 VPN 图标资源",
    "system_fw_remember_notification_window": "SystemUI + 小米小窗服务",
    "system_notifchannelsettings": "SystemUI 通知菜单 + 系统设置",
    "system_notify_openinfw": "SystemUI 通知启动器",
    "system_betterpopups_allowfloat": "SystemUI 悬浮通知小窗管理器",
    "system_hidestatusbar_whenscreenshot": "SystemUI + 小米截图",
    "controls_hidenavbar_whenscreenshot": "SystemUI + 小米截图",
    "system_hidestatusbar_whenscreenrecord": "SystemUI + 小米录屏",
    "system_cc_show_stepcount": "SystemUI + 小米健康授权组件 / Health Connect",
    "system_epm": "SystemUI 电源菜单",
    "system_statusbar_dualsimin2rows": "SystemUI 移动信号",
    "system_statusbar_mobiletype_single": "SystemUI 移动信号",
    "system_statusbaricons_bluetoothicn": "SystemUI 蓝牙槽位",
    "system_statusbaricons_btbattery": "SystemUI 蓝牙电量槽位",
    "various_appdetails": "手机管家应用详情",
    "various_installappinfo": "小米安装器预览页",
    "various_show_battery_temperature": "手机管家电池页",
    "various_hide_report_ondetails": "手机管家应用管理",
    "various_disable_dock_suggest": "手机管家侧边栏",
    "system_statusbaricons_wifi": "SystemUI Wi-Fi ViewModel",
    "system_statusbaricons_signal": "SystemUI 移动信号视图",
    "system_charginginfo": "SystemUI 锁屏充电提示",
    "system_statusbar_showdevicetemperature": "SystemUI 状态栏",
    "system_statusbar_batterytempandcurrent": "SystemUI 状态栏",
    "system_netspeed_independent": "SystemUI 右侧状态栏",
    "system_statusbaricons_volte": "SystemUI 运营商策略",
    "eufixer_power_shortcut": "系统框架 (android)",
    "eufixer_weather_fix": "小米天气 (com.miui.weather2)",
    "eufixer_assistant_fix": "负一屏 / 小部件 (com.miui.personalassistant)",
    "eufixer_singapore_locale_fix": "系统设置 (com.android.settings)",
    "eufixer_xmsf_china_fix": "小米服务框架 (com.xiaomi.xmsf)",
    "eufixer_xmsf_block_gaid": "小米服务框架 (com.xiaomi.xmsf)",
    "eufixer_chatgpt_notif_preview": "ChatGPT (com.openai.chatgpt)",
    "eufixer_telegram_wal_fix": "Telegram (org.telegram.messenger/.web)",
}
SOURCE_HOOKS = {
    "controls_gesture_double_backtap": "先在系统设置指定双击动作。启用系统框架后轻敲两下，验证只执行所选动作",
    "controls_gesture_triple_backtap": "先在系统设置指定三击动作。启用系统框架后轻敲三下，验证只执行所选动作",
    "system_statusbar_disable_taptotop": "在原生支持回顶的滚动页面，对照点按状态栏",
    "system_statusbar_stock_icons": "VPN 正在连接时，对照原生钥匙样式和明暗主题",
    "system_fw_remember_notification_window": "拖动由通知打开的小窗，再次打开并核对位置。横竖屏各验一次",
    "system_notifchannelsettings": "长按测试通知并点击设置图标，核对应用和渠道",
    "system_notify_openinfw": "用白名单内外两个应用分别点击测试通知，核对系统任务窗口类型",
    "system_betterpopups_allowfloat": "在悬浮通知上触发下拉动作，检查配置名单与原生小窗条件",
    "system_hidestatusbar_whenscreenshot": "触发系统截图；确认截图无状态栏且随后恢复",
    "controls_hidenavbar_whenscreenshot": "手势导航启用时触发系统截图；确认提示线隐藏并恢复",
    "system_hidestatusbar_whenscreenrecord": "录屏开始、结束各核对一次；公开菜单隐藏该项",
    "system_cc_show_stepcount": "打开控制中心；对照步数提供方与显示值",
    "system_epm": "打开电源菜单；核对选项文本，确认和取消分开验证",
    "system_statusbaricons_bluetoothicn": "蓝牙图标可见时，开关前后读取槽位可见性",
    "system_statusbaricons_btbattery": "连接能上报电量的耳机，对照蓝牙电量槽位",
    "system_statusbaricons_battery4": "切到外置电量样式，对照数字和百分号",
    "launcher_disable_log": "从桌面点击应用图标，核对启动统计入口",
    "various_appdetails": "从应用管理打开应用详情，核对版本代码与目标 SDK",
    "various_installappinfo": "打开已知 APK 的系统安装预览，核对版本代码与 SDK",
    "various_show_battery_temperature": "打开手机管家电池页，对照系统电池温度",
    "various_hide_report_ondetails": "打开原生菜单有举报项的应用详情，对照开关",
    "various_disable_dock_suggest": "打开原生有推荐的侧边栏，对照开关",
    "system_statusbaricons_wifi": "Wi-Fi 已连接时，开关前后核对图标",
    "system_statusbaricons_signal": "双卡在线；分别核对 Wi-Fi 连上和断开",
    "system_statusbaricons_signal_wificonnected": "双卡在线并开启信号隐藏；同进程核对 Wi-Fi 连接、断开、重连",
    "system_charginginfo": "锁屏实际插线、拔线和重插；核对原生提示和单项读数",
    "system_statusbar_showdevicetemperature": "对照电池和 CPU 读数；关闭原生网速后复测",
    "system_statusbar_batterytempandcurrent": "对照同时段的电池电流、电压和显示的功率",
    "system_netspeed_independent": "关闭原生网速，分别在 Wi-Fi 与移动数据下确认右侧读数更新",
    "system_statusbar_dualsimin2rows": "双卡在线；核对两路信号样式及数据卡切换",
    "system_statusbar_mobiletype_single": "移动数据在线；核对网标位置及重复图标",
    "system_statusbaricons_volte": "运营商启用 VoLTE 且图标可见时，比较开关前后",
}
OBSERVED = {
    "controls_gesture_double_backtap": "0.1.23 实机枚举到原生传感器，动作待实机",
    "controls_gesture_triple_backtap": "0.1.23 实机枚举到原生传感器，动作待实机",
    "system_statusbar_disable_taptotop": "0.1.23 对照当前 ROM 输入接口接入，应用滚动行为待实机",
    "system_statusbar_stock_icons": "0.1.23 对照原版恢复 VPN 钥匙图标，连接场景待实机",
    "system_statusbar_dualrows": "0.1.23 实机确认组合布局显示，各模式的独立对照待实机",
    "system_statusbar_dualrows_clock_span2rows": "0.1.23 组合布局已启用跨排时钟，独立开关对照待实机",
    "system_statusbar_dualsimin2rows": "0.1.23 实机确认双卡渲染挂载，数据卡切换待实机",
    "system_statusbar_mobiletype_single_atleft": "0.1.23 实机确认网标视图已置于信号左侧，数据图标外观待实机",
    "system_expandnotifs": "0.1.23 测试应用观察到自动展开，更多渠道和折叠场景待实机",
    "system_fw_remember_notification_window": "0.1.23 实机竖屏拖动、关闭及重开的坐标一致，横屏待实机",
    "system_notifchannelsettings": "0.1.23 已接入系统通知渠道入口，菜单跳转待实机",
    "system_notify_openinfw": "0.1.23 实机白名单内打开小窗，名单外打开全屏",
    "system_betterpopups_allowfloat": "0.1.23 适配当前 ROM 的悬浮通知管理器，下拉待实机",
    "launcher_swipedown": "0.1.23 实机单指下滑打开通知栏",
    "launcher_swipedown2": "0.1.23 实机双指下滑打开控制中心",
    "launcher_swipeup": "0.1.23 实机单指上滑打开最近任务",
    "launcher_doubletap": "0.1.23 实机记录到截屏动作广播，截屏落盘待实机",
    "launcher_folder_cols": "0.1.23 实机确认文件夹布局 Hook 加载，开关对照待实机",
    "launcher_folderwidth": "0.1.23 实机确认文件夹布局 Hook 加载，开关对照待实机",
    "launcher_unlockhotseat": "0.1.23 实机确认 Dock 容量 Hook 加载，增加图标待实机",
    "system_statusbaricons_battery1": "Nuwa 0.1.1 实机确认电池图片可隐藏",
    "system_statusbaricons_volte": "原开关对照使运营商策略 hideVolte 生效；独立图标外观待验",
    "system_statusbaricons_signal": "Wi-Fi 条件下双卡视图开关对照通过；始终隐藏模式待验",
    "system_statusbaricons_signal_wificonnected": "开启时连接隐藏、断开恢复、重连隐藏；关闭后三态均可见",
    "system_charginginfo": "锁屏显示四项读数，实际拔线消失，重插后恢复",
    "system_charginginfo_current": "锁屏实机已显示安培读数",
    "system_charginginfo_voltage": "锁屏实机已显示电池侧电压",
    "system_charginginfo_wattage": "锁屏实机已显示电池侧功率",
    "system_charginginfo_temp": "锁屏实机已显示电池温度",
    "system_statusbar_showdevicetemperature": "右侧双温度模式显示，关闭系统网速后仍显示，单温度模式待验",
    "system_statusbar_batterytempandcurrent": "实机右侧电流与功率模式显示",
    "system_statusbar_netspeed_atleft": "原生网速位置选项，米客独立指示器固定在右侧",
    "system_netspeed_independent": "系统原生网速关闭，Wi-Fi 与移动数据右侧读数均更新",
    "system_statusbar_clock_show_seconds": "实机状态栏秒数正常刷新",
    "system_cc_volume_showpct": "已适配新版音量状态访问方法，实机拖动出现百分比，关闭后消失",
    "system_statusbaricons_battery2": "状态栏及锁屏保留电池轮廓并隐藏内嵌数字，控制中心仍显示电量",
    "system_statusbaricons_battery3": "实机充电时确认闪电图标可隐藏",
    "system_cc_hideoperator_delimiter": "实机隐藏分隔线并保留运营商名称",
    "system_qs_hideoperator": "同一进程重建布局后实机确认运营商名称隐藏",
    "system_lsalarm": "已同步并实机确认显示下一次闹钟",
    "system_notifimportance": "已同步，系统设置作用域内可打开四级重要程度选择器",
    "launcher_disable_log": "实机点击应用后，桌面 Hook 拦截该应用启动统计事件",
    "system_statusbaricons_btbattery": "耳机实际报告电量，隐藏开关关闭时槽位可见，开启时不可见",
    "system_statusbaricons_battery4": "实机外置电量样式中，开启后仅隐藏百分号",
    "various_appdetails": "维护版临时作用域实测显示版本代码和目标 SDK",
    "various_installappinfo": "0.1.15 实机更新预览显示原生版本名、版本代码与 SDK 范围",
    "various_show_battery_temperature": "维护版临时作用域实测电池页显示模块格式的温度",
    "various_hide_report_ondetails": "已修复旧菜单编号，当前 ROM 缺少原版显示举报项所需的应用商店入口",
    "various_disable_dock_suggest": "实机确认隐藏推荐项，常用项和添加按钮保留",
    "system_statusbaricons_wifi": "保持 Wi-Fi 连接，图标隐藏与恢复对照通过",
    "system_cc_hide_edit": "控制中心底部编辑按钮隐藏与恢复对照通过",
    "system_hidestatusbar_whenscreenshot": "原版两种截图通过；Nuwa 系统截图开关对照通过",
    "controls_hidenavbar_whenscreenshot": "已适配当前导航栏视图，系统截图中底部手势线隐藏",
    "system_statusbaricons_bluetoothicn": "原版恢复通过；Nuwa 蓝牙槽位开关对照通过",
    "system_statusbar_mobiletype_single": "0.1.23 实机断开 Wi-Fi 后显示独立 5G 网标，数据卡切换待实机",
    "system_cc_show_stepcount": "小米健康首页、授权组件和控制中心步数一致，开关对照通过",
}
RESTRICTED = (
    "disableintegrity", "downgrade", "removesecure", "nopassword", "untrusted", "disable_defraud",
    "disable_strongauth", "skip_interceptperm", "skip_securityscan", "wifipassword", "miuiinstaller",
    "statusbaricons_ble_unlock", "various_disableapp", "various_restrictapp", "installer_purify",
)


def translations():
    result = {}
    for locale in ("values", "values-zh-rCN"):
        for file in sorted((RES / locale).glob("*.xml")):
            for item in ElementTree.parse(file).getroot().findall("string"):
                result[item.attrib["name"]] = "".join(item.itertext()).strip()
    return result


def attribute(node, name, default=""):
    return node.get(ANDROID + name, default)


def clean(value):
    return " ".join(value.split()).replace("|", "\\|")


def rows():
    strings = translations()
    for file in sorted((RES / "xml").glob("prefs_*.xml")):
        for node in ElementTree.parse(file).iter():
            raw = attribute(node, "key")
            key = raw.removeprefix("pref_key_")
            if raw == key or not key.startswith(PRODUCT_PREFIXES) or key.startswith("eufixer_ui_") or node.tag.endswith("Category"):
                continue
            title = attribute(node, "title", key)
            title = strings.get(title.removeprefix("@string/"), title)
            default = attribute(node, "defaultValue", "—")
            target = TARGETS.get(key)
            if target is None:
                target = "SystemUI" if key.startswith(("system_statusbar", "system_cc_", "system_qs_")) else DEVICES[key.split("_", 1)[0]]
            if key.startswith("system_statusbaricons_battery"):
                target = "SystemUI 电池视图"
            condition = SOURCE_HOOKS.get(key)
            if condition is None:
                depends_on = attribute(node, "dependency")
                condition = ("开启 " + depends_on.removeprefix("pref_key_") + " 后，切换本项并比较 " + title
                             if depends_on else "切换本项，复现并比较 " + title)
            status = OBSERVED.get(key, "静态登记，待实机")
            if any(token in key for token in RESTRICTED):
                status = "静态登记，安全设置专项"
            yield tuple(map(clean, (file.stem, title, key, default, target, condition, status)))


def main():
    entries = list(dict.fromkeys(rows()))
    print("# Android 16 功能测试矩阵\n")
    print(f"公开源码共登记 {len(entries)} 个设置入口，对应 {len({entry[2] for entry in entries})} 个不同设置键，含子项和默认关闭项。")
    print("组件名含斜杠的行需要在实测时记录具体进程。现装测试版、维护版的观测结果见 [实机报告](nuwa-compatibility.md)。\n")
    print("| 页面 | 项目 | 设置键 | 默认值 | 目标组件 | 触发及预期 | 状态 |")
    print("|---|---|---|---|---|---|---|")
    for entry in entries:
        print("| " + " | ".join(entry) + " |")


if __name__ == "__main__":
    main()
