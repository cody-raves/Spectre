# Spectre 1.21.11 port — work log

Started 2026-12-11. Target: Minecraft **1.21.11** + Fabric Loader 0.20.1 + Fabric API
0.141.7. The 26.2 project stays untouched and buildable.

## Rule for this port

The user's rule: **the menu must stay the same.** The port keeps the custom Spectre
title screen, Join Server overlay, loading screen, custom font, containers, HUD, the
Right Shift workspace, and the SpectreZero module. The port changes the game API
calls underneath them, not the design.

## Area 1 — build setup: done

New project: `Spectre-1.21.11/` (629 sources, copied from 26.2).

| Item | 26.2 | 1.21.11 |
| --- | --- | --- |
| Gradle plugin | `net.fabricmc.fabric-loom` 1.17.21 | `fabric-loom` 1.14.10 |
| Mappings | none (game is not obfuscated) | `loom.officialMojangMappings()` |
| Java | 25 | 21 |
| Loader | 0.19.3 | 0.20.1 |
| Fabric API | 0.155.2+26.2 | 0.141.7+1.21.11 |
| mcef-modern | `0.3.3+mc26.2...` | `0.3.3+mc1.21.11...` |
| Access widener | `official` | `named` |
| Mixin level | `JAVA_25` | `JAVA_21` |

Both access widener entries still match 1.21.11 (`Minecraft.missTime`,
`RenderType.create(String, RenderSetup)`).

Verified: the project configures, remaps Minecraft, and reaches the Java compiler.

## Area 2 — safe API renames: first batch applied

Applied to `Spectre-1.21.11` only. 67 files changed.

| 26.2 | 1.21.11 | Calls fixed |
| --- | --- | --- |
| `mc.gui.screen()` | `mc.screen` (field) | 208 |
| `ChunkPos.pack(x, z)` | `ChunkPos.asLong(x, z)` | 142 |
| `chunkPosition().pack()` | `chunkPosition().toLong()` | 18 |
| `EntityTypes` | `EntityType` | 30 |
| `ContainerInput` | `ClickType` | 42 |

Result: compile errors fall from **1552 to 1148**.

**Warning for the next step:** do not replace `.x()` / `.y()` / `.z()` globally. The
project defines its own `Vec3` and `Pos` records (for example in `Tralalero.java` and
`BuildJobStore.java`) that use accessor methods. A blanket change added 156 new
errors. Replace position accessors only where the value is
`net.minecraft.world.phys.Vec3` / `Vec2`, file by file.

## Area 3 — game logic / modules: done

Goal of this pass: **zero errors in `module/impl`**. Result: 550 -> **0**.
Total project errors: 1148 -> **224**.

What changed (project `Spectre-1.21.11` only):

| 26.2 | 1.21.11 |
| --- | --- |
| `.gui.hud.isHidden()` | `.options.hideGui` |
| `.gui.hud.getChat()` / `.setTitle` / `.setTimes` | `.gui.getChat()` / `.setTitle` / `.setTimes` |
| `.gui.overlay()` | `.getOverlay()` |
| `.gui.toastManager()` | `.getToastManager()` |
| `gameRenderer.mainRenderTarget()` | `getMainRenderTarget()` |
| `handleClickType(...)` | `handleInventoryMouseClick(...)` |
| `ServerboundAttackPacket` | `ServerboundInteractPacket` |
| `gui.setScreen(x)` | `mc.setScreen(x)` |
| `ChunkPos.pack()` / `pos.pack()` | `toLong()` |
| `gameRenderer.gameRenderState().levelRenderState` | `gameRenderer.getLevelRenderState()` |
| `renderer.state.level.*` | `renderer.state.*` |
| `GpuFormat` | `textures.TextureFormat` (`RGBA8`, `DEPTH32`) |
| `BindGroupLayout` / `ColorTargetState` | `withSampler` / `withUniform` / `withBlend` |
| `ProjectionMatrixBuffer` | `PerspectiveProjectionMatrixBuffer` |
| vertex binding + `PrimitiveTopology` | `withVertexFormat(formats, VertexFormat.Mode.X)` |
| `RenderPass.createRenderPass(..., Optional.empty())` | `OptionalInt.empty()` |
| `draw(0, 3, 0, 1)` / `drawIndexed(..., 5 args)` | `draw(0, 3)` / `drawIndexed(..., 4 args)` |
| `TextureTarget(label, w, h, bool, format)` | `TextureTarget(label, w, h, bool)` |
| `clearColorTexture(tex, Vector4f)` | `clearColorTexture(tex, int)` |
| `writeToTexture(tex, img, mip, x, y, w, h)` | 10-arg `writeToTexture` |
| `GpuBufferSlice.map(...)` | `encoder.mapBuffer(slice, ...)` |
| `GuiGraphicsExtractor` | `GuiGraphics` (`text` -> `drawString`, `item` -> `renderItem`) |
| `ItemFeatureRenderer.ENCHANTED_GLINT_*` | `Identifier.withDefaultNamespace("textures/misc/enchanted_glint_*_*.png")` |
| `CardinalLighting` | `DimensionType.CardinalLightType` |
| `levelExtractor.allChanged()` | `levelRenderer.allChanged()` |
| `sectionOcclusionGraph()` | `getSectionOcclusionGraph()` |
| `Screens.getWidgets(...)` | `Screens.getButtons(...)` (screen-api 3.1.7) |
| `resource.v1.ResourceLoader` | `ResourceManagerHelper` + `SimpleSynchronousResourceReloadListener` |

