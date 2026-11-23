package cn.islandkeeper.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.islandkeeper.IslandService
import cn.islandkeeper.KeeperPrefs
import cn.islandkeeper.R
import cn.islandkeeper.glass.LiquidBottomTab
import cn.islandkeeper.glass.LiquidBottomTabs
import cn.islandkeeper.glass.LiquidButton
import cn.islandkeeper.util.CoverPresets
import cn.islandkeeper.util.VivoIntents
import cn.islandkeeper.util.WallpaperStore
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** 把各 Tab 需要的动作打包，避免层层透传十几个 lambda */
data class AppCallbacks(
    val onToggleService: (Boolean) -> Unit,
    val onApplyContent: () -> Unit,
    val onPickWallpaper: () -> Unit,
    val onResetWallpaper: () -> Unit,
    val onPickCover: () -> Unit,
    val onRequestNotif: () -> Unit,
    val onGuideDone: () -> Unit,
    val onGlassChange: (index: Int, value: Float) -> Unit,
    val onFullGlass: () -> Unit,
    val onMagnifierChange: (Boolean) -> Unit,
    val onGoAbout: () -> Unit,
    val onGoParams: () -> Unit,
    val onSnack: (String) -> Unit,
    val onOpenSheet: () -> Unit,
    val onOpenDialog: (kind: Int) -> Unit
)

private val tabItems = listOf(
    "⏻" to "开关信息",
    "⚙" to "参数",
    "ⓘ" to "关于"
)

/** 对话框种类：0 关 / 1 音源白名单图文 / 2 边界与风险 / 3 关于液态玻璃（同包共用） */
const val DLG_NONE = 0
const val DLG_WHITELIST = 1
const val DLG_RISK = 2
const val DLG_GLASS = 3

