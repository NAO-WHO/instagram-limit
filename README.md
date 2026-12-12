# Instagram Limit

A KernelSU Next module that shares one daily Instagram budget between regular Chrome and the Instagram Android app. The counter, blocking screen and activity log run locally.

## Compatibility and downloads

| Version | Device and Android version | Status |
| --- | --- | --- |
| [0.5.0 Telegram preview](https://github.com/NAO-WHO/instagram-limit/releases/tag/v0.5.0) | KernelSU Next. Includes a new Telegram channel limit. | Desktop checks passed. Phone validation of the new counter is pending. |
| [0.2.2](https://github.com/NAO-WHO/instagram-limit/releases/tag/v0.2.2) | OnePlus 13, OxygenOS `CPH2653_15.0.0.860(EX01)` (Android 15) | Tested on the project device |
| [0.3.0](https://github.com/NAO-WHO/instagram-limit/releases/tag/v0.3.0) | Android 16 or 17 with KernelSU Next and Chrome. Also accepts the listed OnePlus build. | Experimental on Android 16 and 17 |

Use the primary Android profile with `com.android.chrome`. The app timer covers the standard Instagram package `com.instagram.android`. The module does not use a VPN.

## Install and configure

1. Download the matching module ZIP from [Releases](https://github.com/NAO-WHO/instagram-limit/releases). Install it through KernelSU Next and reboot.
2. Open the module WebUI and enable the **Instagram Limit** service in Android Accessibility.
3. Set a shared daily limit from 0 to 60 minutes. A limit of 0 blocks Instagram all day. A changed limit takes effect after a reboot, and rebooting keeps today's usage.

The WebUI supports English and Russian. A personal name is optional and enables a profane blocking message. From the Chrome block screen, **New Chrome tab** opens a blank tab so you can keep browsing other sites.

## Telegram preview

Telegram has a separate limit for visits to channels you haven't joined. By default, two channel visits are allowed. The next distinct channel starts a 15-minute break, including when you swipe to it. Comments on the open channel do not spend a visit. Personal chats and joined channels remain accessible.

Set the Telegram limit to 1–10 visits, turn it off, or reset the session in WebUI. These controls apply without a reboot. Detection uses the official Telegram clients' Russian and English interface labels and has not been validated on every version.

## Remove or report a problem

Remove the module in KernelSU Next and reboot to clear its Chrome rule and Android app suspension. The [Russian setup and recovery guide](README.txt) includes recovery steps and Windows build instructions.

When reporting a problem, include your device model, exact firmware build, KernelSU Next and Chrome versions, and the relevant lines from **Activity log → Copy recent events**.
