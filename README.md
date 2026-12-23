# Send to ZENEC

Android-App zur direkten Übertragung eines Navigationsziels an ein kompatibles ZENEC-Navigationsgerät per Bluetooth Low Energy (BLE). Entwickelt insbesondere für Wohnmobile: Die Routenberechnung bleibt beim Navigationsgerät, sodass dessen eingestelltes Fahrzeugprofil berücksichtigt werden kann.

**Version 0.2 – öffentliche Beta · MIT-Lizenz · Android 13 oder neuer**

[Installation](docs/INSTALLATION.md) · [Schritt-für-Schritt-Bedienung](docs/BEDIENUNG.md) · [Troubleshooting](docs/FEHLERBEHEBUNG.md) · [English overview](docs/ENGLISH.md) · [Mitentwickeln](CONTRIBUTING.md)

**[Bebildertes Benutzerhandbuch (PDF, 10 Seiten)](docs/SendToZENEC_0.2_Benutzerhandbuch.pdf)** – Installation, Ersteinrichtung, Zielübertragung und Fehlerbehebung Schritt für Schritt.

## Warum diese App?

Viele Stellplatz- und Karten-Apps teilen Ziele mit Android-Navigationsapps. Send to ZENEC nimmt die Zielangabe entgegen, bereitet sie auf und überträgt Name, Koordinaten und – sofern vorhanden – Adresse direkt an das Navigationsgerät. Weitere Quell-Apps können über standardisierte Android-Intents unterstützt werden.

- park4night: Ziel über die Android-Navigationsauswahl weitergeben.
- Google Maps: Ziel teilen; Kurzlinks werden bei Bedarf aufgelöst.
- Manuelle GPS-Koordinaten und ausgewählte weitere Kartenlink-Formate.
- Kompakte Übertragung, standardmäßig automatisch für erkannte GPS-Ziele.
- Bei Adressumrechnung muss ein Treffer ausdrücklich ausgewählt werden.
- Separater Diagnosemodus mit vollständiger Bedienoberfläche und lokalem Protokoll.

## Kompatibilität

| Gerät / Eingangsquelle | Status |
| --- | --- |
| ZENEC Z-E3776, Android 16 | Version 0.2 praktisch erfolgreich getestet |
| park4night, Google Maps (inkl. Kurzlinks und Adressumrechnung) | Erfolgreiche reale Übertragungen im Projekt |
| Android 13–15 | SDK-seitig vorgesehen, keine dokumentierten Praxistests |
| Weitere ZENEC-Modelle | Noch nicht bestätigt |
| geo:, GPS-Text, OSM, OsmAnd, Waze, Apple Maps | Format-Import automatisiert getestet; reale Übergabe aus allen Apps nicht bestätigt |

## Installation

Öffne auf GitHub den Bereich **Releases**, wähle **v0.2-beta** und lade unter den Release-Dateien `SendToZENEC_0.2.apk` herunter. (Nicht die automatisch erzeugten Source-Code-ZIPs installieren.) Die App ist nicht im Play Store. Die vollständige [Installationsanleitung](docs/INSTALLATION.md) erklärt Berechtigungen, Geräteauswahl und Updates. Für die Nutzung ist kein Android Studio erforderlich.

## Schnellstart

1. Im Stand das Navi einschalten und Bluetooth am Smartphone aktivieren.
2. App direkt öffnen, **Navi suchen / wechseln** wählen und das eigene Gerät auswählen; Android-Berechtigungen für Geräte in der Nähe erteilen.
3. In park4night oder Google Maps ein Ziel auswählen und über Navigieren/Teilen an **Send to ZENEC** übergeben.
4. Bei einer Adresse ohne GPS-Koordinaten einen passenden Treffer bestätigen; sonst läuft der Versand standardmäßig automatisch.
5. Die Zielanzeige am ZENEC überprüfen und dort die Navigation nach Bedarf starten.

Die App bestätigt den Empfang der bekannten Geräteantwort; das bedeutet nicht, dass die Routenführung gestartet oder eine sichere Route garantiert wurde. Fahrzeugprofil, Maße, Gewicht und Route immer im Navi prüfen.

## Entwicklung

Java, native Android-UI, Android SDK 36 (minSdk 33), keine eingebundene externe Bibliothek in der APK. Im Kern getrennt: Intent-/Link-Import, Google-Maps-Auflösung, Protobuf-Kodierung, BLE-Übertragung und Automatiklogik.

- [Build und Tests](docs/BUILD.md)
- [Technische Architektur](docs/TECHNIK.md)
- [Schnittstellenspezifikation v0.2 mit Beispieldaten und Ablaufdiagrammen (Markdown)](docs/SendToZENEC_0.2_Schnittstellenspezifikation.md)
- [Schnittstellenspezifikation v0.2 (PDF)](docs/SendToZENEC_0.2_Schnittstellenspezifikation.pdf)
- [Mitwirken](CONTRIBUTING.md)
- [Datenschutz](PRIVACY.md)
- [Versionsverlauf](CHANGELOG.md)

## Hinweis

Send to ZENEC ist ein unabhängiges Community-Projekt und steht in keiner offiziellen Verbindung zu ZENEC, FREEONTOUR, park4night, Google oder anderen genannten Anbietern. Die Namen dienen ausschließlich der Funktions- und Kompatibilitätsbeschreibung. Der BLE-Datenaustausch wurde durch Beobachtung erfolgreicher Kommunikation und eigenständige Implementierung nachgebildet; es handelt sich nicht um eine offiziell dokumentierte oder unterstützte Schnittstelle. Protokoll- und Geräteänderungen können die Funktion beeinträchtigen.

Nur am stehenden Fahrzeug bedienen. Reale Ziele vor dem Start der Navigation immer prüfen.

Lizenz des eigenen Projektcodes und der Dokumentation: [MIT](LICENSE). Rechte Dritter an Marken, Schnittstellen und Diensten bleiben unberührt.
