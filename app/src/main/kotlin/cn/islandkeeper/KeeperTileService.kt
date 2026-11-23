package cn.islandkeeper

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** 可选增强：快捷设置磁贴，一键开关常驻。点击事件属于用户可见交互，合规。 */
class KeeperTileService : TileService() {

    override fun onStartListening() {
        updateTile()
    }

    override fun onClick() {
        val prefs = KeeperPrefs(this)
        if (KeeperState.serviceRunning) {
            IslandService.requestStop(this)
            prefs.serviceEnabled = false
        } else {
            prefs.serviceEnabled = true
            try {
                IslandService.startFromUi(this)
            } catch (e: Throwable) {
                // 部分 Android 14+ 机型连磁贴点击也判定为后台启动，走通知兜底
                KeeperState.lastError = "磁贴启动被拒: ${e.javaClass.simpleName}"
                IslandService.postRestoreNotification(this)
            }
        }
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        tile.state = if (KeeperState.serviceRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        tile.updateTile()
    }
}
