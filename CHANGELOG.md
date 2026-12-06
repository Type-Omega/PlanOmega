# Changelog

## 0.1.0 - 2026-12-06

### Added
- **Visual Production Board**: Infinite pan-and-zoom node canvas with dot grid, recipe cards, product/ingredient drawers, orthogonal wire routing, auto-arrange, and fit-to-view.
- **Embedded LP Solver (`ojAlgo`)**: Solves exact item, fluid, and EU/t rates, machine counts, bottlenecks, and external net balances across cyclic production chains.
- **GTCEu Modern 7.5.3 Mechanics**:
  - Voltage tiers `ULV`–`MAX` (`GTValues.VN` / `GTValues.V`), amperage budgets, standard (`2x` speed / `4x` EU/t) and perfect (`4x` speed / `4x` EU/t) overclocks, ULV 1-step OC reduction, and 1-tick floor (`OverclockingLogic`).
  - Electric Blast Furnace heating coil tiers (`Cupronickel` 1800K through `Tritanium` 10800K) with 5% EU/t discount per 900K excess heat and 1 perfect OC per 1800K excess heat (`CoilBlock.CoilType`, `OverclockingLogic`).
  - Parallel hatch support (`ParallelHatchPartMachine`: `4^(tier - EV)`), plus `CleanroomCondition` and `ResearchCondition` extraction.
- **GTNA Runtime Integration (Optional)**: Reads `LargeSteamSpecs` at runtime when GTNA is installed.
- **GTCEu Power & Fuel Planner**: Runtime-driven generator cards (Singleblock Steam/Gas/Combustion, Large/Extreme Combustion Engines, Large Bronze/Steel/Titanium/Tungstensteel Boilers, Large Steam/Gas/Plasma Turbines) reading GTCEu fuel recipe types directly from the live `RecipeManager`.
- **EMI & JEI Integration (Optional)**: `+` button on EMI/JEI recipe screens and configurable hotkey to send recipes directly to the planner.
- **Factory Hologram Overlay**: Pin active plan targets and render 3D hologram overlays in-world.
- **Persistence & Localization**: Versioned local plan saves (`planomega/plans.json`, `formatVersion = 2`) and full localization in `en_us`, `pt_br`, and `zh_cn`.
