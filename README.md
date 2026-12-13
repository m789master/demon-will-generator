# Demon Will Generator GTNH 1.7.10 移植工程

将 CTNH-Mana 的恶魔意志发电机（觉恋贴贴发电机）完整移植到 GTNH 1.7.10，内置 33×54×33 原版完整结构与 T2 强化血之符文。

## 快速构建步骤

1. 使用 **Java 17 或 Java 21** 导入本工程（GTNHGradle 约定使用现代 JDK 运行 Gradle 并交叉编译为 Java 8 字节码）。
2. 打开 `dependencies.gradle`，将 `GT5-Unofficial`、`BloodMagic`、`Botania`、`Applied-Energistics-2-Unofficial` 的版本号对齐为你本地 GTNH 整合包所用的版本（可在 `https://nexus.gtnewhorizons.com/` 查看）。
3. 执行构建命令：
   ```bash
   ./gradlew build
   ```
   （若本包未附带 `gradle/wrapper`，可直接用本地 Gradle 8.x 执行 `gradle wrapper` 或直接 `gradle build`。）
4. 将 `build/libs/` 下生成的非 `-dev` jar 放入 GTNH 客户端/服务端的 `mods/` 目录即可。

## 配置文件说明（`config/demonwillgen.cfg`）

首次启动后会自动生成配置文件，支持热改以下核心参数：
- `controllerMetaTileEntityId`：GT 机器控制器 ID（默认 `29999`，与其他附属冲突时修改）
- `fixedDifference`：锁定意志浓度差（默认 `500.0`）
- `fixedDiversity`：锁定多样性系数（默认 `1.0`，按原版说明理论上限可改 `1.44`）
- `augmentedMultiplier`：每级超容符文叠乘倍率（默认 `1.2`，强化符文单块计 2 级即 `1.44×`）
- `enableCraftingTableFallback`：是否保留强化符文工作台兜底配方（默认 `true`）
