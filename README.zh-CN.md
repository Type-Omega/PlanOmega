<div align="center">
  <img src="assets/logo/plan_omega_logo_4x.png" alt="Plan Omega Logo" width="420" />

  # Plan Omega

  [English](README.md) · [Português](README.pt-BR.md) · **中文**

  **适用于 Minecraft 1.20.1（Forge）与 GTCEu Modern 的客户端可视化产线规划器、LP 产线平衡器与功耗计算器。**

  [![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A?style=flat-square)](https://www.minecraft.net/)
  [![Forge](https://img.shields.io/badge/Forge-47.4+-1E2D3D?style=flat-square)](https://files.minecraftforge.net/)
  [![Java](https://img.shields.io/badge/Java-17-ED8B00?style=flat-square)](https://adoptium.net/)
  [![License: MIT](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE)
  [![Release](https://img.shields.io/github/v/release/Type-Omega/PlanOmega?include_prereleases&style=flat-square)](https://github.com/Type-Omega/PlanOmega/releases)

</div>

---

## 概述

**Plan Omega**（`planomega`）是一款适用于 Minecraft 1.20.1 Forge 与 **GregTech Community Edition Modern（GTCEu Modern 7.5.3）** 的**纯客户端**工厂规划与线性规划（LP）平衡模组。

在无限平移与缩放的节点画布上搭建多步骤生产链，借助内置的 **ojAlgo 线性规划（LP）** 求解器精确计算机器数量、物品/流体速率与净 EU/t，并配置 GTCEu 电压等级、安培数、加热线圈与并行仓。

---

## 截图

| 电力高炉炼钢产线（MV，白铜 1800K） | 超频至 HV（4x EU/t，2x 速度） |
|---|---|
| ![EBF Steel MV](docs/screenshots/ebf_steel_mv.png) | ![EBF Steel HV](docs/screenshots/ebf_steel_hv.png) |

| GTCEu 发电与发电机选择器 | EMI 配方集成（`+` 按钮） |
|---|---|
| ![Power Picker](docs/screenshots/power_picker.png) | ![EMI Steel](docs/screenshots/emi_steel.png) |

---

## 核心特性

- **可视化节点画布**：支持平移缩放的画板、多标签页规划、产物/原料抽屉、正交连线、`Arrange` 自动排列与 `Fit` 适配视图。
- **ojAlgo LP 求解器**：精确计算吞吐量（`items/s`、`L/s`、`EU/t`）、小数或锁定机器数量，以及总览净值。
- **GTCEu Modern 7.5.3 精确模拟**：
  - 电压等级 `ULV`–`MAX`（`GTValues.VN` / `GTValues.V`）、安培预算、普通超频与无损超频、ULV 单次超频规则及 1 tick 下限。
  - 电力高炉加热线圈（`Cupronickel` 1800K → `Tritanium` 10800K），每高出 900K 提供 5% EU/t 减免，每高出 1800K 提供 1 次无损超频。
  - 并行仓（`4x`、`16x`、`64x`、`256x`），以及超净间与研究条件检测。
- **GTCEu 燃料与发电视图**：单方块发电机、大型/极限内燃机、大型锅炉与大型蒸汽/燃气/等离子涡轮机，直接读取整合包实时 GTCEu 燃料配方。
- **EMI 与 JEI 支持**：点击配方界面的 `+` 按钮，或在悬停物品/流体/配方时按下添加配方快捷键。
- **本地存档与多语言**：自动保存至 `planomega/plans.json`，支持 `en_us`、`pt_br` 与 `zh_cn`。

---

## 依赖

- **必需**：
  - Minecraft `1.20.1`
  - Forge `47.4+`
  - **GTCEu Modern**（`gtceu` `7.5.3+`）
- **可选**：
  - **EMI**（`1.1.0+`）和/或 **JEI**（`15.0+`），用于配方查询与 `+` 按钮
  - **GTNA**（`0.5.3+`），用于在运行时获取大型蒸汽多方块结构参数
  - **Applied Energistics 2**（`15.x`）

*Plan Omega 为纯客户端模组（`displayTest = "IGNORE_ALL_VERSION"`）。加入未安装该模组的服务器时可安全保留在客户端中，在专用服务器上会自动跳过初始化。*

---

## 操作与命令

| 操作 | 默认按键 / 命令 |
|---|---|
| 打开 Plan Omega 面板 | `P`（或 `/planomega open`） |
| 添加悬停的 EMI/JEI 配方 | `Alt+P`（可在按键设置中修改） |
| 撤销 / 重做 | `Ctrl+Z` / `Ctrl+Y` |
| 删除选中项 | `Delete` / `Backspace` |
| 平移 / 缩放 | 中键拖动（或拖动画布）/ 鼠标滚轮 |

---

## 构建

```bash
./gradlew build
```

构建产物 JAR 位于 `build/libs/planomega-0.1.0.jar`。

---

## 致谢

移植自 **[GTNH Planner](https://github.com/jackwrichards/gtnh-planner-mod)**（MIT 许可证，参见 [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)），并针对 Minecraft 1.20.1 Forge 与 GTCEu Modern 进行了适配。
