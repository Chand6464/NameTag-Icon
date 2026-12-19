# Nametag Icon

A Minecraft **1.21.11** Fabric mod (**Fabric Loader 0.20.1**) that lets you upload any custom **16x16**, **32x32**, **64x64**, **128x128**, or **256x256** `.png` image and display it right next to your player nametag in-game (`:icon: MyName`).

## Features

- **Custom PNG Upload Menu**:
  - Open with **`N`** (configurable in Controls), the **`/nametagicon`** client command, or via **Mod Menu**.
  - Click **Upload PNG Icon...** to pick a `.png` file from your computer, or **drag and drop** any valid `.png` directly onto the configuration window.
  - Strict validation for `16x16`, `32x32`, `64x64`, `128x128`, and `256x256` square PNGs (stored safely in `config/nametagicon/icons/`).
  - Live `:icon: MyName` preview card inside the menu.
- **Customizable Placement & Sizing**:
  - Position on the **Left** (`:icon: MyName`) or **Right** (`MyName :icon:`).
  - Adjustable display size (`8px`–`18px`), spacing (`1px`–`8px`), vertical offset (`-4px`–`+4px`), and matching nametag background toggle.
  - Built-in **Show Own Nametag (F5)** toggle so you can see your own `:icon: MyName` in third-person view.
- **Optional Multiplayer Sync**:
  - Works client-side on any server or singleplayer world, and automatically syncs icons between players when installed on both the Fabric server and clients.

## Building the Mod JAR

Requirements: **Java 21 (JDK 21)** and **Gradle 9.2.1+** (or IntelliJ IDEA).

1. If you have Gradle 9.2.1+ installed locally, generate the wrapper (optional) and build:
   ```bash
   gradle wrapper --gradle-version 9.2.1
   ./gradlew build
   ```
   Or build directly with your installed Gradle:
   ```bash
   gradle build
   ```
2. Find the compiled mod `.jar` in `build/libs/nametag-icon-1.0.0.jar` and place it into your Minecraft `mods/` folder alongside **Fabric API** for `1.21.11` and **Fabric Loader `0.20.1`**.
