# KAPITWIFI-ANDROID

Standalone Android application project for running the original
Mikhmon dashboard with an embedded PHP runtime.

## Verified Milestone: PHP Android Runtime Execution

Status: PASS

Device verification:
- Android 13
- ARM64 (arm64-v8a)
- PHP 8.4.16 ZTS
- PHP executable launched from the installed Android application
- Execution method: Java ProcessBuilder
- Command tested: php -v
- Process exit code: 0
- Displayed result: PHP EXECUTION: PASS

## Current Prototype

The runtime-check prototype verifies that the packaged PHP executable
can be launched by the Android application.

## Not Yet Verified

- PHP built-in HTTP server launched by the Android app
- Android WebView integration
- Original Mikhmon dashboard running inside the app
- Persistent app-private PHP configuration and sessions
- MikroTik RouterOS API connectivity from the Android app

These remain future milestones.

## Project Safety

Local runtime archives, generated APKs, signing keys, session files,
cookies, logs, and the original-source working copy are excluded
from this initial repository commit.
