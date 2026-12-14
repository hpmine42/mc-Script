# Actions

All fields shown are required; additional fields are rejected. `ticks` is an integer from 1 to 1,200.

| Type | Fields | Resource | Behavior |
| --- | --- | --- | --- |
| `wait` | `type`, `ticks` | none | Waits the specified ticks. |
| `move` | `type`, `ticks`, `direction` | MOVEMENT | Holds one of `forward`, `back`, `left`, `right`, `jump`, `sneak` through the regular key mapping. |
| `look` | `type`, `ticks`, `yaw`, `pitch` | CAMERA | Smoothstep interpolation from current view, shortest yaw arc. Yaw is -360..360; pitch is -90..90. |

No interaction or inventory action is implemented. Resource names MAIN_HAND, OFF_HAND, INVENTORY are reserved in the engine's model, but no action currently acquires them. Actions with conflicting resources in the same parallel group fail validation, rather than silently overriding each other.