@Composable
fun IslandKeeperApp() {
    val context = LocalContext.current
    val prefs = remember { KeeperPrefs(context.applicationContext) }

    // 底图层与界面内容层分别记录为 backdrop：所有玻璃都折射它们
    val backdrop = rememberLayerBackdrop()
    val contentBackdrop = rememberLayerBackdrop()

    var wallpaper by remember { mutableStateOf(WallpaperStore.load(context, prefs)) }
    // 底图柔和淡入：窗口底色（浅白/夜间暗白）→ 壁纸 alpha 淡入，消除「纯色 → 图片」硬切，
    // 也让夜间暗开屏到亮紫底图的过渡不刺眼；约 280ms，期间 Room/prefs 参数一并就位。
    val wallpaperAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { wallpaperAlpha.animateTo(1f, animationSpec = tween(280)) }
    var coverPreview by remember { mutableStateOf(CoverPresets.build(context, prefs).asImageBitmap()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var magnifierOn by remember { mutableStateOf(prefs.magnifierEnabled) }
    var showGuide by rememberSaveable { mutableStateOf(!prefs.setupDone) }

    // v1.1 新增的 8 类玻璃组件所需状态
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var snackSeq by remember { mutableIntStateOf(0) }
    var snack by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var dialogKind by remember { mutableIntStateOf(DLG_NONE) }
    var homeQuery by rememberSaveable { mutableStateOf("") }
    var paramsSeg by rememberSaveable { mutableIntStateOf(0) }

    // 玻璃四参数（默认全部拉满 = 单块玻璃满配）
    var blurDp by remember { mutableFloatStateOf(prefs.glassBlurDp) }
    var heightFrac by remember { mutableFloatStateOf(prefs.glassRefractionHeight) }
    var amountFrac by remember { mutableFloatStateOf(prefs.glassRefractionAmount) }
    var chroma by remember { mutableFloatStateOf(prefs.glassChromatic) }
    val glass = GlassParams(blurDp, heightFrac, amountFrac, chroma)

    // 每秒重组一次，驱动服务状态与诊断数据
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(1000)
            tick++
        }
    }
    val running = remember(tick) { isServiceRunning(context) }

    fun emitSnack(text: String) {
        snackSeq += 1
        snack = snackSeq to text
    }

    val pickWallpaper = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            if (WallpaperStore.save(context, uri)) {
                prefs.wallpaperCustom = true
                wallpaper = WallpaperStore.load(context, prefs)
                emitSnack("自定义底图已生效，玻璃折射会更明显")
            } else {
                emitSnack("图片读取失败，换一张试试")
            }
        }
    }

    val pickCover = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && CoverPresets.saveCustom(context, uri)) {
            prefs.cover = KeeperPrefs.COVER_CUSTOM
            coverPreview = CoverPresets.build(context, prefs).asImageBitmap()
            IslandService.requestApplyContent(context)
            emitSnack("岛上封面已更换")
        }
    }

    val requestNotif = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val callbacks = AppCallbacks(
        onToggleService = { on ->
            if (on) {
                prefs.serviceEnabled = true
                try {
                    // 从用户可见的 Activity 启动，满足 Android 12+ FGS 启动限制
                    IslandService.startFromUi(context)
                    emitSnack("已开启 · 请确认已把本 App 加为音源")
                } catch (e: Throwable) {
                    prefs.serviceEnabled = false
                    emitSnack("启动被系统拒绝：${e.javaClass.simpleName}")
                }
            } else {
                prefs.serviceEnabled = false
                IslandService.requestStop(context)
                emitSnack("已关闭 · 会话与通知一并释放，岛立即消失")
            }
        },
        onApplyContent = {
            IslandService.requestApplyContent(context)
            coverPreview = CoverPresets.build(context, prefs).asImageBitmap()
            emitSnack(if (running) "已保存并立即生效" else "已保存，开启常驻后生效")
        },
        onPickWallpaper = {
            pickWallpaper.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onResetWallpaper = {
            WallpaperStore.reset(context)
            prefs.wallpaperCustom = false
            wallpaper = WallpaperStore.load(context, prefs)
            emitSnack("已恢复内置绚丽底图")
        },
        onPickCover = {
            pickCover.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onRequestNotif = { requestNotif.launch(Manifest.permission.POST_NOTIFICATIONS) },
        onGuideDone = {
            prefs.setupDone = true
            showGuide = false
            emitSnack("向导完成，记得去音源应用管理勾选「原子岛」")
        },
        onGlassChange = { index, value ->
            when (index) {
                0 -> { blurDp = value; prefs.glassBlurDp = value }
                1 -> { heightFrac = value; prefs.glassRefractionHeight = value }
                2 -> { amountFrac = value; prefs.glassRefractionAmount = value }
                3 -> { chroma = value; prefs.glassChromatic = value }
            }
        },
        onFullGlass = {
            prefs.fullGlass()
            blurDp = 32f
            heightFrac = 1f
            amountFrac = 1f
            chroma = 1f
            emitSnack("已恢复单块玻璃满配")
        },
        onMagnifierChange = { on ->
            magnifierOn = on
            prefs.magnifierEnabled = on
            emitSnack(if (on) "放大镜已开启，拖动它检视折射" else "放大镜已关闭")
        },
        onGoAbout = { tab = 2 },
        onGoParams = { tab = 1; paramsSeg = 0 },
        onSnack = { emitSnack(it) },
        onOpenSheet = { showSheet = true },
        onOpenDialog = { dialogKind = it }
    )

    Box(Modifier.fillMaxSize()) {
        // 1) 底图：内置绚丽壁纸 或 用户自定义图片
        Image(
            painter = BitmapPainter(wallpaper),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .alpha(wallpaperAlpha.value)
                .layerBackdrop(backdrop),
            contentScale = ContentScale.Crop
        )

        // 2) 界面内容（同时记录给放大镜折射）
        Box(Modifier.fillMaxSize().layerBackdrop(contentBackdrop)) {
            when (tab) {
                0 -> HomeTab(
                    backdrop, glass, prefs, running, tick, coverPreview, showGuide,
                    homeQuery, { homeQuery = it }, callbacks
                )
                1 -> ParamsTab(
                    backdrop, glass, prefs, running, tick, magnifierOn,
                    paramsSeg, { paramsSeg = it }, callbacks
                )
                else -> AboutTab(backdrop, glass, callbacks)
            }
        }

        // 3) 可拖拽放大镜 / 悬浮检视球
        if (magnifierOn) MagnifierBall(backdrop, contentBackdrop)

        // 4) 玻璃 FAB：右下角、Dock 上方，点开底部抽屉
        GlassFab(
            onClick = { showSheet = true },
            backdrop = backdrop,
            glass = glass,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24f.dp, bottom = 108f.dp)
        )

        // 5) 玻璃 Snackbar：Dock 上方，替换系统 Toast
        GlassSnackbar(
            message = snack?.second,
            resetKey = snack?.first ?: 0,
            onDismiss = { snack = null },
            backdrop = backdrop,
            glass = glass,
            modifier = Modifier.padding(horizontal = 24f.dp, vertical = 100f.dp)
        )

        // 6) 液态融合 Dock：开关信息 / 参数 / 关于
        LiquidBottomTabs(
            selectedTabIndex = { tab },
            onTabSelected = { tab = it },
            backdrop = backdrop,
            tabsCount = 3,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20f.dp, vertical = 16f.dp)
                .navigationBarsPadding()
        ) {
            tabItems.forEachIndexed { index, (icon, label) ->
                LiquidBottomTab(onClick = { tab = index }) {
                    BasicText(icon, style = TextStyle(Color.White, 18f.sp))
                    BasicText(label, style = TextStyle(Color.White, 11f.sp))
                }
            }
        }

        // 7) 玻璃底部抽屉（盖在 Dock 之上，模态）
        GlassBottomSheet(
            visible = showSheet,
            onDismiss = { showSheet = false },
            backdrop = backdrop,
            glass = glass,
            title = "快捷动作",
            modifier = Modifier.padding(horizontal = 12f.dp, vertical = 12f.dp)
        ) {
            GlassListRow(
                "⏻", if (running) "关闭常驻" else "开启常驻",
                subtitle = "前台服务 + 真实无声流 + 活跃 MediaSession"
            ) {
                callbacks.onToggleService(!running)
                showSheet = false
            }
            GlassDivider()
            GlassListRow("✦", "恢复玻璃满配", subtitle = "四滑杆全部拉满") {
                callbacks.onFullGlass()
                showSheet = false
            }
            GlassDivider()
            GlassListRow(
                "⌕", if (magnifierOn) "关闭放大镜" else "开启放大镜",
                subtitle = "可拖拽的液态检视球"
            ) {
                callbacks.onMagnifierChange(!magnifierOn)
                showSheet = false
            }
            GlassDivider()
            GlassListRow("🖼", "更换底图", subtitle = "底图越绚丽，折射越明显") {
                callbacks.onPickWallpaper()
                showSheet = false
            }
            GlassDivider()
            GlassListRow("📖", "音源白名单图文", subtitle = "出岛前提") {
                dialogKind = DLG_WHITELIST
                showSheet = false
            }
        }

        // 8) 玻璃对话框（最上层）
        GlassDialog(
            visible = dialogKind != DLG_NONE,
            onDismiss = { dialogKind = DLG_NONE },
            backdrop = backdrop,
            glass = glass,
            title = when (dialogKind) {
                DLG_WHITELIST -> "vivo 音源白名单"
                DLG_RISK -> "边界与风险"
                else -> "关于液态玻璃"
            }
        ) {
            when (dialogKind) {
                DLG_WHITELIST -> {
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
                DLG_RISK -> {
                    GlassBody("依赖 vivo 私有机制，后续版本可能收紧白名单、校验真实音频流或签名，功能可能失效。")
                    GlassBody("「显示位置」按音源能力分配，部分第三方音源没有「原子岛」项。拿不到时只能退到控制中心 / 锁屏 / 通知中心的随身听卡片，或改用系统本地音乐作音源（会失去自定义图标）。")
                    GlassBody("Android 12+ 普遍禁止后台启动 FGS，开机自启可能被拒，此时会发「点一下恢复」通知。")
                    GlassSmall("纯个人折腾用途，不上架应用商店，不冒充系统功能。")
                }
                else -> {
                    GlassBody("所有控件共用同一条 AGSL 折射链：vibrancy 提饱和 → blur 打散 → lens 按 SDF 做边缘折射与色散 → 一层高光。")
                    GlassBody("表面只画 7% 白，因此是「完全液态透亮」而非磨砂卡片；底图越绚丽，边缘色散越明显，所以专门加了自定义底图。")
                    GlassKeyValue("blurRadiusDp", "32")
                    GlassKeyValue("refractionHeightFrac", "1.00")
                    GlassKeyValue("refractionAmountFrac", "1.00")
                    GlassKeyValue("chromaticAberration", "1.00")
                    GlassSmall("第五代骁龙 8 至尊版 / 16GB：Adreno 满配运行无压力。")
                }
            }
        }
    }
}
