<div align="center">
  <img src="assets/logo/plan_omega_logo_4x.png" alt="Plan Omega Logo" width="420" />

  # Plan Omega

  **English** · [Português](README.pt-BR.md) · [中文](README.zh-CN.md)

  **Client-side visual production planner, LP production balancer, and power calculator for Minecraft 1.20.1 (Forge) & GTCEu Modern.**

  [![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A?style=flat-square)](https://www.minecraft.net/)
  [![Forge](https://img.shields.io/badge/Forge-47.4+-1E2D3D?style=flat-square)](https://files.minecraftforge.net/)
  [![Java](https://img.shields.io/badge/Java-17-ED8B00?style=flat-square)](https://adoptium.net/)
  [![License: MIT](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE)
  [![Release](https://img.shields.io/github/v/release/Type-Omega/PlanOmega?include_prereleases&style=flat-square)](https://github.com/Type-Omega/PlanOmega/releases)

</div>

---

## Overview

**Plan Omega** (`planomega`) is a **client-only** factory planning and LP balancing mod for **GregTech Community Edition Modern (GTCEu Modern 7.5.3)** on Minecraft 1.20.1 Forge.

Build multi-step production chains on an infinite pan-and-zoom node canvas, let the embedded **ojAlgo Linear Programming (LP)** solver compute exact machine counts, item/fluid rates, and net EU/t, and configure GTCEu voltage tiers, amperages, heating coils, and parallel hatches.

---

## Screenshots

| EBF Steel Chain (MV, Cupronickel 1800K) | Overclocked to HV (4x EU/t, 2x Speed) |
|---|---|
| ![EBF Steel MV](docs/screenshots/ebf_steel_mv.png) | ![EBF Steel HV](docs/screenshots/ebf_steel_hv.png) |

| GTCEu Power & Generator Picker | EMI Recipe Integration (`+` Button) |
|---|---|
| ![Power Picker](docs/screenshots/power_picker.png) | ![EMI Steel](docs/screenshots/emi_steel.png) |

---

## Key Features

- **Visual Node Canvas**: Pan-and-zoom board, multi-tab plans, product/ingredient drawers, orthogonal wire routing, `Arrange`, and `Fit` view.
- **ojAlgo LP Solver**: Computes exact throughput (`items/s`, `L/s`, `EU/t`), fractional or pinned machine counts, and net overview totals.
- **GTCEu Modern 7.5.3 Accuracy**:
  - Voltage tiers `ULV`–`MAX` (`GTValues.VN` / `GTValues.V`), amperage budgets, standard & perfect overclocks, ULV 1-OC rule, and 1-tick floor.
  - EBF heating coils (`Cupronickel` 1800K → `Tritanium` 10800K) with 5% EU/t discount per 900K excess heat and 1 perfect OC per 1800K excess heat.
  - Parallel hatches (`4x`, `16x`, `64x`, `256x`), Cleanroom and Research condition detection.
- **GTCEu Fuel & Power View**: Singleblock generators, Large/Extreme Combustion Engines, Large Boilers, and Large Steam/Gas/Plasma Turbines powered directly by your pack's live GTCEu fuel recipes.
- **EMI & JEI Support**: Click `+` on recipe views or press the add-recipe keybind while hovering an item/fluid/recipe.
- **Local Saves & Localization**: Auto-saves to `planomega/plans.json` and supports `en_us`, `pt_br`, and `zh_cn`.

---

## Dependencies

- **Required**:
  - Minecraft `1.20.1`
  - Forge `47.4+`
  - **GTCEu Modern** (`gtceu` `7.5.3+`)
- **Optional**:
  - **EMI** (`1.1.0+`) and/or **JEI** (`15.0+`) for recipe lookup & `+` button
  - **GTNA** (`0.5.3+`) for Large Steam multiblock specs at runtime
  - **Applied Energistics 2** (`15.x`)

*Plan Omega is client-side only (`displayTest = "IGNORE_ALL_VERSION"`). It can be safely left installed when joining servers without the mod, and will skip initialization on dedicated servers.*

---

## Controls & Commands

| Action | Default Key / Command |
|---|---|
| Open Plan Omega Board | `P` (or `/planomega open`) |
| Add Hovered EMI/JEI Recipe | `Alt+P` (configurable in Controls) |
| Undo / Redo | `Ctrl+Z` / `Ctrl+Y` |
| Delete Selected | `Delete` / `Backspace` |
| Pan / Zoom | Middle-Click Drag (or Canvas Drag) / Mouse Wheel |

---

## Building

```bash
./gradlew build
```

The mod JAR is output to `build/libs/planomega-0.1.0.jar`.

---

## Credits

Ported from **[GTNH Planner](https://github.com/jackwrichards/gtnh-planner-mod)** (MIT License, see [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)), adapted for Minecraft 1.20.1 Forge and GTCEu Modern.
