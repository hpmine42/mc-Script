# Roadmap

1. Run Java 25 build and automated tests; fix any 26.3 API incompatibilities and add client integration tests.
2. Verify key timing, disconnect, screen pause and multiplayer server behavior in-game; isolate synthetic from physical input.
3. Add server-confirmed interaction outcomes, item-in-air actions and safer physical/synthetic input arbitration. Investigate animal direction only through supported in-game mechanics or an explicitly installed server component.
4. Add richer scene selection and playback controls, better error reporting and frame-interpolated camera rendering.
5. Add path planning and optional progress/stuck detection without bypassing normal game physics.
