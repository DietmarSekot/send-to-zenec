# Datenschutz – technische Hinweise zur Version 0.2

Die App verlangt kein Benutzerkonto. Der Projektcode enthält keinen eigenen Server, keine Werbung und keine Analyse-SDKs.

- Zielinformationen (Name, GPS, Adresse, Quelltext) werden für den Import und die Bluetooth-Übertragung an das ausgewählte Navi verarbeitet.
- Das zuletzt importierte Ziel, die Geräteauswahl (einschließlich Bluetooth-Adresse) und Einstellungen werden lokal in den privaten App-Daten gespeichert.
- Ein begrenztes, lokales Testprotokoll enthält Status, Zielinformationen und ggf. hexadezimale Ziel-Nutzdaten. Über „Testprotokoll kopieren“ kann es bewusst in die Zwischenablage übernommen werden. Das Löschen des Protokolls löscht nicht die separat gespeicherten letzten Zieldaten.
- Für unterstützte Google-Kartenlinks kann die App HTTPs-Verbindungen zu den zugelassenen Karten-Domains aufbauen. Der Anbieter erhält dabei die angefragte URL sowie übliche Verbindungsdaten. Bei optionaler Adressumrechnung verarbeitet der Android-Adressdienst die Suchanfrage und kann sie an seinen Dienstanbieter übertragen.
- Die BLE-Suche und -Verbindung benötigt Androids Berechtigungen für Geräte in der Nähe. Eine Option erlaubt automatische Übertragung erkannter Ziele nach Android-Intent-Aufruf; sie kann in den Einstellungen deaktiviert werden.
- Das Projekt übermittelt keine Protokolle an eine eigene Telemetrie-Schnittstelle. Beim öffentlichen Melden eines Fehlers müssen private Angaben einschließlich Protobuf-Hexdaten vom Nutzer selbst entfernt werden.
- Für eine vollständige Entfernung lokal gespeicherter App-Daten: Android → Einstellungen → Apps → Send to ZENEC → Speicher → App-Daten löschen bzw. App deinstallieren. Dadurch gehen Einstellungen, letzte Ziele und Protokoll verloren.

Dieses Dokument beschreibt die Implementierung; es ersetzt keine gesonderte datenschutzrechtliche Prüfung für eine Veröffentlichung oder externe Dienste.
