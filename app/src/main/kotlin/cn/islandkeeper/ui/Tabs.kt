package cn.islandkeeper.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import cn.islandkeeper.IslandService
import cn.islandkeeper.KeeperPrefs
import cn.islandkeeper.KeeperState
import cn.islandkeeper.R
import cn.islandkeeper.glass.LiquidButton
import cn.islandkeeper.util.CoverPresets
import cn.islandkeeper.util.VivoIntents
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.RoundedRectangle

private fun statusText(running: Boolean): String =
    if (running) {
        "运行中 · ${KeeperState.playbackState} · 会话 ${if (KeeperState.sessionActive) "active" else "inactive"}" +
            " · 音频 ${KeeperState.audioTrackState} · 心跳 ${KeeperState.heartbeatCount} 次"
    } else {
        "未运行 · 开启前请先完成「音源应用管理」白名单"
    }

// ══════════════════════════════════════════════════════════ Tab 1：开关信息

@Composable
fun HomeTab(
    backdrop: Backdrop,
    glass: GlassParams,
    prefs: KeeperPrefs,
    running: Boolean,
    tick: Int,
    coverPreview: ImageBitmap,
    showGuide: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    cb: AppCallbacks
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(prefs.title) }
    var artist by remember { mutableStateOf(prefs.artist) }
    var album by remember { mutableStateOf(prefs.album) }
    val checks = remember(tick) { checkSetupItems(context) }

    // 搜索栏是真功能：按关键词过滤下面的玻璃卡片组，而不是摆设
    val q = query.trim()
    fun match(vararg keywords: String): Boolean =
        q.isEmpty() || keywords.any { it.contains(q, ignoreCase = true) }

    val sSwitch = match("开关", "常驻", "状态", "服务", "会话", "媒体")
    val sGuide = showGuide && match("向导", "设置", "权限", "电池", "白名单", "通知")
    val sContent = match("文案", "标题", "副标题", "专辑", "内容", "保存", "文字")
    val sCover = match("封面", "图标", "相册", "预设", "图片")
    val sWall = match("底图", "壁纸", "玻璃", "折射", "绚丽", "自定义", "背景")
    val sHelp = match("排障", "引导", "诊断", "白名单", "关于", "步骤", "风险")
    val matched = listOf(sSwitch, sGuide, sContent, sCover, sWall, sHelp).count { it }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .padding(horizontal = 16f.dp)
            .padding(bottom = 170f.dp),
        verticalArrangement = Arrangement.spacedBy(14f.dp)
    ) {
        Spacer(Modifier.height(24f.dp))
        BasicText("IslandKeeper", style = glassTitleStyle)
        BasicText("伪·原子岛常驻 · v1.3 液态玻璃", style = glassSectionStyle)
        GlassSmall("玻璃参数默认满配；底图越绚丽，折射与色散越明显")

        // ---- 玻璃搜索栏 ----
        GlassSearchBar(
            value = query,
            onValueChange = onQueryChange,
            hint = "搜索设置项：常驻 / 底图 / 封面 / 诊断",
            backdrop = backdrop,
            glass = glass
        )
        if (q.isNotEmpty()) {
            GlassSmall(
                if (matched == 0) "没有匹配项，试试：常驻 / 底图 / 封面 / 诊断"
                else "找到 $matched 组设置 · 清空搜索可看全部"
            )
        }

        // ---- 主开关（带标签的玻璃开关行）----
        if (sSwitch) {
            GlassCard(backdrop, glass, title = "开关信息") {
                GlassSettingSwitch(
                    label = "开启常驻",
                    subtitle = "前台服务 + 真实无声流 + 活跃 MediaSession",
                    checked = running,
                    onCheckedChange = cb.onToggleService,
                    backdrop = backdrop
                )
                GlassSmall(statusText(running))
                GlassBody("关闭时会话失活、AudioTrack 释放、通知移除，岛立即消失。")
            }
        }

        // ---- 首次设置向导 ----
        if (sGuide) {
            GlassCard(backdrop, glass, title = "① 首次设置向导") {
                checks.forEach { (name, ok) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        GlassLabel(name)
                        BasicText(if (ok) "✅ 已满足" else "⚠ 未满足", style = glassBodyStyle)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10f.dp)) {
                    LiquidButton({ cb.onRequestNotif() }, backdrop) { BasicText("通知权限", style = glassBodyStyle) }
                    LiquidButton(
                        { VivoIntents.openBatteryOptimization(context) }, backdrop
                    ) { BasicText("电池优化", style = glassBodyStyle) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10f.dp)) {
                    LiquidButton(
                        { VivoIntents.openVivoManager(context) }, backdrop
                    ) { BasicText("i管家自启动", style = glassBodyStyle) }
                    LiquidButton(
                        { cb.onSnack("最近任务 → 长按 IslandKeeper 卡片 → 锁定") }, backdrop
                    ) { BasicText("锁定卡片", style = glassBodyStyle) }
                }
                GlassBody("【最关键】控制中心 → 长按音乐控件 → 设置 → 更多设置 → 音源应用管理 → 全部应用 → 勾选 IslandKeeper → 显示位置勾「原子岛」。图文步骤在「关于」页或右下角 FAB。")
                LiquidButton({ cb.onGuideDone() }, backdrop) { BasicText("完成向导", style = glassBodyStyle) }
            }
        }

        // ---- 岛上内容 ----
        if (sContent) {
            GlassCard(backdrop, glass, title = "岛上内容（改完点保存）") {
                GlassTextField(title, { title = it }, "主标题（默认 ♾ 常驻中）", backdrop, glass)
                GlassTextField(artist, { artist = it }, "副标题 / 歌手行", backdrop, glass)
                GlassTextField(album, { album = it }, "专辑 / 备注行", backdrop, glass)
                LiquidButton(
                    {
                        prefs.title = title.ifBlank { "♾ 常驻中" }
                        prefs.artist = artist.ifBlank { "IslandKeeper · 无声常驻" }
                        prefs.album = album
                        cb.onApplyContent()
                    },
                    backdrop
                ) { BasicText("保存并立即生效", style = glassBodyStyle) }
            }
        }

        // ---- 岛上封面 ----
        if (sCover) {
            GlassCard(backdrop, glass, title = "岛上图标 / 封面") {
                Row(horizontalArrangement = Arrangement.spacedBy(14f.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        coverPreview, null,
                        Modifier.size(72f.dp).clip(RoundedCornerShape(16f.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6f.dp)) {
                        GlassLabel("内置预设")
                        Row(horizontalArrangement = Arrangement.spacedBy(8f.dp)) {
                            listOf(
                                "主子" to KeeperPrefs.COVER_MUSE,
                                "极光" to KeeperPrefs.COVER_AURORA,
                                "墨黑" to KeeperPrefs.COVER_INK,
                                "薄荷" to KeeperPrefs.COVER_MINT
                            ).forEach { (name, value) ->
                                LiquidButton(
                                    {
                                        prefs.cover = value
                                        IslandService.requestApplyContent(context)
                                        cb.onApplyContent()
                                    },
                                    backdrop
                                ) { BasicText(name, style = glassSmallStyle) }
                            }
                        }
                    }
                }
                LiquidButton({ cb.onPickCover() }, backdrop) {
                    BasicText("从相册选图（自定义封面）", style = glassBodyStyle)
                }
            }
        }

        // ---- 自定义底图（v1.1 新增）----
        if (sWall) {
            GlassCard(backdrop, glass, title = "自定义底图 · 让液态玻璃更明显") {
                GlassBody("玻璃的 vibrancy / blur / lens 都是折射下层像素，纯色或暗淡背景上看不出边缘色散。内置了一张高饱和绚丽壁纸，也可以换成你自己的图。")
                Row(horizontalArrangement = Arrangement.spacedBy(10f.dp)) {
                    LiquidButton({ cb.onPickWallpaper() }, backdrop) {
                        BasicText("选择自定义底图", style = glassBodyStyle)
                    }
                    LiquidButton({ cb.onResetWallpaper() }, backdrop) {
                        BasicText("恢复内置", style = glassBodyStyle)
                    }
                }
                GlassSmall("图片只存在 App 内部私有目录，不申请存储权限、不联网。")
            }
        }

        // ---- 玻璃卡片列表：排障与引导 ----
        if (sHelp) {
            GlassListCard(backdrop, glass, title = "排障与引导") {
                GlassListRow(
                    icon = "📖", title = "音源白名单图文",
                    subtitle = "出岛前提，含分步示意图",
                    onClick = { cb.onOpenDialog(DLG_WHITELIST) }
                )
                GlassDivider()
                GlassListRow(
                    icon = "⚠", title = "边界与风险",
                    subtitle = "私有机制 / 拿不到原子岛时的降级",
                    onClick = { cb.onOpenDialog(DLG_RISK) }
                )
                GlassDivider()
                GlassListRow(
                    icon = "✦", title = "关于液态玻璃",
                    subtitle = "AGSL 折射链与四个满配参数",
                    onClick = { cb.onOpenDialog(DLG_GLASS) }
                )
                GlassDivider()
                GlassListRow(
                    icon = "🩺", title = "诊断页",
                    subtitle = "服务 / 会话 / 音频状态",
                    onClick = { cb.onGoParams() }
                )
            }
        }
    }
}

