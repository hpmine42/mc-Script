# Actions

All fields shown are required; additional fields are rejected. `ticks` is an integer from 1 to 1,200. Steps execute sequentially; arrays of actions execute concurrently only if resources do not conflict.

| Type | Fields | Resource | Behavior |
| --- | --- | --- | --- |
| `wait` | `type`, `ticks` | none | Waits the specified ticks. |
| `move` | `type`, `ticks`, `direction` | MOVEMENT | Holds one of `forward`, `back`, `left`, `right`, `jump`, `sneak`, `sprint_forward`. Sprint depends on normal game rules. |
| `look` | `type`, `ticks`, `yaw`, `pitch` | CAMERA | Smoothstep to absolute yaw (-360..360) and pitch (-90..90), shortest yaw arc. |
| `look_relative` | `type`, `ticks`, `yaw`, `pitch` | CAMERA | Smoothstep relative to the view at action start. Yaw delta -360..360 uses the shortest arc (360 produces no turn); pitch delta -90..90 is clamped to the game's -90..90 range. |
| `caption` | `type`, `ticks`, `text` | OVERLAY | Displays client-local plain text (1–160 characters, no control characters) near the bottom of the HUD; no chat, sound or remote display. Hidden with the HUD. |
| `hotbar` | `type`, `slot` | INVENTORY, MAIN_HAND | Selects hotbar slot 1–9. Does not move or create items. Selection stays after playback. |
| `mine_block` | `type`, `ticks` | MOVEMENT, CAMERA, INVENTORY, MAIN_HAND | Mines the targeted block through the game-mode API, with a tick budget. Fails on timeout or if the crosshair leaves the original block; aborts mining on pause or stop. The client observing air is not a server confirmation. |
| `place_block` | `type`, `hand` | MOVEMENT, CAMERA, INVENTORY, chosen hand | Requires a block item in `main` or `off` hand, then uses it on the targeted block once. A block's own interaction may take precedence. |
| `use_entity` | `type`, `hand` | MOVEMENT, CAMERA, INVENTORY, chosen hand | Uses `main` or `off` hand on the entity under the crosshair once (e.g. feed or mount an animal when vanilla allows it). Does not command or directly move animals. |
| `use_block` | `type`, `hand` | MOVEMENT, CAMERA, INVENTORY, chosen hand | Once, uses `main` or `off` hand on the block currently targeted by the normal crosshair, through the client game-mode interaction API. Fails if no block is targeted or the client rejects the interaction. World/server rules still apply; a client-accepted request is not proof the server performed it. |

`use_block` may open containers, place the held block, or activate a block. Review scripts and test in a safe world; it does not support entity targeting or hold-to-use. An opened screen pauses playback until closed and explicitly resumed. Movement, camera, and inventory are reserved during the interaction to prevent simultaneously changing its target or item. The server may reject any interaction, even if the client initially accepts it. `mine_block` keeps the player stationary and targets one block; `ticks` is a maximum attempt duration, not a guaranteed break time. A pause aborts mining and resume starts it again at the same target. No item-in-air action is implemented.

Actions with conflicting resources in the same parallel group fail validation. An action lasts at least one tick; instantaneous actions have an implicit one-tick duration. See `examples/cinematic.mcs`.
