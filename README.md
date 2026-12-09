# KAPITWIFI Android

An Android application that runs the Mikhmon V3 dashboard locally using
an embedded PHP runtime and Android WebView.

## Features

- Embedded PHP 8.4.16 ZTS runtime for ARM64.
- Mikhmon V3 dashboard inside Android WebView.
- Native startup validation for the expected Wi-Fi SSID.
- MikroTik router IP reachability check.
- RouterOS API TCP port check (default: 8728).
- Starts the embedded PHP server after successful validation.
- Opens the Mikhmon login page after the local server responds successfully.
- Retry and connection configuration through the native startup screen.

## Tested Environment

- Android 13
- ARM64 (`arm64-v8a`)
- Minimum Android SDK: 29
- Target Android SDK: 33
- PHP runtime: 8.4.16 ZTS

The project owner has confirmed successful actual-device testing of
the application and its startup connection checks.

## Project Structure

- `android-runtime-test/src/` — Android Java source.
- `android-runtime-test/AndroidManifest.xml` — Android app manifest.
- `android-runtime-test/assets/mikhmon/` — Mikhmon V3 PHP application.
- `android-runtime-test/assets/mikhmon/LICENSE` — Original Mikhmon license.

## Build Information

The signed APK is distributed through GitHub Releases.

The ARM64 PHP runtime is packaged inside the APK as
`lib/arm64-v8a/libphp.so`. It is not separately tracked in this source
repository. The current project build process is manually performed
using the Android build tools; a reproducible automated build script
is not yet included.

## Security Notes

- Configure your expected Wi-Fi SSID and MikroTik router address carefully.
- The API port check confirms TCP reachability; it does not authenticate
  RouterOS credentials.
- Change the default Mikhmon administrator credentials before regular use.
- Do not expose the local PHP server or router management interface
  to untrusted networks.
- Never commit router passwords, private keys, signing keys, or session data.

## Credits and Licensing

KAPITWIFI Android is an independent Android integration project.

The bundled Mikhmon V3 application is authored by Laksamadi Guko
(`laksa19`) and is distributed under the GNU General Public License
version 2 or later. Its original license is included in
`android-runtime-test/assets/mikhmon/LICENSE`.

See [CREDITS.md](CREDITS.md) for attribution and third-party notices.

## Disclaimer

Mikhmon and MikroTik are trademarks or projects of their respective
owners. This project is not an official MikroTik product.

Software is provided without warranty. Use it responsibly and maintain
secure backups of your router configuration and Mikhmon data.
