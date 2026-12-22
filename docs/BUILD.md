# Build und Tests

## System

- Android Studio mit Android SDK 36; SDK-Manager: Android 16 (API 36), Build Tools (mindestens zur AGP-Version passend).
- JDK 17 (empfohlen), Android Gradle Plugin 8.10.1, Gradle 8.11.1.
- Die Android-App hat keine zusätzlichen Runtime-Bibliotheken. Erstes Laden von Gradle/Plugins und SDK kann Internet benötigen.
- Dieses Projekt enthält keinen eingecheckten Gradle-Wrapper. Nutze eine lokale Gradle-8.11.1-Installation oder erzeuge den Wrapper lokal.

## Android Studio

1. Repository klonen oder als ZIP herunterladen und entpacken.
2. Android Studio → **Open** → Repository-Hauptordner auswählen (mit `settings.gradle`).
3. SDK und Gradle-JDK überprüfen. Gradle 8.11.1 als lokale Gradle-Distribution wählen, falls Android Studio nach einem Wrapper fragt.
4. Gradle-Sync ausführen.
5. **Build → Build Bundle(s) / APK(s) → Build APK(s)**, oder das Run-Ziel auf einem Android-13+-Testgerät ausführen.
6. Das Debug-APK liegt gewöhnlich in `app/build/outputs/apk/debug/app-debug.apk`.

## Kommandozeile

Im Repository-Hauptverzeichnis:

```sh
gradle --version
gradle :app:assembleDebug
```

Optional: Mit einer lokalen kompatiblen Gradle-Installation einen Wrapper erzeugen:

```sh
gradle wrapper --gradle-version 8.11.1
./gradlew :app:assembleDebug
```

## JVM-Tests (keine Android-Hardware notwendig)

Die vier Java-Testprogramme prüfen das Protobuf-Format, die Ziel-Importe, Kurzlink-/HTML-Auflösung sowie die Automatikregeln. Die Netzantworten der Parser-Tests sind nachgebildet; die Tests greifen nicht auf reale Orte oder Google-Dienste zu.

```sh
gradle -p tests check
```

Der separate Test-Gradle-Build nutzt JDK 17 und `org.json:json:20240303` (nur Test/JVM; nicht in der Android-APK). Testprogramme können alternativ mit JDK und diesem JSON-JAR auf dem Klassenpfad ausgeführt werden. Der neue Test-Build ist als Hilfsmittel für Beiträge enthalten; die vor Veröffentlichung der getesteten APK ausgeführten Tests waren direkt kompiliert/ausgeführt.

## Signaturen und Releases

Die veröffentlichte APK 0.2 ist die bereits erfolgreich getestete, signierte Binärdatei. Die quellseitige App-Implementierung ist unverändert. Ein eigener Debug-Build ist mit einem anderen Schlüssel signiert. Für parallele Entwicklerinstallationen gegebenenfalls in einer lokalen Variante eine andere applicationId verwenden, um Konflikte mit vorhandenen Installationen zu vermeiden.

Private Signaturschlüssel, Passwörter oder Zugriffsdaten niemals ins Repository hochladen. Für öffentliche Updates muss der Projektverantwortliche den Schlüssel sicher außerhalb von Git sichern. Zum Signieren einer eigenen Variante: [Android-Dokumentation](https://developer.android.com/studio/publish/app-signing).

Der ursprüngliche Release-Build wurde mit Android SDK 36, ECJ, aapt2, d8, zipalign und apksigner erzeugt; er ist nicht als bitidentisches Gradle-Rebuild zugesichert.
