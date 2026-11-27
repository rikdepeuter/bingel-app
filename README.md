# Bingel-app

Een eenvoudige Android-app rond [Bingel](https://www.bingel.be), voor de kinderen op de tablet.

- Opent rechtstreeks de inlogpagina voor leerlingen.
- Geen adresbalk; enkel Bingel (en de inlogdiensten die Bingel gebruikt) is toegelaten.
  Andere links worden geblokkeerd met een melding.
- Terug-knop gaat terug in Bingel; op de eerste pagina twee keer drukken om af te sluiten.
- Login blijft bewaard, uploads en downloads werken, altijd liggend (beide richtingen).

## Bouwen

Vereist JDK 17+ (`JAVA_HOME`) en de Android SDK (`ANDROID_HOME`) met `platforms;android-37.0`.
Ontbrekende build-tools haalt Gradle zelf op.

```
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # unit tests
```

Installeren op de tablet (USB-debugging aan):

```
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Release-build

Maak (eenmalig) een keystore aan en een `keystore.properties` in de root van het project
(staat in `.gitignore`):

```
storeFile=C:/pad/naar/bingel-release.jks
storePassword=...
keyAlias=bingel
keyPassword=...
```

```
keytool -genkeypair -v -keystore bingel-release.jks -alias bingel -keyalg RSA -keysize 2048 -validity 10000
./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
```

## Toegelaten domeinen

Zie `AllowedHosts.kt`. Werkt een login- of andere pagina niet omdat ze geblokkeerd wordt, dan
staat de geblokkeerde URL in logcat (`adb logcat -s BingelApp`); voeg het domein daar toe.
