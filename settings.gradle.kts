// IslandKeeper / 单 module 工程
// 说明：仓库优先级放在 settings 中统一管理，避免各 module 各自声明仓库造成解析冲突；
// 同时保留镜像源以加速国内网络环境下的 AGP / Kotlin 插件下载。
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "IslandKeeper"
include(":app")
