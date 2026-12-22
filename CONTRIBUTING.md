# Mitentwickeln / Contributing

Beiträge und reale Kompatibilitätstests sind willkommen!

1. Erstelle einen Fork des Repositories und einen eigenen Branch.
2. Folge der [Build- und Testanleitung](docs/BUILD.md).
3. Halte Änderungen klein, nachvollziehbar und ergänze bei neuen Quellformaten passende Regressionstests.
4. Führe die Tests aus und beschreibe, welche realen Geräte/Quellen du getestet hast und welche Tests noch fehlen.
5. Erstelle einen Pull Request mit Beschreibung, Teststand und ggf. anonymisierten Bildschirmfotos.
6. Prüfe vor dem Push, dass keine Schlüssel, Tokens, private Ziele, Kurzlinks, Gerätedaten oder Mitschnitte enthalten sind.

Beiträge sollen unter der MIT-Lizenz des Projekts bereitgestellt werden. Reiche nur Inhalte ein, die du weitergeben und unter dieser Lizenz bereitstellen darfst. Keine offiziellen SDKs oder proprietären Quellen ohne entsprechende Erlaubnis kopieren.

Bei Ziel-Import, Geocodierung und BLE-Fehlerbehandlung gilt: keine ungeprüften GPS-Daten übertragen, keine automatische Wiederholung eines möglicherweise bereits ausgeführten Versands, keine ungeprüften Geräte ansteuern. Am Fahrzeug ausschließlich im Stand testen.

Bei potenziellen Sicherheitsproblemen siehe [SECURITY.md](SECURITY.md). Für normale Fehler oder Wünsche nutze GitHub Issues.
