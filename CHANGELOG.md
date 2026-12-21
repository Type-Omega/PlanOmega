# Changelog

## Unreleased

- When the planner cannot read the local save, autosave stays off and the original is preserved, even if the recovery backup fails. Close the client, keep a copy of the original file, then restore a known-good `planomega/plans.json` before editing again. If only one slot is unreadable, the healthy slots remain usable; the original is backed up before replacement is allowed. An explicitly empty list of plans is still valid.

## 0.1.4 - 2026-12-09

### Changed
- Cards follow the GTNH Planner look: inline controls, a diagnostic bar at the foot and tooltips on ports.
- Overview rail, top bar with Plans and Share windows, canvas strips and a minimap in the GTNH Planner style.

### Added
- A resource grid on the right and a recipe browser with Takes/Makes tabs.

## 0.1.3 - 2026-12-09

### Added
- Plans can be deleted, renamed and duplicated; every change is saved at once.
- A recipe picker inside the board; cards can be wired, and their machine count, pin and amperage edited from an action menu.

### Fixed
- Recipes sent from EMI or JEI are queued correctly again.
- Card rates include parallel throughput, and generated EU/t is shown apart from consumed EU/t; the overview rail no longer draws past its edge.
- Changing a card's machine can be undone safely.
- Plans are saved atomically, power nodes come back after a reload, and v1 plans are migrated.
- Factory holograms follow edits to the active plan, keep their slots after saving, and use parallel rates.

## 0.1.2 - 2026-12-06

### Fixed
- A recipe sent from EMI or JEI lands to the right of the plan, level with its top card, instead of on top of the first cards of a saved plan.

### Notes
- EMI only draws the **+** button on recipe pages when its `show-recipe-decorators` option is on (EMI turns it off outside a development environment); the Type Omega pack turns it on.

## 0.1.1 - 2026-12-06

### Fixed
- **GTNA large steam machines** work again with GTNA 0.6.5: the spec reader now uses the per-casing-tier specs (bronze and steel) and skips the non-spec constants, which before hid every steam option.
- The Large Steam Alloy Smelter no longer takes the Furnace's numbers: recipe types map to steam specs by exact name.
- A machine that cannot run its recipe (the card's stall: tier too high, coil too cold) is held at zero machines: the plan no longer counts its EU/t or relies on its outputs.
- Card and machine-menu words (power, parallel, pinned, the count rule and its notes, singleblock, multiblock, steam levels, on/off) are translated in pt_br and zh_cn.
- Solving a plan no longer fills the log with event bus errors about ojAlgo classes (solver threads use the mod's class loader).

### Changed
- The machine menu offers the bronze and the steel level of each GTNA large steam machine, with its parallel, time and EU/t factor, its recipe tier cap (a recipe above it stalls with `TIER`) and the steam overclock 0-4 (time / 2^n, EU/t x 4^n).
- Built against GTNA 0.6.5; still reads the older spec shape.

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
