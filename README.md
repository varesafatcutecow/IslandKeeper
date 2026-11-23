<p align="center">
  <img src="docs/logo.png" alt="IslandKeeper" width="120"/>
</p>

<div align="center">

<a href="https://github.com/varesafatcutecow/IslandKeeper/releases/latest"><img src="https://img.shields.io/badge/%E2%86%93%20%E4%B8%8B%E8%BD%BD%20APK-v1.3-2ea44f?style=for-the-badge" alt="Download APK"/></a>
<a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue.svg" alt="License"/></a>
<img src="https://img.shields.io/badge/platform-vivo%20%2F%20iQOO%20OriginOS%207-purple.svg" alt="Platform"/>
<img src="https://img.shields.io/badge/Kotlin-2.4.10-A97BFF.svg" alt="Kotlin"/>

</div>

> 📥 **下载 / Download**：点上方绿色按钮，或前往 [Releases](https://github.com/varesafatcutecow/IslandKeeper/releases/latest) 下载 `IslandKeeper-v1.3.apk`（vivo / iQOO，OriginOS 7）。

# IslandKeeper — Fake OriginOS Island Keeper / 伪·原子岛常驻

> **一句话架构**：这不是一个「画岛」的 App，而是一个**媒体会话伪造器 / 原子岛内容投放器** —— 用一条真实但全 0 的无声 PCM 流撑起一个长期 `STATE_PLAYING` 的活跃 `MediaSession`，把自定义标题/副标题/封面写进 `MediaMetadata`，由 vivo OriginOS「原子随身听」原生渲染官方原子岛。无悬浮窗、无无障碍、无通知监听、无网络权限。

目标设备：vivo / iQOO，OriginOS 7（Android 17）。工程 `minSdk 31 / compileSdk 36 / targetSdk 36`（当前 Google 公开 SDK 最高平台为 API 36；targetSdk 36 的 App 可正常安装在 Android 17 设备上，平台向前兼容）。

---

<a id="english"></a>

## English Overview

> **Architecture in one line**: This is **not** an app that draws a fake "dynamic island". It is a **media-session emulator / island content injector** — it keeps a real, completely silent PCM stream (all-zero samples) running under a permanently `STATE_PLAYING` `MediaSession`, writes custom title / subtitle / cover art into `MediaMetadata`, and lets vivo OriginOS's native "Atomic Player" render the **official system island**. No floating window, no Accessibility Service, no notification listener, no network permission.

**What it does**: On vivo / iQOO devices running OriginOS 7, the system shows a pill-shaped "island" in the status bar for any app that has an active media session registered as an audio source. IslandKeeper exploits this by being that app — a tiny media player that plays one endless silent song, so the island never goes away. You can push your own text and icon onto the island in real time (no service restart, no audio interruption).

**Requirements**: vivo / iQOO phone with OriginOS 7 (Android 17). `minSdk 31 / compileSdk 36 / targetSdk 36`.

**Quick start** (see [§2](#2-from-install-to-island-0--1-steps--从安装到岛出现) for the full Chinese walkthrough with screenshots):
1. Install the APK, open the app, and complete the setup wizard — grant notifications, ignore battery optimizations, allow vivo autostart / background running, and lock the recent-tasks card.
2. Turn on **Keep Alive**. A silent persistent notification appears and the media session enters `STATE_PLAYING`.
3. **The critical step**: add IslandKeeper as an audio source — *Control Center → long-press the music widget → Settings → More → Audio Source Management → All Apps → check IslandKeeper → enable "Atomic Island" as a display location*.
4. Edit the island title / subtitle / cover on the home page and tap **Save & Apply**. The island refreshes instantly.
5. Verify: screen off, lock, switch apps, play real music, unplug headphones — the island stays, no sound is heard, your music is not interrupted. Tap **Turn Off** and the island disappears immediately.

**Honest caveat**: This relies on a vendor-private whitelist mechanism. OriginOS may tighten it, require a real audio stream, or check signatures in a future update. Some sources cannot be assigned to the "Atomic Island" location at all — if so, fall back to the Control Center / lock-screen card. See [§5](#5-limitations--risks--边界与风险). This is a personal tinkering project — not for app stores, not impersonating system features, no network access.

**Disclaimer / 免责声明**: This project is for learning, research and personal entertainment only. It uses a standard `MediaSession` and a silent `AudioTrack`; it **does not read or modify game/system memory, nor bypass any anti-cheat or protection mechanism**. Use at your own risk. This is an **unofficial fan project**, not affiliated with any device vendor; all trademarks belong to their respective owners. Licensed under MIT.

---

## 0. v1.1 Update (Liquid Glass Edition) / v1.1 更新

界面按 [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) 官方样式重做，**服务层（AudioTrack 无声流 / MediaSession / FGS / 保活兜底）完全保持 v1.0 不变**，只换 UI 壳。

| 更新项 | 说明 |
| --- | --- |
| 液态玻璃 UI | 官方 `AndroidLiquidGlass`（Apache-2.0）的 `backdrop 2.0.0` + `shapes 1.2.0` 两个 Android AAR 落地在 `app/libs/`；`vibrancy() → blur() → lens()` AGSL 折射链，表面仅 7% 白，**完全液态透亮** |
| 工具链 | Kotlin 2.4.10 + 官方 Compose 编译器插件 2.4.10 + AndroidX Compose 1.11.0 + AGP 8.13.0 / compileSdk 36 |
| **为什么是本地 AAR** | 官方 2.0.0 起（含 2.0.1）每个 AAR 的 `aar-metadata.properties` 都写死 `minCompileSdk=37`；2.0.1 更是把整条 Compose 1.12 依赖链抬到 `compileSdk 37 + AGP 9.1+`（首次构建报 18 个依赖不合规）。而 Google 公开 SDK **平台**最高只有 API 36（仓库里只有 `build-tools;37`，没有 `platforms;android-37`）。落地时**只把这两个 AAR 内的 `minCompileSdk` 改成 31，其余字节原样保留** —— 纯元数据门槛，不涉及任何功能删减，`vibrancy / colorFilter / blur / lens / Highlight / Capsule` 与官方 demo 完全一致，且工程完全离线可编译 |
| **自定义底图** | 内置一张高饱和多光斑绚丽壁纸（折射/色散才明显），支持相册选图替换、一键恢复内置；图片只存 App 私有目录，不申请存储权限 |
| 🥇 可拖拽放大镜 / 悬浮检视球 | 移植官方 `MagnifierContent`：合并底图与界面层 backdrop，`lens()` + 1.5× 放大，`draggable2D` 拖到哪放大折射到哪；「参数」页可开关 |
| 🥈 液态融合 Dock | 移植官方 `LiquidBottomTabs` + `DampedDragAnimation` + `InteractiveHighlight`，阻尼拖拽、按压高光、色散 |
| Dock 三个 Tab | **开关信息 / 参数 / 关于**；v1.0 的设置向导、诊断页、音源白名单图文步骤全部合并进来 |
| **四滑杆默认满配** | `blurRadiusDp=32`、`refractionHeightFrac=1`、`refractionAmountFrac=1`、`chromaticAberration=1`（>0 即开色散），等于官方 `GlassPlaygroundContent` 单块玻璃的满配；仍可手动调，一键「恢复满配」 |
| 版本号 | versionCode 2 / versionName 1.1 |

### 0.1 Eight Liquid Glass Components / 八类液态玻璃组件

`GlassWidgets.kt` 把官方效果链复用到常见控件上，**不使用任何 Material 组件**（Material 的 Surface/Card 会画不透明底色，盖住下层像素，AGSL 就折射不到底图，玻璃会退化成磨砂塑料）。所有组件共享 `liquidGlass()` 的满配参数，视觉上是「一整块液态玻璃」。

| 组件 | 实现 | 在 App 里的位置 |
| --- | --- | --- |
| 底部抽屉 / Dock | `GlassBottomSheet`（内嵌式，非独立窗口，保证 backdrop 能取到主界面像素）+ 官方融合 `LiquidBottomTabs` | Dock 常驻底部三 Tab；点右下 FAB 弹出快捷动作抽屉 |
| 悬浮按钮 FAB | `GlassFab` 整颗胶囊玻璃 | 右下角、Dock 上方 |
| 对话框 | `GlassDialog` 淡入遮罩 + 居中玻璃卡 | 关于页「深入了解」、抽屉「音源白名单图文」，共 3 种内容 |
| 搜索栏 | `GlassSearchBar` 胶囊玻璃 + `BasicTextField` + 一键清除 | 开关信息页顶部，**真功能**：按关键词过滤下方玻璃卡片组 |
| 玻璃卡片 / 列表 | `GlassListCard` + `GlassListRow` + `GlassDivider` | 排障引导、诊断项、UI 与依赖、深入了解 |
| 分段控件 Segmented | `GlassSegmented`：胶囊玻璃轨道 + spring 滑动的小玻璃指示器 | 参数页切换「玻璃 / 引擎 / 诊断」三个子页 |
| Snackbar / 底部提示条 | `GlassSnackbar` 滑入 + 3.2 秒自动消失 + 递增 key 重新计时 | 取代系统 Toast，承载所有操作反馈 |
| 开关 / 滑块 | `GlassSettingSwitch` / `GlassSettingSlider` 包装官方 `LiquidToggle` / `LiquidSlider` | 主开关、仅充电、放大镜、会话心跳、四个满配滑杆 |

> 你的机器是第五代骁龙 8 至尊版 / 16GB，AGSL 着色器满配运行无压力，因此四参数不需要保守降档。API < 33 不支持 RuntimeShader 时效果自动退化为模糊，岛的逻辑不受影响。

---

## 1. Full File Tree / 完整文件树

```
IslandKeeper/
├── settings.gradle.kts                 仓库与 module 配置
├── build.gradle.kts                    AGP 8.13.0 / Kotlin 2.4.10 / Compose compiler 2.4.10
├── gradle.properties / gradle/wrapper/gradle-wrapper.properties (Gradle 8.13)
├── gradlew / gradlew.bat
├── README.md
├── signing/islandkeeper.jks            交付签名（见 §7）
└── app/
    ├── build.gradle.kts                单 module；Compose 1.11 + app/libs 本地官方 AAR
    ├── proguard-rules.pro
    ├── libs/                           ★ 官方 AAR（仅把 minCompileSdk 改为 31，其余原样）
    │   ├── backdrop-android-2.0.0.aar
    │   └── shapes-android-1.2.0.aar
    └── src/main/
        ├── AndroidManifest.xml         权限 / FGS type / 单 Activity + 服务与接收器
        ├── kotlin/cn/islandkeeper/
        │   ├── KeeperApp.kt             Application：通知渠道
        │   ├── KeeperPrefs.kt           全部配置（含 v1.1 玻璃四参数 / 底图 / 放大镜）
        │   ├── KeeperState.kt           诊断快照
        │   ├── SilentAudioPlayer.kt     ★ 真实但完全无声的 AudioTrack 流（v1.0 原样）
        │   ├── IslandService.kt         ★ 常驻引擎：FGS + MediaSession + 通知 + 心跳
        │   ├── MediaButtonReceiver.kt / ActionReceiver.kt / BootReceiver.kt
        │   ├── KeeperTileService.kt     快捷设置磁贴
        │   ├── glass/                   ★ 官方 demo 组件内联（Apache-2.0）
        │   │   ├── LiquidBottomTabs.kt / LiquidBottomTab.kt   液态融合 Dock
        │   │   ├── LiquidButton.kt / LiquidSlider.kt / LiquidToggle.kt
        │   │   └── DampedDragAnimation.kt / InteractiveHighlight.kt / DragGestureInspector.kt
        │   ├── ui/                      ★ v1.1 Compose 界面
        │   │   ├── MainActivity.kt      ComponentActivity + setContent
        │   │   ├── IslandKeeperApp.kt   底图 backdrop + 三 Tab + Dock/FAB/抽屉/对话框/Snackbar
        │   │   ├── GlassUi.kt           通用液态玻璃 Modifier（满配效果链）
        │   │   ├── GlassWidgets.kt      ★ 8 类液态玻璃组件（见 §0.1）
        │   │   ├── Tabs.kt              开关信息 / 参数（分段控件） / 关于
        │   │   ├── MagnifierBall.kt     🥇 可拖拽放大镜
        │   │   ├── Diagnostics.kt / UiUtils.kt
        │   └── util/
        │       ├── CoverPresets.kt      内置封面 / 相册图片 → 256px 软件 Bitmap
        │       ├── VivoIntents.kt       i管家 / 随身听 跳转封装
        │       └── WallpaperStore.kt    ★ v1.1 自定义底图存取
        └── res/
            ├── drawable-nodpi/wallpaper_default.jpg  ★ 内置绚丽底图
            ├── drawable-nodpi/preset_muse.png / step_flow.png
            ├── drawable-*/ic_stat_island.png、ic_action_stop.png
            ├── values/{strings,colors,themes}.xml、drawable/{bg_card,bg_button}.xml
            ├── mipmap-*/ic_launcher*.png、mipmap-anydpi-v26/ic_launcher*.xml
            └── xml/{backup_rules,data_extraction_rules}.xml
```

**图标**：`mipmap-*`、自适应图标前景、`preset_muse.png` 全部由你发送的那张图片生成（等比缩放 + 圆形裁剪 + 108dp 安全区前景）。

---

## 2. From Install to Island: 0 → 1 Steps / 从安装到岛出现

1. **安装 APK**：`adb install -r IslandKeeper-v1.1.apk`，或直接在手机上点开安装。首次打开会在「开关信息」Tab 顶部出现设置向导卡片（完成一次后不再显示）。底部液态融合 Dock 可在「开关信息 / 参数 / 关于」之间滑动或点击切换。
2. **向导里逐项打通**（每项都有「已满足 / 未满足」与一键跳转）：
   - **通知权限**（Android 13+）：点「一键申请」，允许。
   - **忽略电池优化**：点「一键申请」，选择「允许」。这一步决定岛能不能撑过 30 分钟。
   - **vivo 自启动 / 后台运行 / 后台高耗电**：点「尝试跳转 i管家」，逐个允许。跳不过去就照向导里的手动路径：
     `i管家 → 应用管理 → 权限管理 → 自启动`；`应用管理 → 后台运行 / 后台高耗电`；`设置 → 电池 → 后台耗电管理`。
   - **锁定后台卡片**：`最近任务 → 长按 IslandKeeper 卡片 → 锁定`，防止一键清理。
   - **【最关键】音源白名单**：见下节。
3. **回主页打开「开启常驻」**。此时通知栏出现一条静默常驻通知，服务开始播放无声流，会话处于 `STATE_PLAYING`。
   > 先开服务很重要：系统通常只把「当前有活跃媒体会话」的 App 列进音源管理列表。
4. **加入音源并勾选原子岛**（OriginOS 7 官方路径）：
   ```
   控制中心 → 长按音乐播放控件 → 右上角「设置」 → 「更多设置」
     → 「音源应用管理」 → 「全部应用」 → 勾选 IslandKeeper
     → 「显示位置」勾选：控制中心 / 锁屏 / 通知中心 / 原子岛（至少勾原子岛）
   ```
   不同 OriginOS 版本菜单名略有差异；App 内「② 音源应用管理图文步骤」页有示意图与逐步说明。
5. **自定义岛上内容**：主页改主标题（默认 `♾ 常驻中`）、副标题、专辑行，选内置封面或「从相册选图」，点「保存并立即生效」。服务不重启，只重建 `MediaMetadata` + 刷新通知，岛随即刷新。
6. **验收**：熄屏、锁屏、切 App、同时播放真实音乐、拔插耳机、30 分钟后岛仍在；全程听不到任何声音、你听歌不被打断；点「关闭常驻」后岛立即消失、通知与会话一并清理。

---

## 2.5 Acceptance Criteria / 验收标准

| # | 验收项 | 预期 |
| --- | --- | --- |
| 1 | 点「开启常驻」后 | 状态栏出现**官方原子岛**，展开可见自定义图标 + 主标题 + 副标题 |
| 2 | 熄屏 / 锁屏 / 切 App / 同时播放真实音乐 / 拔插耳机 | 岛一直在；`MediaSession` 保持 `STATE_PLAYING`，心跳次数持续增长 |
| 3 | 30 分钟后 | 岛仍在（前提是电池优化白名单 + i管家后台权限 + 最近任务锁定都已设置） |
| 4 | 全程声音 | 听不到任何声音；用户听歌/看视频不被打断、不被压低（模式 A 下不申请音频焦点） |
| 5 | 改文案 / 换封面 | 点「保存并立即生效」后岛内容刷新，**服务不重启、音频流不中断** |
| 6 | 点「关闭常驻」 | 岛**立即消失**，常驻通知移除，`session.isActive=false`、AudioTrack 释放、诊断页显示 `STATE_STOPPED` |
| 7 | 媒体键 / 拔耳机 | 岛不掉（收到事件只重推 PLAYING，不真暂停） |
| 8 | 开机 / 划掉任务卡片 | `START_STICKY` + `onTaskRemoved` 尝试恢复；被系统拒绝时弹「点一下恢复」通知，点开即恢复 |

> 若第 1 项就失败且诊断页一切正常，问题几乎一定在 vivo 音源白名单或「显示位置」分配上，见 §5 风险章节。

---

## 3. Troubleshooting / 失败排查表

| 现象 | 优先检查 | 处理 |
| --- | --- | --- |
| **岛完全不显示** | ① 音源白名单里是否把本 App 加为音源并勾选「原子岛」；② 诊断页「会话 active / AudioTrack / USAGE_MEDIA 活跃数」是否都正常 | 先开服务再进音源管理；若「显示位置」里根本没有「原子岛」项 → 见下方风险章节（这是 vivo 侧限制，App 无法绕过）；可试「B 激进焦点模式」让 ROM 更愿意认定活跃音源 |
| **岛一会儿就消失**（几分钟/熄屏后） | 电池优化白名单、i管家后台高耗电、最近任务是否锁定、诊断页「心跳次数」是否还在增长 | 补齐全套保活白名单；把心跳从 3 秒调到 2 秒；确认服务没被一键清理。极端情况下 Android 14+ 会限制后台启动 FGS，此时会弹「点一下恢复」通知，点开即可 |
| **锁屏不显示** | 系统「锁屏通知」是否隐藏媒体卡片；通知渠道锁屏可见性 | 渠道创建时已固定 `VISIBILITY_PUBLIC`（若用户手动改过，删掉 App 重装可重建渠道）；系统设置里允许锁屏显示媒体控件 |
| **一放真实音乐岛被抢走 / 岛被别的音源顶掉** | 系统音源切换策略、音频焦点模式 | 先试「B 激进：AUDIOFOCUS_GAIN」（**警告：会压低/暂停其他 App 播放**）；若仍被抢，属系统按音源能力切换，只能改用系统本地音乐作为音源（代价：失去自定义图标与文案） |
| **通知太吵 / 一直挂在通知栏** | 渠道 importance | 渠道首次创建即为 `IMPORTANCE_LOW` + 无声音 + 无震动 + `setOnlyAlertOnce(true)`。想更彻底：`设置 → 通知 → IslandKeeper → 常驻播放（静默）→ 设为「静默」`。**不要选「关闭通知」**，`IMPORTANCE_NONE` 会让通知彻底不显示（岛主要依赖会话，可能仍在，但兜底通知也没了） |
| **开机后岛没回来** | 是否正常开机自启 | Android 12+ 普遍禁止后台启动 FGS，开机自启大概率被拒（这是系统限制，不是 bug）。App 会发一条「岛已暂停，请点一下恢复」通知，点开自动恢复；或手动打开一次 App 点开关。详见代码注释 |
| **关闭后岛仍在** | 服务是否真的停了 | 诊断页确认 `serviceRunning=false`、`isActive=false`、AudioTrack「已释放」；强制停止 App 后 SystemUI 缓存的岛也会消失 |

---

## 4. Implementation Notes (Why) / 技术实现要点

- **必须存在真实音频流**：只调 `setPlaybackState(STATE_PLAYING)` 而没有 `AudioTrack`，很容易被 ROM / AudioManager / Doze 判为「空会话」，岛随即消失。本工程用 `AudioTrack`（44100Hz / `CHANNEL_OUT_MONO` / `ENCODING_PCM_16BIT`，`USAGE_MEDIA + CONTENT_TYPE_MUSIC`，`MODE_STREAM`）循环 `write` 全 0 的 PCM，并叠加 `setVolume(0f)` 双保险。缓冲区取 1 秒，`write` 一次阻塞约 1 秒，CPU 唤醒约 1Hz，**不长期持有 PARTIAL_WAKE_LOCK**，靠 FGS + 白名单即可控制功耗。
  - 备选方案「生成 1 秒静音 WAV + `MediaPlayer.setLooping(true) + setVolume(0,0)`」也能成立，但需要打包/生成文件、走解码器、多一层生命周期，故未采用。
- **心跳**：每 2~5 秒（默认 3 秒，可在主页调）重发 `PlaybackState(STATE_PLAYING, position=elapsed)`，position 持续变化，避免 ROM 把长时间无变化的会话判为过期；每 3 个心跳顺带刷新一次通知触发岛重绘。
- **立即生效**：改文案/图标只发 `ACTION_APPLY_CONTENT`，服务重读 `KeeperPrefs` → 重建 `MediaMetadata`（`TITLE/ARTIST/ALBUM/DISPLAY_*` 字符串 + `ALBUM_ART/ART/DISPLAY_ICON` Bitmap）→ `notify` 通知 → 重推 PLAYING，不重启服务、不重建音频流。
- **媒体键 / 拔耳机**：`MediaButtonReceiver` 收到 `MEDIA_BUTTON` 或 `AUDIO_BECOMING_NOISY` **绝不真暂停**，`MediaSession.Callback.onPause/onStop` 也直接把状态推回 PLAYING，否则岛会掉。
- **音频焦点可配**：默认 **A 不抢焦点**（不 `requestAudioFocus`，静音流与用户音乐并行，完全不影响听歌看视频）；**B 激进**申请 `AUDIOFOCUS_GAIN`，仅用于某些靠焦点判定活跃音源的 ROM，UI 上有红色警告。两种模式都不会产生可听声音。
- **合规保活**：`FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK`，manifest 声明 `android:foregroundServiceType="mediaPlayback"`，`startForeground(id, n, FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)`；`START_STICKY` + `onTaskRemoved` 重启 + `BOOT_COMPLETED` 自启。服务一律从 Activity / 磁贴 / 通知点击等**用户可见交互**启动；开机自启若抛 `BackgroundServiceStartNotAllowedException`，只发通知让用户点一下，**不使用反射、隐藏 API、双进程守护、一像素 Activity、无障碍、VPN** 等灰产手段。
- **彻底关闭**：`setPlaybackState(STATE_STOPPED)` → `setPlaybackState(null)`（等价 `STATE_NONE`）→ `isActive=false` → `session.release()` → `AudioTrack.release()` → `stopForeground(STOP_FOREGROUND_REMOVE)` → `cancel(通知)`。会话失活是岛立即消失的关键。
- **Android 版本现实**：`compileSdk/targetSdk 36`（当前公开最新 SDK；Android 17 上向前兼容运行）。Android 14+ 对 mediaPlayback FGS 有 while-in-use 约束、Android 15+ 对部分 FGS 类型有 24h 运行时长上限（mediaPlayback 不在限内）、渠道 importance 用户改过后代码无法改回 —— 这些都已在代码与诊断页中体现。
- **零第三方依赖**：全部使用 AOSP 平台 API（平台 `MediaSession` 而非 `MediaSessionCompat`、平台 `Notification.MediaStyle`、平台 `View` + 极简 XML），连 AndroidX aar 都不需要，避免国产 ROM 上 compat 包行为差异，也减少编译失败概率。

---

## 5. Limitations & Risks / 边界与风险

1. **依赖 vivo 私有机制**：「原子随身听 / 音源应用管理」不是公开 SDK 能力。后续 OriginOS 版本可能收紧白名单、校验真实音频流的签名或来源、甚至只允许自家应用，届时本方案可能整体失效。
2. **「显示位置」按音源能力分配**：官方界面中部分第三方音源**没有「原子岛」这一项**。如果 IslandKeeper 拿不到原子岛位置，App 侧没有任何合法手段绕过。退路只有：
   - 只争 **控制中心 / 锁屏 / 通知中心** 的随身听卡片（本 App 的 MediaStyle 通知 + 会话在这三处依然能显示自定义文案与封面）；
   - 或改用**系统本地音乐**作为音源（代价：失去自定义图标与文案能力）；
   - 或改回用真正在播的音乐 App 的会话（与本项目的自定义目标冲突）。
3. **开机自启不可靠**：Android 12+ 后台启动 FGS 限制是硬性的，vivo 还叠加自己的后台管控，因此开机后大概率需要手动点一次通知或打开一次 App。
4. **纯个人折腾用途**：不上架应用商店、不冒充系统功能、不申请网络权限、不读取通知内容、不申请无障碍。请勿用于误导他人或商业分发。

---

## 6. Optional Enhancements / 可选增强

| 项 | 状态 |
| --- | --- |
| 快捷设置磁贴 TileService | ✅ 已实现 |
| 开机自启（带合规兜底） | ✅ 已实现 |
| 点击岛行为可配（本 App / 指定 App / 无动作，`setSessionActivity`） | ✅ 已实现 |
| 定时关闭（0 / 15 / 30 / 60 / 120 / 480 分钟） | ✅ 已实现 |
| 仅充电时常驻 | ✅ 已实现 |
| 多套文案皮肤预设 | ⚠ 部分：提供 4 套封面预设，文案皮肤（一键切换整套标题+副标题+封面）未做，可自行在 `MainActivity` 的「保存」逻辑外加一组预设按钮 |
| 音频焦点 A/B、心跳周期可调 | ✅ 已实现 |

---

## 7. Build & Signing / 编译与签名

```bash
# 环境：JDK 17 + Gradle 8.13 + Android SDK Platform 36 + Build-Tools 36.1.0
# 工具链：AGP 8.13.0 / Kotlin 2.4.10 / Compose compiler 2.4.10 / AndroidX Compose 1.11.0
# 首次构建会从 Maven Central 拉取 io.github.kyant0:backdrop-android:2.0.0 与 shapes-android:1.2.0
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleRelease          # 产出 app/build/outputs/apk/release/app-release-unsigned.apk
# 或 ./gradlew assembleDebug       # 产出带 debug 签名的 app-debug.apk
```

交付的 `IslandKeeper-v1.1.apk` 是 `assembleRelease` 产物经 `zipalign` + 自建 keystore（`apksigner`，RSA 2048 / 有效期 10000 天）正式签名后的包，可直接 `adb install` 安装（与 v1.0 同一 keystore，可覆盖升级）。若你要自行重签，请先 `zipalign -p -f 4` 再用 `apksigner sign`；**请勿直接使用 unsigned 包安装**。

> 注意：release 构建刻意不配置 signingConfig，因此 `assembleRelease` 输出的是 `app-release-unsigned.apk`；这是为了让交付脚本统一用自建 keystore 签名，而不是把私钥硬编码进 `build.gradle.kts`。

**签名说明**：交付 APK 使用自建 keystore 签名（RSA 2048 / 有效期 10000 天，alias `islandkeeper`）。keystore 文件**不随源码公开**（已加入 `.gitignore`）；自行重签请参考 `sign.sh`，密码通过环境变量 `IK_KS_PASS` 提供，**不要明文写进脚本或提交历史**。以后改代码重新打包时**必须用同一个 keystore 签名**，否则无法覆盖安装（Android 要求签名一致）。APK 已启用 v3 签名（`minSdk 31` 完全支持）。
