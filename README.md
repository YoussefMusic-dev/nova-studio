# nova-studio
NOVA STUDIO - photo editor for Android (Arabic RTL, fully offline)

An offline photo and design studio for Android: no account, no network, no
INTERNET permission. Arabic-first interface, right-to-left, every label in
Arabic.

## Build

Requirements: JDK 17, Android SDK with platform 34 and build-tools 34.0.0.

```
gradle assembleDebug
gradle testDebugUnitTest
```

The APK lands in `app/build/outputs/apk/debug/app-debug.apk`.

## What works today

Photo editing
- Open from the gallery, load with EXIF orientation, capped at 4096 px on the long edge
- Crop with free or fixed aspect ratios, straighten at any angle, flip, perspective correction, automatic edge trim
- Brightness, contrast, saturation, temperature, highlights, shadows, vignette
- 8-band HSL, four-channel curves, 12 filter presets with intensity
- Blur (full frame and masked background blur), unsharp and clarity, automatic white balance
- Artistic effects: cartoon, pencil sketch, neon, vintage, HDR, each with a strength slider
- Undo and redo, 40 steps, one entry per gesture

Layers and documents
- Image layers: add, duplicate, delete, reorder, hide, opacity, size, rotation, five blend modes
- Painted layer masks with an adjustable brush and an eraser
- Clipping masks (a layer clips to the layer below it)
- Layer groups with their own visibility and opacity, plus layer lock
- Text layers with Arabic shaping, size, colour, bold, shadow
- Freehand drawing layer with brush colour, size and eraser

Design
- Blank canvases: square, story, 4:5 post, YouTube, A4, business card, book cover, presentation
- Eleven templates that open as editable documents (background plus text layers)
- Collage maker: up to nine photos on an adaptive grid, each photo its own layer

Projects and export
- Projects saved on the device with the untouched source, layers, masks and settings; reopen and keep editing
- Project files export as `.nova` and import back without overwriting anything
- Export PNG, JPG or WEBP at the source resolution

## What is not built yet

- English interface and light theme (the UI is Arabic RTL and dark only)
- Bundled Arabic and English font families and custom font import
- Template thumbnails and a larger template library
- Shapes, stickers, frames, textures and other design assets
- Brush engine beyond a single hard round brush: smudge, clone, heal, selection and magic wand
- Automatic object removal or background removal (deliberately not included: it needs AI models, and this app ships without them)
- Tablet-specific layout

## Verification

25 Robolectric tests plus a host-JVM pixel suite cover the engine: geometry,
colour, curves, blur, layers, masks, clipping, text rendering, collage layout,
project files and effects. Nothing has been run on a physical device yet, so
layout, touch handling, gallery saving and real-device performance are
unverified.
