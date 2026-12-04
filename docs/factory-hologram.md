# Factory Hologram

The **Factory Hologram** overlays your active PlanOmega production plan directly onto GTCEu Modern machines in the 3D world—100% client-side, with no server mod or extra network packets required.

## How to Use

1. **Create or open a plan** in PlanOmega (`F8` by default).
2. **Look at a GTCEu machine** in the world and press **`Shift + H`** (rebindable in Controls → *Plan Omega*).
3. **Pick a matching plan node** from the popup list. PlanOmega filters nodes whose recipe type matches the machine you are looking at.
   - To remove a pin, look at the pinned machine, press `Shift + H`, and click **Unpin Machine**.
4. **Read the floating label** above the machine:
   - **Header:** Planned machine count (`Nx`) and recipe title.
   - **Status & Rate:** Live crafts/s vs. planned crafts/s (or `rate not synced` when the machine has not synced a recipe/duration to the client).
   - **Color coding:**
     - **Green:** Machine is actively running the planned recipe.
     - **Amber:** Machine is idle, waiting, suspended, or rate is not synced.
     - **Red:** Machine is running a different recipe than planned.
   - **I/O Summary & Icons:** Planned input/output rates (`items/s` or `mB/s`) and output item icons.
5. **Follow flow links:** When one pinned machine's output feeds another pinned machine's input in the plan, an animated dashed line connects their labels in the direction of flow.

## Controls & Configuration

| Action | Default Key | Config / Notes |
| --- | --- | --- |
| Pin / Unpin Machine | `Shift + H` | Rebindable in *Plan Omega* key category |
| Toggle All Labels | `L` | Hides/shows all hologram labels and links |
| Toggle Flow Links | `Shift + L` | Hides/shows only the connecting flow lines |

Client configuration is stored in `config/planomega-client.toml` under `[factoryHologram]`:
- `maxRange` (default `48.0`, range `8.0–256.0`): maximum render distance in blocks.
- `labelScale` (default `1.0`, range `0.25–4.0`): billboard label scale multiplier.
- `fadeStartFraction` (default `0.75`, range `0.1–1.0`): fraction of `maxRange` where labels start fading out.

Pins are saved per world/server on the client under `planomega/holograms/<world-key>.json`.
