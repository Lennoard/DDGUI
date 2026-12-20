<p align="center">
  <img alt="DD GUI icon" width="192" height="192" src="web_hi_res_512.png"/>
</p>

# DD GUI

DD GUI is a cross-platform graphical interface for running the `dd` command on **Android** and **Linux desktop**, built with Kotlin Multiplatform and Compose Multiplatform. Select input and output paths, choose supported conversions, and review each write before execution.

[![Top language](https://img.shields.io/github/languages/top/Lennoard/DDGUI)](https://github.com/Lennoard/DDGUI)
[![License](https://img.shields.io/github/license/Lennoard/DDGUI)](LICENSE.md)
![GitHub downloads](https://img.shields.io/github/downloads/Lennoard/DDGUI/total)
![GitHub contributors](https://img.shields.io/github/contributors/Lennoard/DDGUI)

## Supported Platforms & Requirements

- **Android:** Android 7.0 (API 24) and later. **Root access is required.**
- **Linux (initial desktop support):** Runs as an unprivileged desktop GUI. Copies between user-accessible regular files invoke `dd` directly without root; reading or writing privileged paths (such as `/dev/*` block devices) requests on-demand elevation via Polkit (`pkexec`). `zenity` or `kdialog` is used for native system file dialogs when installed, falling back to AWT otherwise.

The app cannot guarantee that a selected path is accessible on every device or distribution.

## Features

- Copy data between selected files and explicitly selected block-device paths, including image backup and write workflows, subject to platform access restrictions.
- Choose input and output paths using the built-in file picker (root-aware on Android; reads `/sys/class/block` sizes on Linux) to browse directories and create files or folders.
- On Linux, toggle between the native system file picker (for regular files) and the built-in browser (for block devices such as `/dev/*`) in Settings.
- Select `dd` conversions (such as `notrunc`, `noerror`, `sync`, `fsync`, `fdatasync`, `swab`, `sparse`, `excl`, and `nocreat`), filtered to those supported by the detected `dd` implementation.
- Switch to **Advanced** mode to configure typed `bs`, `ibs`, `obs`, `count`, `skip`, `seek`, and supported `iflag` / `oflag` options with live validation against the detected `dd` implementation (GNU, Toybox, BusyBox, or conservative fallback) and its supported block-size suffixes.
- Review the exact source, destination, and selected conversions before every write. Settings can disable repeat warning dialogs, but an on-screen review and separate final confirmation are always required.
- Select a special or unrecognized filesystem entry (such as a block device) only after an explicit warning. This does not test whether the OS permits access.
- Adaptive Compose Multiplatform layouts across phones, tablets, and resizable desktop windows.

## Safety

Writing to a block device can permanently destroy data or make a device unbootable.
Check the source and destination carefully before confirming.
DD GUI does not discover or verify partition layouts, automatically unmount mounted partitions, determine whether an image is compatible with a device, or bypass Android or Linux security restrictions.

## Project Structure & Technologies

The project is organized into five Gradle Kotlin DSL modules:

- `:domain` — Pure KMP domain models and repository interfaces
- `:data` — KMP data layer (`libsu` on Android; `ProcessBuilder`/`pkexec` and NIO/`sysfs` on Linux; KMP DataStore Preferences with automatic Android migration from `SharedPreferences`)
- `:shared-ui` — Shared Compose Multiplatform UI, ViewModels, Navigation 3 routes, Material 3 Adaptive layouts, and localized Compose Resources
- `:app` — Thin Android application shell (`com.android.application`)
- `:desktopApp` — Linux desktop JVM entry point, native file picker integration, and desktop packaging configuration

Key technologies:

- Kotlin Multiplatform & Compose Multiplatform
- Material 3, Material 3 Adaptive, and Navigation 3
- Kotlin Coroutines, `StateFlow`, and DataStore Preferences
- Koin for dependency injection
- `libsu` (Android root shell and filesystem access) and Polkit `pkexec` (Linux on-demand elevation)

## Screenshots

<div align="center">

|                                                             Main operation                                                             |                                                              Root file picker                                                               |                                                 Completed operation                                                 |
|:--------------------------------------------------------------------------------------------------------------------------------------:|:-------------------------------------------------------------------------------------------------------------------------------------------:|:-------------------------------------------------------------------------------------------------------------------:|
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/01.png" alt="DD GUI input, output, and conversion form" width="200"> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/02.png" alt="Root file picker browsing block-device entries" width="200"> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/03.png" alt="Completed dd operation" width="200"> |

</div>

## Download (Android)

<a href="https://apt.izzysoft.de/fdroid/index/apk/com.androidvip.ddgui"><img alt="Get it on IzzyOnDroid" height="64" src="https://gitlab.com/IzzyOnDroid/repo/-/raw/master/assets/IzzyOnDroid.png"/></a>
<a href="https://xdaforums.com/t/app-7-0-dd-gui-a-graphical-interface-for-the-dd-command.4054763/"><img alt="Get it on XDA Labs" height="64" src="https://i.imgur.com/Pz29bXH.png"/></a>

## Build & Run

The project uses Gradle 9.6, Android Gradle Plugin 9.5, Android SDK 37, and Java 11 bytecode. Use a JDK supported by the pinned Gradle and Android Gradle Plugin versions (such as JDK 21), and install Android SDK Platform 37 for Android builds.

### Linux Desktop

```sh
# Run directly
./gradlew :desktopApp:run

# Build standalone app image (output under desktopApp/build/compose/binaries/main/app/)
./gradlew :desktopApp:createDistributable

# Build Linux packages (requires corresponding host packaging tools)
./gradlew :desktopApp:packageDeb
./gradlew :desktopApp:packageRpm
./gradlew :desktopApp:packageAppImage
```

In Android Studio, you can also select the included **Desktop App** run configuration.

### Android

```sh
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

### Tests & Lint

```sh
./gradlew :data:desktopTest :shared-ui:desktopTest :app:lintDebug
```

## License

This project is licensed under the MIT License. See [LICENSE.md](LICENSE.md).
