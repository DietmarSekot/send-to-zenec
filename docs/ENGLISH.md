# Send to ZENEC – English overview

An independent, experimental open-source Android app that sends navigation destinations from apps such as park4night or Google Maps to compatible ZENEC navigation units using Bluetooth LE. Routing stays on the navigation unit, including its configured vehicle profile where supported. Version 0.2 was successfully field-tested with ZENEC Z-E3776 and Android 16. Android 13+ is supported by the build; other units and firmware versions are unverified.

## Install

1. Download `SendToZENEC_0.2.apk` from the project's **Releases → v0.2-beta → Assets** section.
2. Open the APK. If necessary, grant the download/file app permission to install from that source. Review Android security prompts; do not disable security protection. Revoke the temporary permission after installation.
3. Turn on the navigation unit and the phone's Bluetooth. Open Send to ZENEC from its app icon, allow Nearby devices, and select your own navigation unit under **Navigationsgerät → Navi suchen / wechseln**.

## Use

1. With the vehicle stationary, choose a destination in park4night, Google Maps or another supported source. Use its navigation or share menu and choose **Send to ZENEC**.
2. Valid GPS coordinates are sent automatically by default. Google short links are resolved when required; if only an address is available, approve geocoding and select the correct result. No guessed map center is sent.
3. The compact screen shows progress and closes after the expected device acknowledgement if configured. Check the actual destination on the navigation unit before starting navigation.

Open the app directly for configuration and diagnostics. **Erkannte Ziele automatisch senden** controls automatic sending, **Nach ZENEC-Bestätigung automatisch schließen** controls closing, and **Ausführliche Oberfläche beim Teilen (Diagnosemodus)** restores the full manual interface for future shares. Disable automatic sending if you want to confirm every incoming destination. **Testprotokoll kopieren** copies diagnostic logs; remove personal destinations, identifiers and hex payloads before sharing them.

## Develop

See [build instructions](BUILD.md), [technical notes](TECHNIK.md), [contribution guide](../CONTRIBUTING.md) and [MIT license](../LICENSE). The detailed German manuals are [installation](INSTALLATION.md) and [step-by-step use](BEDIENUNG.md).

Independent project; not affiliated with ZENEC, FREEONTOUR, park4night or Google. Use only while stationary. Check your destination and vehicle profile; no route-safety guarantee.
