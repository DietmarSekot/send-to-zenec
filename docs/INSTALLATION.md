# Installation von Send to ZENEC

## Voraussetzungen

- Android-Smartphone ab Android 13 (auf Android 16 getestet).
- Bluetooth Low Energy (BLE).
- Eingeschaltetes ZENEC Z-E3776 mit unterstütztem Zielübertragungsdienst. Weitere Modelle sind noch nicht verifiziert.
- Internet lediglich für Google-Maps-Kurzlinks und optionale Adressumrechnung. Direkt übergebene Koordinaten können ohne Internet gesendet werden.
- Das Fahrzeug steht.

## 1. APK herunterladen

1. Öffne das GitHub-Repository im Browser auf dem Smartphone.
2. Wähle **Releases** und dort **v0.2-beta**.
3. Scrolle zu **Assets** bzw. den Release-Dateien.
4. Tippe auf **SendToZENEC_0.2.apk**. Warte, bis der Download beendet ist.
5. Lade nur die APK aus der offiziellen Release-Seite dieses Projekts. Die automatisch angebotenen ZIP-Archive enthalten Quellcode, keine installierbare App. Falls gewünscht, vergleiche die SHA-256-Prüfsumme der Datei mit `SHA256SUMS.txt` aus demselben Release.

## 2. Android-Installation

1. Öffne die heruntergeladene APK über die Download-Benachrichtigung oder die Dateien-App.
2. Wenn Android die Installation aus dieser Quelle blockiert, öffne über den angezeigten Hinweis die Einstellungen zur **Installation unbekannter Apps**. Erlaube die Installation vorübergehend für die tatsächlich genutzte Download-/Dateien-App.
3. Kehre zum Installationsdialog zurück, kontrolliere den App-Namen **Send to ZENEC** und tippe auf **Installieren**.
4. Die App erscheint in der normalen Android-App-Liste. Schalte die vorübergehende Installationsberechtigung der Download-App nach der Installation wieder aus.

Je nach Android-Version, Hersteller, Gerätemanagement und Sicherheitsprüfung können Dialoge anders heißen oder die Installation eingeschränkt sein. Entwicklermodus, USB-Debugging, Root und Android Studio sind für die normale APK-Installation nicht erforderlich. Wenn Android/Play Protect eine Sicherheitswarnung zeigt, prüfe Quelle, Prüfsumme und Warnhinweis; deaktiviere nicht pauschal Schutzfunktionen. Bei einer Richtliniensperre oder einer abgelehnten Installation siehe [Fehlerbehebung](FEHLERBEHEBUNG.md).

## 3. Erstes Öffnen / Bluetooth-Berechtigung

1. Schalte dein ZENEC ein und warte, bis es betriebsbereit ist.
2. Aktiviere Bluetooth am Smartphone.
3. Tippe in der App-Liste auf **Send to ZENEC**. Die ausführliche Ansicht **Konfiguration & Diagnose** öffnet sich.
4. Scrolle zu **Navigationsgerät** und tippe auf **Navi suchen / wechseln**.
5. Erlaube bei Nachfrage den Zugriff auf **Geräte in der Nähe**. Damit kann die App BLE-Geräte suchen und sich verbinden. Eine Standortberechtigung wird von dieser App nicht angefordert.
6. Wähle ausschließlich dein eigenes Gerät, z. B. **ZENEC Z-E3776**. Falls mehrere Geräte angezeigt werden, prüfe Namen und Nähe.
7. Das Gerät wird gespeichert und bei zukünftigen Übertragungen erneut gesucht. Falls das Navi nicht gefunden wird, siehe Fehlerbehebung.

Die App benötigt keine Anmeldung, keine FREEONTOUR-App und keinen eigenen Server. Das bestehende Bluetooth-Setup für Telefonie/Musik oder Android Auto bleibt davon unabhängig. Eine erste Verbindung kann eine Systemabfrage auslösen.

## 4. Erster Test

1. Sorge dafür, dass **Erkannte Ziele automatisch senden** aktiviert ist; alternativ lasse die Option deaktiviert, um zuerst manuell zu testen.
2. Öffne park4night, wähle einen bekannten Stellplatz und teile das Ziel an **Send to ZENEC**.
3. Bestätige bei Bedarf die Geräte-/Zielauswahl und beobachte den Versandstatus.
4. Prüfe, ob das gewünschte Ziel am ZENEC angeboten wird. Starte die Navigation erst nach eigener Kontrolle.
5. Nutze anschließend die [Schritt-für-Schritt-Bedienungsanleitung](BEDIENUNG.md).

## 5. Updates und Deinstallation

Für ein Update die neuere offizielle APK aus Releases laden und installieren. Android akzeptiert ein gewöhnliches Update, wenn Paketname und Signatur kompatibel sind und die Versionsnummer passt. Version 0.2 nutzt denselben Paketnamen und Entwicklungsschlüssel wie 0.1.1/0.1.2. Bei einem selbst gebauten APK mit anderer Signatur kann keine normale Aktualisierung darüber erfolgen. Nicht einfach deinstallieren, wenn Einstellungen und Protokoll erhalten bleiben sollen. Eine Deinstallation oder „App-Daten löschen“ entfernt die lokal gespeicherten App-Daten.
