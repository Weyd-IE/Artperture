<div align="center">

<img src="docs/logo.svg" alt="Artperture Logo" width="128" height="128" />

<h1>Artperture</h1>

<p>
  <a href="https://github.com/Weyd-IE/Artperture/issues">
    <img src="https://img.shields.io/github/issues/Weyd-IE/Artperture?style=for-the-badge&color=E5A93C&label=OPEN%20ISSUES" alt="Open Issues" />
  </a>
  <a href="https://github.com/Weyd-IE/Artperture/commits/main">
    <img src="https://img.shields.io/github/last-commit/Weyd-IE/Artperture?style=for-the-badge&color=D9483B&label=LAST%20COMMIT" alt="Last Commit" />
  </a>
  <a href="https://github.com/Weyd-IE/Artperture/releases/latest">
    <img src="https://img.shields.io/github/v/release/Weyd-IE/Artperture?style=for-the-badge&color=F57C00&label=LATEST%20VERSION" alt="Latest Version" />
  </a>
  <img src="https://img.shields.io/badge/ANDROID-10%2B-4CAF50?style=for-the-badge" alt="Android 10+" />
</p>

<p><strong>Artperture is a lightweight, 100% offline Android photo studio for painterly, geometric, 3D, and spatial art effects.</strong></p>

<p>
  <a href="https://github.com/Weyd-IE/Artperture/releases/latest">Download &amp; Release Notes</a>
</p>

</div>

---

## Demo Gallery

### Artistic Effects & Selective Masking

