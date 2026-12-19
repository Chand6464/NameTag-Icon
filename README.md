# Nametag Icon

Display your own custom PNG icon right next to your in-game player nametag — just like **`:icon: YourName`**!

Website: [chand.dino.icu/nametag-icon](https://chand.dino.icu/nametag-icon)

Upload any square PNG (`16x16`, `32x32`, `64x64`, `128x128`, or `256x256`) directly through an easy in-game menu, preview how it looks on your nametag in real time, and customize its size and placement without restarting Minecraft.

---

## Features

- **Easy In-Game PNG Upload**
  - Click **Upload PNG Icon...** to browse your computer, or simply **drag and drop** a `.png` file right onto the configuration menu.
  - Supports **`16x16`**, **`32x32`**, **`64x64`**, **`128x128`**, and **`256x256`** PNG images (up to 256 KiB).
  - Keeps your uploaded icons in a built-in library so you can switch between them anytime or delete ones you no longer use.
- **Live Nametag Preview**
  - See an instant preview of `:icon: YourName` inside the menu as you change settings.
- **Full Appearance Controls**
  - **Side**: Place the icon on the **Left** (`:icon: Name`) or **Right** (`Name :icon:`).
  - **Size & Alignment**: Adjust icon size (`8px`–`18px`), spacing (`1px`–`8px`), and vertical offset (`-4px`–`+4px`).
  - **Nametag Background**: Match Minecraft's translucent nametag backdrop behind your icon or leave it transparent.
  - **Show Own Nametag (F5)**: View your own nametag and icon in third-person (`F5`) mode.
- **Works in Singleplayer & Multiplayer**
  - **Client-only friendly**: Works on any server or singleplayer world for your own view.
  - **Optional Server Sync**: When installed on both the Fabric server and players' clients (with **Multiplayer Sync** enabled), everyone sees each other's custom nametag icons automatically.

---

## How to Use

1. Launch Minecraft **1.21.11** with **Fabric Loader 0.20.1+** and **Fabric API**.
2. Open the configuration menu using any of these methods:
   - Press **`N`** in-game (can be rebound in *Options → Controls → Key Binds*).
   - Run the **`/nametagicon`** command in chat.
   - Open it from **Mod Menu** (if installed).
3. Click **Upload PNG Icon...** (or drag and drop a `.png` file onto the window).
4. Select your icon from the list, tweak the size or side using the controls, and click **Save & Done**.

---

## Requirements

| Requirement | Status | Notes |
| --- | --- | --- |
| **Minecraft** | `1.21.11` | Required |
| **Fabric Loader** | `0.20.1+` | Required |
| **Fabric API** | Latest for `1.21.11` | Required |
| **Mod Menu** | Optional | Lets you open settings from the Mods list |

---

## FAQ

**Why won't my PNG file upload?**  
Make sure your image is saved as a valid `.png` file, is strictly square in one of the supported sizes (`16x16`, `32x32`, `64x64`, `128x128`, or `256x256`), and is under `256 KiB`.

**Do servers need this mod installed?**  
No! You can install Nametag Icon on your client only and still customize your own nametag (and see it in third-person with **Show Own Nametag (F5)** enabled). If you want other players on a multiplayer server to see your icon—and you to see theirs—install the mod on the Fabric server and each player's client.

**Where are my uploaded icons stored?**  
All uploaded PNGs are saved locally inside your `.minecraft/config/nametagicon/icons/` folder. You can also open that folder directly by clicking **Icons Folder** inside the menu.

---

## Building from Source (Developers)

Requires **Java 21 (JDK 21)** and **Gradle 9.2.1+**:

```bash
gradle build
```

The compiled mod `.jar` will be generated in `build/libs/`.
