# DuxmanLedNext Hub — App Nativa Android (Kotlin + Jetpack Compose)

Aplicación nativa Android para gestionar tus dispositivos **ESP32** en la red local Wi-Fi:
- **Sin restricciones CORS ni Mixed Content**: comunicación HTTP directa (`HttpURLConnection` + `usesCleartextTraffic="true"`) contra `http://192.168.x.x` y nombres `.local`.
- **Visor WebView nativo integrado**: abre la página web de configuración de cada ESP32 dentro de la propia app (o en el navegador externo con un toque).
- **Autodescubrimiento mDNS nativo (`NsdManager`)** para servicios `_http._tcp.` + **Escáner IP por subred**.
- **Encendido / Apagado** (individual y en lote) compatible con endpoints REST JSON, rutas GET simples (`/on`, `/off`), query params (`/relay?state=1|0`) o rutas personalizadas.
- **Estado actual y telemetría** en tiempo real (En línea / Sin conexión, Encendido / Apagado, RSSI, temperatura, tiempo activo) + **Modo Demo**.

## Cómo compilar el APK

1. Abre la carpeta `esp32-hub-android` en **Android Studio** (Meerkat o superior) con el **Android SDK (API 35)** instalado.
2. Espera a que Gradle sincronice las dependencias (o genera el wrapper con `gradle wrapper` si compilas por terminal).
3. Para generar el APK de depuración:
   - Desde Android Studio: **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
   - Por línea de comandos (con `ANDROID_HOME` configurado):
     ```bash
     ./gradlew assembleDebug
     ```
   El APK quedará en `app/build/outputs/apk/debug/app-debug.apk`.
4. Instala en tu móvil Android por USB (`adb install app/build/outputs/apk/debug/app-debug.apk`) o copiando el APK al teléfono.
