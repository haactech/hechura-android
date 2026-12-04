# Hechura Android

Cliente Android del estilista de Hechura. Es el MVP nativo en Kotlin y Jetpack Compose, portado del comportamiento, los contratos y los tokens de la app iOS (`guaperrimo.ai`, rama `main`).

El paquete es `org.hechura.app`. `minSdk` 26, `targetSdk` 36. Una sola actividad, MVVM (ViewModels + servicios) y Retrofit con kotlinx.serialization en `snake_case`. La ficha de Play está en `PLAY_STORE.md`.

## Qué incluye este MVP

1. **Código de invitación.** Formato `HECH-XXXX-XXXX`. Se valida con `GET /tester` y el header `X-Invite-Code`. Si el backend responde 200, el código queda en `EncryptedSharedPreferences` (Keystore) y se manda en cada request. Un 401 en cualquier otra ruta borra el código y regresa a la puerta. Un 429 cuyo cuerpo menciona `daily session limit` o `spending limit` muestra el mismo texto que iOS.
2. **Consentimiento de la foto.** Hay que aceptar el aviso (`https://hechura.org/privacidad/`, versión `2026-12-02`) antes de abrir la cámara. Si el aviso cambia de versión, se vuelve a preguntar.
3. **Foto.** Cámara trasera con CameraX. ML Kit Pose lee el encuadre (hombros, cadera, cuello estimado, centro y quietud) y, cuando la pose se confirma quieta, cuenta 3 segundos y dispara. El botón manual sigue ahí. La subida es `POST /session/{id}/image` como JPEG multipart (`image` / `outfit.jpg`). El `session_id` lo genera el cliente, igual que en iOS, y la conversación usa el id que devuelve el servidor.
4. **Chat.** `POST /session/{id}/chat` con los turnos `image`, `button_response`, `ui_action`, `idea_selection` y `voice_response`. Se pintan los componentes de `ui` y el estado de “pensando”. Mantener el micrófono (es-MX) transcribe, pide confirmar y envía `voice_response`. También se puede escribir. La voz del estilista sale de `POST /tts` (MPEG) y, si falla, del `TextToSpeech` del teléfono en es-MX. La reproducción y la grabación piden el foco de audio y lo devuelven al terminar. Se puede saltar la voz.
5. **Looks.** Cuando el turno final trae `looks_generating`, se hace polling de `GET /session/{id}/looks` cada 4 s (8 s si falla). El decode tolera looks a medias (`pieces` ausente). Se pueden guardar en el teléfono (`saved_looks.json`), con el mismo criterio que `SavedLooksStore`: el más nuevo primero, y un look de la misma sesión y el mismo nombre reemplaza al anterior conservando lo ya comprado.
6. **Onboarding.** Tres páginas la primera vez, antes de la cámara. El botón de ayuda de la cámara las reabre en la página de colocación.
7. **Ubicación.** Antes del primer turno, si el sistema aún no preguntó, se explica para qué sirve. Si la persona acepta, se pide un fix de hasta 6 s y se manda en `location` de cada turno. El nombre del lugar se completa después, para no retrasar la foto. “Ahora no” entra al chat sin coordenadas.

La URL base es `https://api.hechura.org`. En debug se puede cambiar sin tocar código:

```properties
# local.properties (no se commitea) o -PapiBaseUrl=…
apiBaseUrl=http://10.0.2.2:8080
```

Eso solo afecta al `BuildConfig.API_BASE_URL` de debug. Release sigue apuntando a producción. No hay secretos en el repo. Cómo apuntar Sentry está en la sección de abajo.

El tema oscuro sale de `DesignSystem/Tokens.swift` y de `docs/design-system.md` (obsidiana, hueso, cognac, latón, nopal; serif para títulos, mono para números). Las cadenas por defecto son es-MX (`res/values`); inglés está en `res/values-en`.

## Cómo correrlo

Hace falta JDK 17 o 21 y el Android SDK (platform 36 y build-tools 36.0.0). `ANDROID_HOME` tiene que apuntar al SDK.

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

El APK de debug queda en `app/build/outputs/apk/debug/`. En Android Studio: abrir la raíz del repo y correr la configuración `app`.

Los tests de unidad cubren el decode tolerante de looks, el catálogo de UI generativa, el preview de estilo, el encoding de los turnos de chat, el multipart de la foto, el formato del código, la persistencia local de looks, el arranque del onboarding y la decisión de ubicación (incluido el tope de 6 s). No hace falta un emulador para eso.

CI (`.github/workflows/android.yml`) corre `assembleDebug` y los tests de unidad en cada push y pull request. Publicar en la pista interna de Play es otro paso: un tag `v*` o Run workflow. El procedimiento está en `PLAY_STORE.md`.

## Probar Sentry

Sentry arranca solo si hay un DSN. El valor no se commitea.

En la máquina, en `local.properties` (está en `.gitignore`):

```properties
sentryDsn=https://<key>@<org>.ingest.sentry.io/<project>
```

También sirven la variable de entorno `SENTRY_DSN` o `-PsentryDsn=…` al invocar Gradle. Si queda vacío, la app no inicializa el SDK.

En GitHub Actions los secrets del repo son:

| Secret | Valor |
| --- | --- |
| `SENTRY_DSN` | El DSN del proyecto, el mismo que `sentryDsn`. |
| `SENTRY_ORG` | `hechura` |
| `SENTRY_PROJECT` | `hechura-android` |
| `SENTRY_AUTH_TOKEN` | Token para subir el mapping de R8. No es el DSN. |

Un build **debug** muestra el menú «Sentry (debug)» arriba de la pantalla. «Enviar error de prueba a Sentry» manda `RuntimeException("Hechura Android Sentry test error")` con el tag `test=true` y confirma con un toast. «Forzar un crash sin capturar» cierra la app a propósito para probar el handler de crashes. Si no hay DSN, ambos avisan que falta y no envían nada. Ese menú no existe en release.

## Qué falta para la paridad con iOS

- Analítica y Sentry.
- Encuestas de dos looks, lista de compras completa y canvas generativo avanzado (cinta métrica dibujada como en iOS; aquí el slider y el total usan el control del sistema con los mismos tokens).
- Espejo con comparación antes/después, tiendas cercanas y “cómo llegar”.

## Incertidumbres del contrato

- `GET /tester` no documenta un cuerpo. Tratamos 200 como válido, 401 como código inválido y cualquier otra cosa (incluido un timeout) como inalcanzable. Un 401 de este endpoint no borra un código ya guardado.
- El JPEG se escala para que el lado largo no pase de 2000 px antes de comprimirlo al 85 %. iOS manda la foto completa a esa calidad. La resolución de captura apunta a 1080×1920.
- Un `ui_version` que no sea entero se ignora. Un `input_mode` desconocido sí tira el turno, igual que el enum de iOS.
- Los archivos locales van en camelCase, como el `JSONEncoder` de iOS sin estrategia snake_case. No se comparten con el teléfono de iOS; solo se parece el formato.
