# MCS format v1

A `.mcs` file is UTF-8 JSON. Root fields: required `version` (integer `1`), `name` (nonblank string, maximum 80 characters), `steps` (nonempty array), and optional `stop_on_error` (boolean, default true). Unknown fields, duplicate keys, invalid types and unsupported actions are rejected. A step is one action object or a nonempty array of up to 16 actions to run concurrently. Steps execute sequentially; a group ends after all its actions end. Conflicting resources in a group are rejected during validation.

Limits: 256 KiB per file, JSON nesting depth 8, 512 actions, 512 elements per array, and 12,000 ticks of summed maximum group duration. Action durations are 1–1,200 ticks. Playback is client-tick driven; paused time does not advance. Group completion and transition add scheduling ticks beyond action durations. With `stop_on_error: false`, execution continues after an action error but ends in FAILED rather than reporting success. Scenes are read only from `mcscript/`, with names matching `[A-Za-z0-9_-]{1,80}.mcs`; final-component symlinks are rejected. Do not grant untrusted users write access to this directory.

Example: see `examples/walk-and-look.mcs`. See [actions](ACTIONS.md) for the exact action fields.
