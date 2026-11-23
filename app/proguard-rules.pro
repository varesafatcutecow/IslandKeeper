# 本工程未开启代码混淆（isMinifyEnabled=false），保留占位文件供后续自行开启 R8 使用。
# 若开启混淆，请保留 BroadcastReceiver / Service / TileService 的类名（它们由 Manifest 反射实例化）。
-keep class cn.islandkeeper.IslandService { *; }
-keep class cn.islandkeeper.MediaButtonReceiver { *; }
-keep class cn.islandkeeper.ActionReceiver { *; }
-keep class cn.islandkeeper.BootReceiver { *; }
-keep class cn.islandkeeper.KeeperTileService { *; }
