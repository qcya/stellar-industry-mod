# 星海工业模组

星海工业的 NeoForge 核心模组，模组 ID 为 `fractalblock`。适用于 Minecraft 1.21.1。

[安装器和更新发布](https://github.com/qcya/stellar-industry-releases)在发行仓库提供。

## 构建

使用 JDK 21。仓库包含 Gradle Wrapper，首次使用会从 Gradle 下载固定版本的发行包并校验 SHA-256。

从相应项目获取下列 NeoForge 版依赖，把 JAR 放入 `dev-mods`。可以通过 `-PdevMods=/path/to/mods` 指定其他目录。

| 依赖 | JAR 文件 |
| --- | --- |
| [Create](https://modrinth.com/mod/create) | `create-1.21.1-6.0.10.jar` |
| [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) | `voicechat-neoforge-1.21.1-2.6.22.jar` |
| [Jade](https://modrinth.com/mod/jade) | `Jade-1.21.1-NeoForge-15.10.6.jar` |
| [Mekanism](https://modrinth.com/mod/mekanism) | `Mekanism-1.21.1-10.7.19.85.jar` |
| [Immersive Portals CE](https://www.curseforge.com/minecraft/mc-mods/immersive-portals-ce/files/all) | `immersive_portals-6.1.3.1.jar` |
| [Sophisticated Core](https://www.curseforge.com/minecraft/mc-mods/sophisticated-core) | `sophisticatedcore-1.21.1-1.5.32.2464.jar` |
| [Sophisticated Backpacks](https://www.curseforge.com/minecraft/mc-mods/sophisticated-backpacks) | `sophisticatedbackpacks-1.21.1-3.26.21.2249.jar` |
| [Explorer's Compass](https://modrinth.com/mod/explorers-compass) | `ExplorersCompass-1.21.1-3.4.0-neoforge.jar` |
| [Iris](https://modrinth.com/mod/iris) | `iris-neoforge-1.8.14-beta.1+mc1.21.1.jar` |

核心模组还调用独立开发的 Liminal Threshold。将兼容的阈限构建放在 `dev-mods/stellar_threshold-0.1.0.jar`，或通过 `-PthresholdJar=/path/to/companion.jar` 指定。该构建须提供 `cn.stellarindustry.threshold.LiminalThreshold`。

Windows

```powershell
.\gradlew.bat build
```

Linux 或 macOS

```sh
./gradlew build
```

产物在 `build/libs/`。这是核心模组的开发构建，运行时需有与之配套的阈限模块和整合包依赖。此仓库目前提供核心源码。阈限模块由整合包单独构建，需自行提供。

开发者可用 `-PneoForgeClasspath=/path/to/classpath.txt` 复用已有的 Minecraft 1.21.1 与 NeoForge 开发类路径。该文件使用 UTF-8，每行放一个已映射的 Minecraft、NeoForge、MixinExtras 或其他所需的库 JAR 的路径。

源码导出修复了两个由反编译引起的编译错误，分别是创造模式滚动条 Mixin 的目标类型转换和水槽流体能力注册的泛型类型。

## 许可

星海工业原创代码使用 [MIT](LICENSE)。衍生代码、美术和音效遵守各自的上游许可，详见 [第三方署名](THIRD-PARTY.md)。
