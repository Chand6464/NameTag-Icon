# Nametag Icon

Add a custom **PNG icon**, **colored badge**, or **Minecraft symbol** right next to your in-game player nametag — **`[★] YourName`** or **`YourName [&a&lVIP]`**!

> **Website:** [chand.dino.icu/nametag-icon](https://chand.dino.icu/nametag-icon)  
> **Source & Issues:** [GitHub](https://github.com/Chand6464/NameTag-Icon)

Customize everything right inside Minecraft with live previews, one-click emojis and color codes, drag-and-drop PNG uploads, and optional multiplayer syncing — no resource packs or restarts needed.

---

## Features

### Image Mode — Custom PNG Icons
- **Upload or Drag & Drop:** Click **Upload PNG Icon...** to pick a file from your computer, or drag and drop any `.png` straight onto the menu.
- **Supported Sizes:** Square PNGs in **`16x16`**, **`32x32`**, **`64x64`**, **`128x128`**, or **`256x256`** (up to `256 KiB`).
- **Built-In Icon Library:** Easily switch between saved icons or remove old ones anytime.

### Text Mode — Custom Text, Colors & Emojis
- **Type Anything:** Switch to **Text Mode** to display a custom tag, rank, clan name, or symbol next to your nametag (up to `128` characters).
- **Quick-Insert Buttons:** Click built-in symbol buttons (`★`, `❤`, `⚔`, `⚡`, `♛`, `♦`, `☠`, `✔`, `✿`, `☀`, `❄`, `♪`) and style buttons (`&a`, `&b`, `&c`, `&e`, `&d`, `&6`, `&l`, `&o`, `&r`) to build badges in seconds.
- **Minecraft Color & Formatting Codes:** Supports both `&` and `§` codes:
  - **Colors:** `&0`–`&9` and `&a`–`&f`
  - **Styles:** `&l` Bold, `&o` Italic, `&n` Underline, `&m` Strikethrough, `&k` Obfuscated, `&r` Reset
  - **Hex Colors:** `&#RRGGBB` (for example: `&#FF55AA&lPRO`)
- **Emoji Shortcodes:** Type any of these shortcodes and they automatically convert into crisp Minecraft symbols:

| Shortcode | Symbol | Shortcode | Symbol | Shortcode | Symbol |
| --- | --- | --- | --- | --- | --- |
| `:heart:` | ❤ | `:crown:` | ♛ | `:sun:` | ☀ |
| `:star:` | ★ | `:diamond:` | ♦ | `:moon:` | ☽ |
| `:sparkle:` | ✦ | `:spade:` | ♠ | `:snow:` | ❄ |
| `:sword:` | ⚔ | `:club:` | ♣ | `:music:` | ♪ |
| `:pickaxe:` | ⛏ | `:skull:` | ☠ | `:smile:` | ☺ |
| `:bolt:` | ⚡ | `:check:` | ✔ | `:snowman:` | ☃ |
| `:flower:` | ✿ | `:cross:` | ✖ | `:comet:` | ☄ |
| `:warning:` | ⚠ | | | | |

### Live Preview & Customization
- **Real-Time Preview:** See exactly how your nametag looks as you type or swap icons.
- **Side:** Place your icon or text on the **Left** or **Right** of your name.
- **Size, Gap & Offset:** Adjust scale (`8`–`18`), spacing (`1`–`8`), and vertical alignment (`-4`–`+4`).
- **Nametag Background:** Toggle Minecraft's translucent dark backdrop behind your badge.
- **Show Own Nametag (F5):** See your own custom nametag while in third-person view.

### Singleplayer & Multiplayer Friendly
- **Works Client-Side Anywhere:** Use it on any singleplayer world or server just for yourself—even if the server doesn't have the mod.
- **Multiplayer Sync:** When installed on both the Fabric server and players' clients (with **Multiplayer Sync** enabled), everyone automatically sees each other's custom PNG icons and formatted text badges.

---

## How to Use

1. Install **Fabric Loader** (`0.20.1+`) and **Fabric API** for your Minecraft version, then drop the matching `nametag-icon` `.jar` into your `mods` folder.
2. Open the menu in-game using any of these options:
   - Press **`N`** (rebindable in *Options → Controls → Key Binds*).
   - Type **`/nametagicon`** in chat.
   - Click **Nametag Icon** in **Mod Menu** (optional).
3. Choose **Image Mode** (upload/drag-and-drop a PNG) or **Text Mode** (type custom text, `&` color codes, hex colors, or `:shortcodes:`).
4. Adjust placement and size in the live preview, then click **Save & Done**.

---

## Supported Versions & Requirements

| Requirement | Details |
| --- | --- |
| **Mod Loader** | **Fabric** (`0.20.1+`) |
| **Minecraft** | **`1.21` – `1.21.11`** and **`26.1` – `26.4.1`** |
| **Required Dependency** | **Fabric API** (for your Minecraft version) |
| **Java** | **Java 21** (MC `1.21`–`1.21.11`) · **Java 25** (MC `26.1`–`26.4.1`) |
| **Optional** | **Mod Menu** (to open settings from the Mods list) |

---

## FAQ

**Do servers need this mod installed?**  
No. You can run Nametag Icon client-only on any server or singleplayer world to see your own badge (turn on **Show Own Nametag (F5)** to view it in third-person). To let other players see your custom icon or text badge—and see theirs—install the mod on the Fabric server as well as the players' clients.

**Why won't my PNG image upload?**  
Make sure it is a valid `.png` file, is strictly square in one of the five supported sizes (`16x16`, `32x32`, `64x64`, `128x128`, or `256x256`), and is `256 KiB` or smaller.

**Where are my icons stored?**  
Saved PNG icons live inside `.minecraft/config/nametagicon/icons/`. You can jump straight to that folder using the **Icons Folder** button inside the mod's menu.

**How do I combine colors and bold/italic text?**  
Put the color code first and the formatting code second, like `&a&lVIP` or `&#FFAA00&l:crown: King`.

---

## Links

- **Official Website:** [chand.dino.icu/nametag-icon](https://chand.dino.icu/nametag-icon)
- **GitHub Repository:** [github.com/Chand6464/NameTag-Icon](https://github.com/Chand6464/NameTag-Icon)
- **Bug Reports & Suggestions:** [GitHub Issues](https://github.com/Chand6464/NameTag-Icon/issues)

---

## Building from Source (Developers)

Requires **Gradle 9.9.4** and **Java 21** (for `1.21`–`1.21.11`) or **Java 25** (for `26.1`–`26.4.1`). Pass any target listed in `versions/*.properties`:

```bash
gradle build -PmcTarget=1.21.11
```

Compiled `.jar` files are output to `build/libs/`.