// ══════════════════════════════════════════════════════════ Tab 2：参数

@Composable
fun ParamsTab(
    backdrop: Backdrop,
    glass: GlassParams,
    prefs: KeeperPrefs,
    running: Boolean,
    tick: Int,
    magnifierOn: Boolean,
    segment: Int,
    onSegmentChange: (Int) -> Unit,
    cb: AppCallbacks
) {
    val context = LocalContext.current
    var target by remember { mutableStateOf(prefs.targetPackage) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .padding(horizontal = 16f.dp)
            .padding(bottom = 170f.dp),
        verticalArrangement = Arrangement.spacedBy(14f.dp)
    ) {
        Spacer(Modifier.height(24f.dp))
        BasicText("参数", style = glassTitleStyle)
        BasicText("GlassPlayground · 单块玻璃满配", style = glassSectionStyle)

        // ---- 玻璃分段控件：把超长参数页拆成三个子页 ----
        GlassSegmented(
            items = listOf("玻璃", "引擎", "诊断"),
            selectedIndex = segment,
            onSelect = onSegmentChange,
            backdrop = backdrop,
            glass = glass
        )

        when (segment) {
            0 -> {
                // 满配单块玻璃预览
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(200f.dp)
                            .liquidGlass(backdrop, glass, shape = { RoundedRectangle(100f.dp) }, cornerRadius = 100f),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText("液态透亮", style = glassSectionStyle)
                    }
                }

                // 四个滑杆：默认值全部拉满
                GlassCard(backdrop, glass, title = "GlassPlaygroundContent 四滑杆（默认满配）") {
                    GlassSmall("blurRadiusDp 32 · refractionHeightFrac 1 · refractionAmountFrac 1 · chromaticAberration 1")
                    GlassSettingSlider(
                        label = "blurRadiusDp", value = glass.blurDp,
                        valueRange = 0f..32f, backdrop = backdrop,
                        onValueChange = { cb.onGlassChange(0, it) }
                    )
                    GlassSettingSlider(
                        label = "refractionHeightFrac", value = glass.heightFrac,
                        valueRange = 0f..1f, backdrop = backdrop,
                        onValueChange = { cb.onGlassChange(1, it) }
                    )
                    GlassSettingSlider(
                        label = "refractionAmountFrac", value = glass.amountFrac,
                        valueRange = 0f..1f, backdrop = backdrop,
                        onValueChange = { cb.onGlassChange(2, it) }
                    )
                    GlassSettingSlider(
                        label = "chromaticAberration", value = glass.chroma,
                        valueRange = 0f..1f, backdrop = backdrop,
                        onValueChange = { cb.onGlassChange(3, it) }
                    )
                    LiquidButton({ cb.onFullGlass() }, backdrop) {
                        BasicText("恢复满配", style = glassBodyStyle)
                    }
                    GlassSmall("色散开关在 > 0 时开启；depthEffect 常开，边缘折射最立体。")
                }

                // 悬浮检视球（玻璃开关行）
                GlassCard(backdrop, glass, title = "可拖拽放大镜 / 悬浮检视球") {
                    GlassSettingSwitch(
                        label = "开启放大镜",
                        subtitle = "拖到任意位置，实时放大折射下层内容",
                        checked = magnifierOn,
                        onCheckedChange = cb.onMagnifierChange,
                        backdrop = backdrop
                    )
                }
            }

            1 -> {
                GlassCard(backdrop, glass, title = "常驻运行参数") {
                    CycleButton("音频焦点", if (prefs.focusMode == KeeperPrefs.FOCUS_GAIN) "B 激进 AUDIOFOCUS_GAIN" else "A 不抢焦点（推荐）", backdrop) {
                        val next = prefs.focusMode != KeeperPrefs.FOCUS_GAIN
                        prefs.focusMode = if (next) KeeperPrefs.FOCUS_GAIN else KeeperPrefs.FOCUS_NONE
                        IslandService.requestApplyContent(context)
                        if (prefs.focusMode == KeeperPrefs.FOCUS_GAIN) {
                            cb.onSnack("⚠ 激进模式会压低/暂停其他 App 播放")
                        }
                    }
                    val heartbeats = listOf(2, 3, 4, 5)
                    CycleButton("会话心跳", "${prefs.heartbeatSeconds} 秒", backdrop) {
                        val i = heartbeats.indexOf(prefs.heartbeatSeconds)
                        prefs.heartbeatSeconds = heartbeats[(i + 1) % heartbeats.size]
                        IslandService.requestApplyContent(context)
                    }
                    val timers = listOf(0, 15, 30, 60, 120)
                    CycleButton("定时关闭", if (prefs.timerMinutes == 0) "不启用" else "${prefs.timerMinutes} 分钟", backdrop) {
                        val i = timers.indexOf(prefs.timerMinutes)
                        prefs.timerMinutes = timers[(i + 1) % timers.size]
                    }
                    GlassDivider()
                    GlassSettingSwitch(
                        label = "仅充电时常驻",
                        subtitle = "拔电后自动停止常驻，省电",
                        checked = prefs.chargeOnly,
                        onCheckedChange = { prefs.chargeOnly = it },
                        backdrop = backdrop
                    )
                    val clicks = listOf(
                        KeeperPrefs.CLICK_APP to "打开本 App",
                        KeeperPrefs.CLICK_TARGET to "打开指定 App",
                        KeeperPrefs.CLICK_NONE to "无动作"
                    )
                    CycleButton("点击岛行为", clicks.first { it.first == prefs.clickAction }.second, backdrop) {
                        val i = clicks.indexOfFirst { it.first == prefs.clickAction }
                        prefs.clickAction = clicks[(i + 1) % clicks.size].first
                        IslandService.requestApplyContent(context)
                    }
                    if (prefs.clickAction == KeeperPrefs.CLICK_TARGET) {
                        GlassTextField(target, { target = it }, "目标包名，如 com.tencent.mm", backdrop, glass)
                        LiquidButton(
                            {
                                prefs.targetPackage = target.trim()
                                IslandService.requestApplyContent(context)
                                cb.onSnack("已保存目标包名")
                            },
                            backdrop
                        ) { BasicText("保存包名", style = glassBodyStyle) }
                    }
                }
            }

            else -> {
                GlassListCard(backdrop, glass, title = "诊断（每秒刷新）") {
                    GlassListRow("●", "服务进程", trailing = if (running) "运行中" else "未运行")
                    GlassDivider()
                    GlassListRow("◎", "MediaSession", trailing = if (KeeperState.sessionActive) "active" else "inactive")
                    GlassDivider()
                    GlassListRow("♪", "PlaybackState", trailing = KeeperState.playbackState)
                    GlassDivider()
                    GlassListRow("▤", "AudioTrack", trailing = KeeperState.audioTrackState)
                    GlassDivider()
                    GlassListRow("♥", "会话心跳", trailing = "${KeeperState.heartbeatCount} 次")
                    GlassDivider()
                    BasicText(buildDiagnostics(context, running), style = glassSmallStyle)
                }
                GlassCard(backdrop, glass, title = "提示") {
                    GlassBody("诊断数据每秒自动刷新，无需手动操作。若会话 inactive 或 AudioTrack 未运行，检查通知权限、电池优化与 i管家后台放行。")
                    LiquidButton({ cb.onSnack("诊断快照已刷新") }, backdrop) {
                        BasicText("我已知晓", style = glassBodyStyle)
                    }
                }
            }
        }
    }
}

