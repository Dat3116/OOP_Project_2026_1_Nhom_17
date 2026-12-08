# TD Night Detection Radar — 32-frame animation

- `sprites/`: 32 individual transparent RGBA PNG files, 352 × 320 px.
- `manifest.json`: ordered frame paths, nominal angular offsets and approximate anchor.
- `preview.jpg`: labeled contact sheet.
- `source_sheet.png`: the approved original 32-frame illustration, unchanged.

## Integration (Java Swing / Codex)

Use the existing tower sprite loading and rendering conventions. Load `frame_00.png` through `frame_31.png` in numerical order and cache the images once. These are full tower sprites: do not rotate the PNG itself or draw a second soldier/base. The lower assembly is fixed across frames; the antenna is the moving component. Keep all sprites at the same drawing scale and anchor. The supplied approximate anchor (176, 300) is the front central foot, not a verified world pivot; use the existing tower placement convention and calibrate if necessary.

Use elapsed time instead of repaint count to drive a continuous loop. For a visual example, a 4-second revolution gives 125 ms per frame. The actual revolution duration should be configurable or derived from the existing game settings. Do not add the duplicate 360-degree endpoint. Example Java expression, with nonnegative elapsed seconds and positive period: `int frame=(int)((elapsedSeconds%periodSeconds)*32/periodSeconds);`. Keep visual animation independent of gameplay logic unless existing radar rules explicitly require coupling. Do not introduce new combat logic merely to integrate the asset.

## Limitations

The 32 images were extracted from the approved 2.5D illustration, not rendered from a single 3D mesh. The 11.25-degree offsets are nominal labels, not measured angles. The frames are distinct, but minor visual inconsistencies or nonuniform apparent angular velocity may remain. Inspect the loop in-game, especially frame 31 to 00. Only background cleanup, common scaling, registration and fixed-base compositing were applied; no new dish artwork was generated.