`FeatureRenderDispatcher` has a new constructor and `renderAllFeatures()` in 1.21.11
(no `prepareFrame` / `executeOutline`). `SkyMesh` now gets the sky target through a
new `AccessorLevelRenderer.spectre$skyRenderer()`.

Warning repeated: do not replace `.x()` / `.y()` / `.z()` globally. `tools/fixsym.py`
fixes only the exact compiler error lines; `tools/fixfield.py` repairs the earlier
broken accessor rewrite against the 26.2 source.

## Area 4 — mixins: done

Goal of this pass: **zero errors in `com/example/client/mixin`**. Result: 98 -> **0**.
Total project errors: 224 -> **122**.

1.21.11 has no `Hud` class. The 26.2 extraction hooks (`extractCrosshair`,
`extractRenderState`, `extractSlot`, ...) do not exist, so each mixin now points at
the 1.21.11 `Gui` render method. The menu, font and loading screen code is untouched.

| 26.2 mixin target | 1.21.11 target |
| --- | --- |
| `Hud.extractCrosshair` | `Gui.renderCrosshair` |
| `Hud.extractRenderState` | `Gui.render` (tail) |
| `Hud.extractEffects` | `Gui.renderEffects` |
| `Hud.extractTextureOverlay` | `Gui.renderTextureOverlay` |
| `Hud.extractPortalOverlay` | `Gui.renderPortalOverlay` |
| `Hud.extractConfusionOverlay` | `Gui.renderConfusionOverlay` |
| `Hud.extractSlot` | `Gui.renderSlot` |
| `Hud.extractSelectedItemName` | `Gui.renderSelectedItemName` |
| `Hud.extractItemHotbar` | `Gui.renderItemHotbar` |
| `Gui.setScreen` (screen switch, title screen, key release) | `Minecraft.setScreen` |
| `Gui.displayScoreboardSidebar` inner class fields | `GuiGraphics.drawString(...Z)` arguments |
| `Camera.alignWithEntity` | `Camera.setup` |
| `ClientClockManager.getTotalTicks` | `Level.getDayTime` |
| `LightmapRenderStateExtractor.extract` | `LightTexture.updateLightTexture` + `calculateDarknessScale` |
| `LevelExtractor.extract` | `LevelRenderer.renderLevel` head |
| `GameRenderer.renderLevel` camera matrices | computed from `Camera.rotation()` and `GameRenderer.getProjectionMatrix(fov)` |
| `Window.monitorManager.findBestMonitor` | `Window.findBestMonitor` |
| `Monitor.currentMode/x/y` | `getCurrentMode/getX/getY` |
| `FluidRenderer` | `LiquidBlockRenderer` |
| `GuiMessage` in `multiplayer.chat` | `net.minecraft.client.GuiMessage` |
| `RemoteFriendListUpdateHandler` accessors | removed; `PlayerSocialManager(Minecraft, UserApiService)` |

