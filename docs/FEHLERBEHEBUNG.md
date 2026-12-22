# Fehlerbehebung

| Symptom | Vorgehen |
| --- | --- |
| App nicht in der Navigationsauswahl | Prüfe, ob die App installiert ist. App einmal direkt öffnen. Link/Koordinaten kopieren und über den Importbereich übernehmen. Nicht jede Quell-App teilt über Android-Standard-Intents. |
| Installation blockiert | Nur vertrauenswürdige APK aus Releases verwenden, Prüfsumme vergleichen, Berechtigung für die verwendete Download-App prüfen. Bei zentral verwaltetem Gerät an den Administrator wenden. Sicherheitsfunktionen nicht pauschal ausschalten. |
| „App nicht installiert“ nach Update | Prüfe Paket-/Versions-/Signaturkonflikt, insbesondere bei selbst gebauter Variante. Deinstallation löscht lokale Daten. |
| Berechtigung fehlt | Android-Einstellungen → Apps → Send to ZENEC → Berechtigungen → Geräte in der Nähe erlauben. |
| Kein Navi gefunden | ZENEC einschalten, Bluetooth aktivieren, näher ans eigene Gerät gehen, ggf. andere Apps mit aktiver BLE-Verbindung schließen. Über „Navi suchen / wechseln“ erneut suchen. |
| Gerät sichtbar, Dienst fehlt | Nicht jedes Bluetooth-Gerät oder ZENEC-Modell bietet den erwarteten GATT-Dienst. Kompatibilität nicht erzwingen. |
| Google-Ziel ohne GPS | Adressumrechnung anbieten lassen und passenden Treffer bestätigen. Bei mehrdeutigem oder falschem Treffer expliziten Karten-Pin teilen. Ein Kartenmittelpunkt allein wird nicht als Ziel geraten. |
| Keine Adressvorschläge | Internet und Android-Adressdienst prüfen, Suchadresse konkretisieren oder GPS-Koordinaten eingeben. |
| GATT-Fehler / unbekannte Antwort / Zeitüberschreitung | Zielanzeige am Navi prüfen, bevor du manuell erneut sendest. Die App wiederholt einen unbestätigten Versand nicht automatisch. Diagnosemodus aktivieren und bereinigtes Protokoll verwenden. |
| Ziel empfangen, keine Route | Die Navigation wird am ZENEC eingerichtet und gestartet. Dort Fahrzeugprofil und Ziel prüfen. |

Für Fehlermeldungen an die Community: App-Version, Android-Version, ZENEC-Modell/Firmware, Quell-App, Schritte, erwartetes und tatsächliches Verhalten sowie anonymisierte Statuscodes angeben. Keine vollständigen privaten Zielangaben oder Bluetooth-Mitschnitte veröffentlichen.