@Composable
private fun CycleButton(
    label: String,
    value: String,
    backdrop: Backdrop,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        GlassLabel(label)
        LiquidButton(onClick, backdrop) { BasicText(value, style = glassBodyStyle) }
    }
}

// ══════════════════════════════════════════════════════════ Tab 3：关于

@Composable
fun AboutTab(backdrop: Backdrop, glass: GlassParams, cb: AppCallbacks) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .padding(horizontal = 16f.dp)
            .padding(bottom = 170f.dp),
        verticalArrangement = Arrangement.spacedBy(14f.dp)
    ) {
        Spacer(Modifier.height(24f.dp))
        BasicText("关于", style = glassTitleStyle)
        BasicText("IslandKeeper v1.3 · Liquid Glass Edition", style = glassSectionStyle)

        GlassCard(backdrop, glass, title = "这是什么") {
            GlassBody("一个「媒体会话伪造器 / 原子岛内容投放器」：用一条真实但全 0 的无声 PCM 流撑起长期 STATE_PLAYING 的活跃 MediaSession，把自定义文案与封面写进 MediaMetadata，由 vivo 原子随身听原生渲染官方原子岛。")
            GlassSmall("不画悬浮窗、不读通知、不联网、不用无障碍。")
        }

        // ---- 玻璃卡片列表：UI 与依赖 ----
        GlassListCard(backdrop, glass, title = "UI 与依赖") {
            GlassListRow("◈", "UI", trailing = "Jetpack Compose 1.11")
            GlassDivider()
            GlassListRow("◇", "效果库", trailing = "AndroidLiquidGlass 2.0.0")
            GlassDivider()
            GlassListRow("▭", "形状库", trailing = "Kyant0 Shapes 1.2.0")
            GlassDivider()
            GlassListRow("⚒", "工具链", trailing = "Kotlin 2.4.10 · AGP 8.13")
            GlassDivider()
            GlassListRow("⚖", "许可", trailing = "Apache License 2.0")
            GlassDivider()
            GlassSmall("官方仓库：github.com/Kyant0/AndroidLiquidGlass")
        }

        // ---- 玻璃卡片列表：深入了解（点开玻璃对话框）----
        GlassListCard(backdrop, glass, title = "深入了解") {
            GlassListRow(
                icon = "📖", title = "vivo 音源白名单（出岛前提）",
                subtitle = "点开看图文步骤",
                onClick = { cb.onOpenDialog(DLG_WHITELIST) }
            )
            GlassDivider()
            GlassListRow(
                icon = "⚠", title = "边界与风险",
                subtitle = "私有机制 / 降级说明",
                onClick = { cb.onOpenDialog(DLG_RISK) }
            )
            GlassDivider()
            GlassListRow(
                icon = "✦", title = "关于液态玻璃",
                subtitle = "折射链与满配参数",
                onClick = { cb.onOpenDialog(DLG_GLASS) }
            )
        }

        GlassCard(backdrop, glass, title = "vivo 音源白名单（出岛前提）") {
            Image(
                painterResource(R.drawable.step_flow), null,
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16f.dp)),
                contentScale = ContentScale.FillWidth
            )
            GlassBody("① 先打开「开启常驻」，让本 App 处于正在播放媒体状态。")
            GlassBody("② 下拉控制中心 → 长按音乐播放控件。")
            GlassBody("③ 右上角设置 → 更多设置 → 音源应用管理 → 全部应用。")
            GlassBody("④ 勾选 IslandKeeper → 显示位置勾选控制中心 / 锁屏 / 通知中心 / 原子岛。")
            LiquidButton({ VivoIntents.openAtomSettings(context) }, backdrop) {
                BasicText("尝试打开随身听设置", style = glassBodyStyle)
            }
        }

        GlassCard(backdrop, glass, title = "验收标准") {
            GlassBody("开启后状态栏出现官方原子岛，显示自定义图标与文字；熄屏、锁屏、切 App、同时播放真实音乐、拔插耳机、30 分钟后岛仍在；全程听不到声音、听歌不被打断；点关闭后岛立即消失。")
        }

        GlassCard(backdrop, glass, title = "关于本机") {
            GlassBody("目标设备：第五代骁龙 8 至尊版 / 16GB RAM。AGSL 折射着色器在高通 Adreno 上满配运行无压力，四个滑杆默认全部拉满，玻璃完全液态透亮。")
            GlassSmall("若某机型不支持 RuntimeShader（API < 33），效果会自动退化为模糊，服务与岛逻辑不受影响。")
        }
    }
}
