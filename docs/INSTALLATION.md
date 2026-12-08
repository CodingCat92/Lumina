# GitHub, build, installazione e aggiornamenti

## Repository

Il repository previsto è `https://github.com/CodingCat92/Lumina`. Per una copia personale: creare un repository vuoto, clonare o copiare i file senza `local.properties`, cartelle build, chiavi o credenziali; impostare il remote e fare push. Non commettere dati reali di studenti.

```sh
git init -b main
git add .
git commit -m "Initialize Lumina"
git remote add origin https://github.com/OWNER/Lumina.git
git push -u origin main
```

Se `.github/workflows/android.yml` è presente e Actions abilitato, il push avvia build e test. Controllare l’esito di entrambi i job. Gli artefatti si scaricano dal dettaglio dell’esecuzione, non dalla scheda Code.

## Android Studio / Gradle

JDK 17; SDK platform 36 e build-tools 35.0.0. Aprire la radice con Android Studio compatibile con AGP 8.13.2, impostare Gradle JDK 17, sincronizzare. `local.properties` contiene soltanto il percorso SDK locale ed è escluso da Git.

```sh
./gradlew :domain:test :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assembleDebug
./gradlew :app:connectedDebugAndroidTest  # emulatore/dispositivo collegato, installazione pulita per onboarding
```

Il primo build e il primo test Robolectric scaricano dipendenze; le esecuzioni successive possono usare la cache. Nessun servizio online serve all’app installata.

## APK di release

Non è inclusa una chiave release. In Android Studio usare **Build → Generate Signed App Bundle or APK → APK → Create new keystore** e conservare chiave e password fuori dal repository, con backup sicuro. Usare sempre la stessa chiave negli aggiornamenti. Non condividere il keystore con gli alunni.

Da terminale, generare un APK release non firmato, allinearlo e firmarlo con gli strumenti SDK; lasciare che `apksigner` richieda la password, senza inserirla nella cronologia del terminale:

```sh
./gradlew :app:assembleRelease
zipalign -p -f 4 app/build/outputs/apk/release/app-release-unsigned.apk lumina-aligned.apk
apksigner sign --ks /percorso/privato/lumina-release.jks --out Lumina-release.apk lumina-aligned.apk
apksigner verify --verbose --print-certs Lumina-release.apk
```

Una release deve completare prima i criteri della Fase V. L’APK alpha debug serve al collaudo.

## Tablet

Android 8.0 o superiore. Con ADB: `adb install -r file.apk`. Senza ADB: trasferire il file al tablet, aprirlo e autorizzare la fonte. Configurare il PIN e il primo profilo. L’app non chiede permessi per accedere indiscriminatamente ai file.

## Aggiornamenti senza perdita dei dati

1. Dall’Officina creare un backup completo cifrato e verificarne la conservazione.
2. Usare APK con identico applicationId, stessa firma e versionCode crescente.
3. Installare con `-r` oppure aprire il nuovo APK; non disinstallare prima.
4. Verificare PIN, profili e progressi dopo l’aggiornamento.
5. Per modifiche schema aggiungere e testare migrazioni Room, conservando lo storico.

Gli APK debug dei runner CI possono usare firme differenti: non sostituiscono una distribuzione release con firma stabile. In caso di `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, non cancellare i dati per risolvere senza aver prima esportato un backup utilizzabile.
