package com.haoan.ahmujw.domain.schedule

import android.os.Build

enum class OemWidgetBrand(
    val shortLabel: String,
    val systemTitle: String,
    val steps: List<String>,
    val tip: String
) {
    COLOR_OS(
        shortLabel = "OPPO / 一加",
        systemTitle = "ColorOS（OPPO / 一加 / 真我）",
        steps = listOf(
            "回到桌面，在空白处双指向内捏合（或长按桌面空白处）进入编辑模式。",
            "点击左上角「+」或底部「卡片 / 插件」，进入组件列表。",
            "在列表里找到「安医教务」；若未直接看到，可点底部的「全部卡片 → 安卓小组件 / 插件」。",
            "选择喜欢的尺寸（2×2、4×2 或 4×4），点击或长按拖到桌面空白位置松手即可。"
        ),
        tip = "提示：若长按桌面没反应，请检查系统桌面设置里是否打开了「锁定桌面布局」。"
    ),
    HYPER_OS(
        shortLabel = "小米 / 红米",
        systemTitle = "HyperOS / MIUI（小米 / 红米）",
        steps = listOf(
            "回到桌面，在空白处双指向内捏合（或长按空白处），点击底部「添加小部件」。",
            "在顶部搜索「安医教务」，或直接滑到底部进入「支持小部件应用 / 安卓小部件」。",
            "找到「安医教务」对应的卡片尺寸，点击或长按拖动到桌面空位即可。"
        ),
        tip = "提示：若列表里暂时没有显示，请先打开一次安医教务并确认未锁定桌面布局。"
    ),
    ORIGIN_OS(
        shortLabel = "vivo / iQOO",
        systemTitle = "OriginOS（vivo / iQOO）",
        steps = listOf(
            "回到桌面，在空白处双指向内捏合（或长按空白处），点击左下角「添加（+）」。",
            "在原子组件库中向下滑动找到「安医教务」（可展开查看全部卡片尺寸）。",
            "长按选中的小组件拖动到桌面空闲位置，松手即可固定。"
        ),
        tip = "提示：vivo 系统需要至少打开过一次软件后，组件库才会刷新出该软件的小组件。"
    ),
    HARMONY_OS(
        shortLabel = "华为",
        systemTitle = "HarmonyOS（华为）",
        steps = listOf(
            "在桌面空白处双指向内捏合，点击下方「服务卡片」（部分机型显示「窗口小工具」）。",
            "在顶部搜索「安医教务」，或划到底部点击「其他 / 安卓微件」。",
            "选中想要的课表卡片尺寸，点击「添加到桌面」即可。"
        ),
        tip = "提示：部分旧版桌面路径在「窗口小工具」底部分类中，展开即可看到 2×2 / 4×2 / 4×4 卡片。"
    ),
    MAGIC_OS(
        shortLabel = "荣耀",
        systemTitle = "MagicOS（荣耀）",
        steps = listOf(
            "在桌面空白处双指向内捏合，点击底部的「桌面卡片」（或「窗口小工具」）。",
            "左右滑动或搜索找到「安医教务」，点击图标展开全部尺寸卡片。",
            "点击或长按拖动卡片到桌面空白处松手即可。"
        ),
        tip = "提示：若桌面提示无法放置，请先切换页面寻找足够大小的空白网格再拖入。"
    ),
    ONE_UI(
        shortLabel = "三星",
        systemTitle = "One UI（三星）",
        steps = listOf(
            "在桌面空白处双指向内捏合或长按，点击下方「小组件」。",
            "在列表中找到「安医教务」并点击展开，选择 2×2、4×2 或 4×4 卡片。",
            "点击「添加」或长按拖动到桌面空白处即可。"
        ),
        tip = "提示：添加后长按小组件可微调边框范围。"
    ),
    GENERIC(
        shortLabel = "其他安卓",
        systemTitle = "通用安卓桌面",
        steps = listOf(
            "在桌面空白处双指向内捏合或长按，点击「小组件 / 微件 / 插件」。",
            "在全部卡片或应用列表中找到「安医教务」，展开选择 2×2、4×2 或 4×4 卡片。",
            "点击或长按拖动到桌面空白区域松手即可。"
        ),
        tip = "提示：不同桌面入口名称可能叫「小组件」「插件」「服务卡片」或「全部卡片」。"
    );

    companion object {
        fun detectCurrentDevice(): OemWidgetBrand = detectFromStrings(
            brand = Build.BRAND.orEmpty(),
            manufacturer = Build.MANUFACTURER.orEmpty(),
            display = Build.DISPLAY.orEmpty()
        )

        fun detectFromStrings(
            brand: String,
            manufacturer: String,
            display: String = ""
        ): OemWidgetBrand {
            val combined = "$brand $manufacturer $display".lowercase()
            return when {
                combined.contains("oppo") ||
                    combined.contains("oneplus") ||
                    combined.contains("realme") ||
                    combined.contains("coloros") -> COLOR_OS
                combined.contains("xiaomi") ||
                    combined.contains("redmi") ||
                    combined.contains("poco") ||
                    combined.contains("miui") ||
                    combined.contains("hyperos") -> HYPER_OS
                combined.contains("vivo") ||
                    combined.contains("iqoo") ||
                    combined.contains("originos") -> ORIGIN_OS
                combined.contains("honor") ||
                    combined.contains("magicos") -> MAGIC_OS
                combined.contains("huawei") ||
                    combined.contains("harmony") -> HARMONY_OS
                combined.contains("samsung") -> ONE_UI
                else -> GENERIC
            }
        }
    }
}
