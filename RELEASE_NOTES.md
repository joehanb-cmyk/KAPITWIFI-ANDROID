# KAPITWIFI Android v1.0.0

First public release.

## Features

- Mikhmon V3 dashboard integrated into Android WebView.
- Embedded PHP 8.4.16 ZTS ARM64 runtime.
- Native Wi-Fi SSID validation.
- MikroTik router IP reachability validation.
- RouterOS API TCP port validation (default 8728).
- Embedded PHP server startup and HTTP readiness check.
- Mikhmon login becomes available after successful initialization.

## Compatibility

- Android 10 and newer (minimum SDK 29).
- ARM64 devices (`arm64-v8a`).

## Testing

The project owner has confirmed successful actual-device testing.

## Credits

Mikhmon V3 by Laksamadi Guko (`laksa19`).
See CREDITS.md and the bundled Mikhmon GPL license.

## Notes

The PHP runtime is bundled in the APK. The source repository does not
currently contain an automated, reproducible APK build script.
