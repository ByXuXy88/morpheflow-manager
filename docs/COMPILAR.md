# Compilar y probar

Requisitos: JDK 21, SDK Android 36 y Build Tools 36.0.0. El wrapper fija Gradle 8.13 y verifica la huella de su distribución. Configura ANDROID_HOME o tu local.properties local; no lo subas.

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:lintDebug :app:lintRelease
python3 scripts/check-public-source.py
```

assembleRelease genera una APK sin firma. La clave oficial de distribución no está incluida ni configurada en el proyecto o CI. El proceso privado de publicación aplica la firma y prueba de continuidad descritas en [Firma](FIRMA.md). Usa tu propia firma para tus distribuciones; cambiarla impide actualizar sobre otra firma.

## Pruebas Android

scripts/Test-Pc.ps1 acepta solo un serial emulator-* y ejecuta nueve suites con fixtures. Usa un emulador desechable con Android 13 o posterior para estas pruebas; algunas comprobaciones de interfaz y navegación dependen de APIs recientes.

```powershell
./scripts/Test-Pc.ps1 -Adb adb -Serial emulator-5554
```

La suite general portable no necesita una cuenta ni consultar el repositorio de una persona. Algunas pruebas abren pantallas y restauran sus fixtures. El paquete androidTest incluye una clave ficticia, synthetic-signing.p12, con contraseña pública fixture-only. No se usa para firmar la app ni se incluye en el APK principal.

## Plantilla del motor

app/src/main/assets/engine-starter.zip contiene una lista permitida de código de automatización, pruebas y licencias, sin perfiles de usuarios. scripts/Package-Engine.py la regenera desde una copia del motor; docs/engine-starter.json registra sus huellas. El análisis público comprueba también el contenido del ZIP.