Removed: `MixinModelBlockRenderer` (its `QuadInstance` class does not exist in
1.21.11). Xray alpha still applies through the indigo terrain path and the liquid
renderer. The vanilla `ModelBlockRenderer` path has no alpha hook yet.

Behaviour notes for the in-game test:

- Fullbright and Xray brightness now raise the gamma option for the lightmap update
  only, then restore it. `hideBlindnessDarkness` zeroes the darkness scale.
- Name Protect also masks every text line drawn in the scoreboard sidebar.
- Trajectory and overlay matrices use the camera rotation and the FOV projection, so
  sprint or spyglass FOV modifiers can shift them a little.
- Account switch no longer restarts a friend-list update service, because 1.21.11 has
  none.

Mixin targets are checked by the compiler only for their classes, not for method
existence. Each target above was checked with `javap` against the 1.21.11 jar, but a
runtime start test is still needed.

## Remaining work — 122 errors in 66 files

| Area | Errors | Main cause |
| --- | --- | --- |
| Game logic / modules | 0 | done |
| Mixins | 0 | done |
| GUI | 34 | toast and screen overrides |
| Utilities | 22 | GPU API, render helpers |
| Media | 22 | `GuiGraphics`, mcef API |
| Map / builder | 40 | `GuiGraphics`, `Vec3`, screen access |
| Other | 4 | entrypoint, chat |

Top single causes:

- `GuiGraphicsExtractor` — 170. 1.21.11 has `GuiGraphics`; the 26.2 render-state
  extraction model does not exist. Every render mixin needs a new hook point.
- `.x()` / `.z()` on `Vec3` — 234. Must be done per file (see warning).
- `mc.gui.hud` — 48. 1.21.11 has `Gui.getChat()`, `Gui.setOverlayMessage(...)`, and
  `mc.toastManager` is private; 26.2 moved these into a `Hud` object.
- `gameRenderer.mainCamera()` — 48. 1.21.11 uses `getMainCamera()`.
- GPU layer — about 120. `GpuFormat`, `BindGroupLayout`, `ColorTargetPipeline`,
  `ProjectionMatrixBuffer`, `PrimitiveTopology`, `RenderPass.drawIndexed`. 1.21.11
  uses `RenderType` + `ShaderInstance`. These files are rewrites, not renames.
- `Identifier` → `ResourceLocation`, `ServerboundAttackPacket` name, `Hud` type,
  `handleClickType`, Fabric `keymapping.v1` package.

## Area 5 — GUI, render helpers, media, map and builder (done)

1. ~~**Game logic**~~ — 0 errors in `module/impl` (Area 3).
2. ~~**GUI**~~ — `GuiGraphicsExtractor` → `GuiGraphics.render/renderBackground`,
   `OptionsScreen(screen, options)`, `SpawnEggItem.byId(type)`, `Toast.render`.
   Menu, font and loading screen keep their layout; only hook names changed.
3. ~~**Mixins**~~ — 0 errors (Area 4). Every target still needs a runtime start test.
4. ~~**GPU layer and shaders**~~ — `FeatureRenderDispatcher` is built per draw with
   its own `SubmitNodeStorage`; `ItemIcons` reuses the GUI projection.
5. ~~**Media, map, builder**~~ — 0 errors. Model reading uses
   `BlockModelShaper.getBlockModel(...)` + `BlockModelPart`, `BakedQuad.sprite()/shade()/tintIndex()`,
   `BlockColors.getColor(state, null, null, tint)`. Browser frames blit through a
   registered `AbstractTexture` wrapper.

`gradle :Spectre-1.21.11:build` passes and writes
`spectre-0.9.1+mc1.21.11.jar`. The seed scanner skips the surface step because
1.21.11 `buildSurface` needs a `WorldGenRegion`. Nothing has been started in game yet:
title screen, Join Server, loading fade, font, containers, HUD, modules,
SpectreZero, account switch, multiplayer and the media player all still need a run.

## Status of both builds

`gradle :Spectre-26.2:build` and `gradle :Spectre-1.21.11:build` both pass. The release
workflow builds both modules and uploads every JAR.