| Sunset Swirls (Sky Mask) | Cloth Warp (Space-Fabric Pull) |
| :---: | :---: |
| ![Sunset Swirls](https://github.com/user-attachments/assets/79023afe-b480-4481-bad6-fd1ebdf96c94) | ![Cloth Warp](https://github.com/user-attachments/assets/64e66d41-0b2f-4549-ad1a-35cf0500abe7) |

| Stained Glass Mosaic (Sky Mask) | Cubism (Background Mask) |
| :---: | :---: |
| ![Stained Glass Mosaic](https://github.com/user-attachments/assets/9fdef553-4bdc-4337-85a1-b2ab449cbfa7) | ![Shattered Glass Background](https://github.com/user-attachments/assets/80a50e6e-0537-4ba9-8e2a-7ff909b67151) |

| Radial Shattered Glass (Hand Silhouette) | Shattered Glass Mirror Frame |
| :---: | :---: |
| ![Radial Shattered Glass](https://github.com/user-attachments/assets/7312f8d1-f4dd-4cc7-b7a0-7f01c7a502c5) | ![Shattered Glass Mirror](https://github.com/user-attachments/assets/14552c14-87c9-4bbb-9160-4c4f924f028d) |

| Constructivism Poster | Pointillism |
| :---: | :---: |
| ![Constructivism](https://github.com/user-attachments/assets/2ff4ee8c-da0e-4cb3-a601-0b13b8841693) | ![Pointillism](https://github.com/user-attachments/assets/d5afae99-f74c-4d0b-9d79-3c2fb9db0859) |

### App Workspace

| Styles & 3D Blocky Relief | Adjust & Filter Stacking | Selective Masking & Tint |
| :---: | :---: | :---: |
| ![Styles Workspace](https://github.com/user-attachments/assets/9d8e4267-6fdd-44bf-b9d4-59236fce0d41) | ![Adjust and Apply Stack](https://github.com/user-attachments/assets/351f2c67-8faf-4873-9f05-bd054452f1a3) | ![Selective Masking Controls](https://github.com/user-attachments/assets/0809f1af-52ce-471a-b246-80955230b74a) |

---

## Key Features

### 14 Built-in Art Styles
All styles preserve your photo's **original natural colors by default** (with optional palettes and color grades available whenever you want them):

- **Distortion**
  - **Sunset Swirls** — Multi-vortex cloud and sky swirls with tap-to-add, drag-to-move, double-tap-to-remove anchors, plus auto-placement inside your active mask.
  - **Cloth Warp** — Grab-and-pull space-fabric folds (`Pull Swath` & `Radial` modes with `Twist`), up to **6 simultaneous warp points** with per-point Size & Strength, and an **`Over Subject` / `Under Subject`** option so pulled background fabric can drape right over an unmasked subject.
  - **Shattered Glass** — **Radial** impact fractures and **Flat** plate cracks with realistic shard refraction, bevel glints, and draggable impact center.
- **Geometric**
  - **Blocky Relief** — 3D extruded voxel-grid relief (`Luminance Relief` & `Random Blocks`) with real vertical block walls and directional sun-cast shadows.
  - **Constructivism** — Bold graphic silhouette planes and radiating poster beams.
  - **Low-Poly Facets** — Crisp diagonal triangle-mesh tessellation.
  - **Cubism** — **Hard-Edge** analytical cleavage planes with directional chiaroscuro shading, plus **Faceted** mode.
  - **Manga** — G-Pen ink lineart, 45° halftone screentones, cross-hatched shadows, optional radial action speedlines, and `Classic B&W`, `Color Manga`, or `Warm Print` modes.
  - **Stained Glass** — Cathedral lead-came glass and tile mosaic patterns.
- **Painterly**
  - **Post-Impressionism** — Bold, flow-aligned impasto brushstrokes with swirling brushwork and tactile paint relief.
  - **Fauvism** — Expressive simplified forms and broad flat-bristle paint surfaces with optional color wildness & hue shift.
  - **Pointillism** — Divisionist color-separated stipple brushwork on textured canvas.
- **3D Paper**
  - **3D Paper Cut** — Layered cardstock relief with cast drop shadows, rim highlights, custom named mask layers (`+ Add Layer`, Rename, Visibility, Reorder, Depth Offset), and optional shadowbox frames.
- **Color**
  - **Color Grade (3D LUT)** — Built-in looks (*Starry Cobalt*, *Warm Sunset*, *Chiaroscuro*) plus custom `.cube` 3D LUT file import, stackable on top of any style.

### Smart Masking & Interactive Selection Editor
- **One-Tap Presets:** `Full Image`, `Sky`, `Background`, `Foreground`, `Subject`, and `Custom` — all computed offline on-device.
- **Edit Any Selection:** Refine any preset or draw custom masks using:
  - **Brush Tool** (adjustable Size & Hardness)
  - **Point-to-Point Tool** (tap vertices to trace straight edges and silhouettes)
  - **Add (`+`) / Subtract (`-`)** modes, **15-step Undo**, **Invert**, and **Edge Feather**
  - **6 Mask Overlay Tint Colors** (`Red`, `Cyan`, `Lime`, `Amber`, `Magenta`, `Blue`) so your selection always stands out regardless of your photo's colors (preview-only; never exported).

### Non-Destructive Multi-Filter Stacking
- Finished tweaking a filter? Tap **Apply** (or **Apply & Stack Next**) to lock that filter and its mask into your **Applied Filters** stack and immediately layer another style on top.
- Manage stacked filters anytime in the **Layers** tab: toggle visibility, reorder, remove, clear, or tap **Undo Apply** to bring the last filter back into live editing.
- Hold the **Compare** button at any time to preview the original unedited photo.

### Photographer-Friendly Workflow & Export
- **Direct Import & Share:** Open photos from your device/SD card or share directly from your camera or gallery app into Artperture.
- **Custom Presets:** Save your favorite slider & mask setups as reusable custom presets.
- **Full-Resolution Export:** Export full-resolution JPEGs (`85%`, `95%`, or `100%` quality) directly to any user-selected folder or external microSD card, preserving photo capture date and camera EXIF metadata.
- **Offline-First Update Notifier:** Works completely offline; when you happen to be online, passively checks GitHub Releases and shows a non-intrusive banner whenever a newer version is available.

---

## Download & Install

1. Download the latest APK from [GitHub Releases](https://github.com/Weyd-IE/Artperture/releases/latest).
2. Open the `.apk` file on your Android device (Android 10 / API 29 or newer) and allow installation from your browser or file manager if prompted.
3. Launch **Artperture**, pick a photo, and start creating!
