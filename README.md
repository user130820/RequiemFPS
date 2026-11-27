# RequiemFPS Advanced 2.0.0

Client-side optimization project for Minecraft Java 1.16.5 + Fabric. It is designed not to replace Sodium, Lithium, FerriteCore, Indium, or other established optimization mods.

## Features
- Cached occlusion culling for non-player entities hidden behind opaque full-cube blocks.
- Cached culling for block entities only when their renderer does not render outside normal bounds.
- Optional distance caps for non-player entities and ordinary block entities.
- Player entities are exempt from culling and distance caps.
- Configurable check budget and refresh intervals.

## Build
See `BUILD_ON_GITHUB.md` for the simplest route: upload the project to GitHub and run the included Actions workflow. The resulting JAR is uploaded as a workflow artifact.

## Configuration
After first launch, edit `config/requiemfps.properties`:
- `entityOcclusion=true`
- `blockEntityOcclusion=true`
- `maxEntityDistance=72` (0 disables)
- `maxBlockEntityDistance=48` (0 disables)
- `minOcclusionDistance=6`
- `checksPerTick=6`
- `visibleRefreshTicks=12`
- `hiddenRefreshTicks=2`

## Important limitations
This is not guaranteed to add 30 FPS. It is most likely to help when many entities or block entities are being drawn but are hidden or far away. It will not substantially help a scene limited by chunk geometry, shaders, GPU fill rate, or server/network latency. This project has not yet been compiled and launch-tested in FoldCraft. Test only in a duplicate profile, and remove the JAR if the game crashes or objects disappear incorrectly.
