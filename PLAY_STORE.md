# Hechura en Google Play

Ficha para la pista interna o cerrada. Este repositorio arma el Android App Bundle y el mapping de R8. No publica en Play: ese paso lo agrega otra persona, con `PLAY_SERVICE_ACCOUNT_JSON`.

## Requisito de target API

Confirmado en la guía oficial [Meet Google Play's target API level requirement](https://developer.android.com/google/play/requirements/target-sdk), actualizada el 1 de diciembre de 2026.

Desde el 31 de agosto de 2026, una app nueva o una actualización para teléfono tiene que apuntar a Android 16 (API 36) o superior. Wear OS y Android Automotive siguen en API 35; Android TV y Android XR, en API 34. Hay una prórroga posible hasta el 1 de noviembre de 2026, pero esta app no la usa.

`compileSdk` y `targetSdk` están en 36. El plugin de Android es 8.13.2 (soporta hasta API 36.1), Gradle 8.13 y build-tools 36.0.0. El job de CI instala `platforms;android-36` y `build-tools;36.0.0`.

## Cambios de comportamiento al apuntar a API 36

Revisados contra [Behavior changes: Apps targeting Android 16](https://developer.android.com/about/versions/16/behavior-changes-16):

- **Edge-to-edge.** En API 36 ya no existe el opt-out `windowOptOutEdgeToEdgeEnforcement`. `MainActivity` llama `enableEdgeToEdge` con barras oscuras del mismo obsidiana (`#171412`). El fondo llega al borde y los controles usan `safeDrawingPadding`, `statusBarsPadding` o `navigationBarsPadding`, incluida la guía de la cámara y el obturador.
- **Atrás predictivo.** `android:enableOnBackInvokedCallback` está en `true`. La app no intercepta `onBackPressed` ni `KEYCODE_BACK`; el atrás lo resuelve el dispatcher de la actividad.
- **Pantallas grandes.** En displays con ancho mínimo de 600 dp, Android 16 ignora orientación, redimensionado y relación de aspecto fijos. Esta app no declara `screenOrientation` ni un máximo de aspecto, así que no entra en modo de compatibilidad. Las pantallas de texto hacen scroll.
- **`elegantTextHeight`.** Queda ignorado. La interfaz es Compose, en español e inglés, y no usa las fuentes de UI que cubre ese atributo.
- **Fotos del sistema.** No pedimos el selector de fotos ni `READ_MEDIA_*`. La imagen sale de CameraX.

## Páginas de 16 KB

Play exige que las apps con `targetSdk` 35 o superior carguen sus librerías nativas de 64 bits con segmentos ELF alineados a 16 KB. A partir del 1 de febrero de 2027 un update que no cumpla no se puede publicar. Guía: [Support 16 KB page sizes](https://developer.android.com/guide/practices/page-sizes).

Se midió el AAB de `bundleRelease` con `readelf -lW` (alineación `p_align` de cada segmento `LOAD`):

| Librería | De dónde sale | arm64-v8a | x86_64 | 32 bits |
| --- | --- | --- | --- | --- |
| `libimage_processing_util_jni.so` | CameraX 1.4.1 | `0x4000` | `0x4000` | `0x4000` |
| `libsurface_util_jni.so` | CameraX 1.4.1 | `0x4000` | `0x4000` | `0x4000` |
| `libxeno_native.so` | ML Kit Pose `18.0.0-beta5` | `0x4000` | `0x4000` | `0x1000` |
| `libandroidx.graphics.path.so` | AndroidX Graphics | `0x4000` | `0x4000` | `0x4000` |
| `libsentry.so`, `libsentry-android.so` | Sentry Android 8.67.0 | `0x4000` | `0x4000` | `0x4000` |

`0x4000` son 16 KB. En arm64-v8a y x86_64, que es lo que Play revisa, todas quedan alineadas. `libxeno_native.so` en armeabi-v7a y x86 sigue en 4 KB; las páginas de 16 KB son de dispositivos de 64 bits, así que no se subió CameraX ni ML Kit. Pose `18.0.0-beta5` es la última versión publicada de `com.google.mlkit:pose-detection`.

El bundle de esta medición se generó sin firma (no había secretos en la máquina). La firma no cambia el alineado de las `.so`.

## Firma: Play App Signing y clave de subida

La app usa [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756). Google guarda la clave de firma de la app. Nosotros solo custodiamos la clave de subida (upload key). No hay keystore en el repositorio.

Gradle lee estas variables. En GitHub Actions son secrets del mismo nombre:

| Secret | Uso |
| --- | --- |
| `HECHURA_UPLOAD_KEYSTORE_BASE64` | Keystore de subida, en base64. CI lo decodifica a un archivo temporal (`$RUNNER_TEMP/hechura-upload.keystore`) y Gradle lo usa. |
| `HECHURA_UPLOAD_KEYSTORE_PASSWORD` | Contraseña del keystore. |
| `HECHURA_UPLOAD_KEY_ALIAS` | Alias de la clave de subida. |
| `HECHURA_UPLOAD_KEY_PASSWORD` | Contraseña de esa clave. |

Si falta cualquiera, o si el base64 no se puede decodificar, `bundleRelease` sigue y produce un AAB sin firmar. El job no falla.

El job `release` sube dos artefactos: el AAB (`app/build/outputs/bundle/release/*.aab`) y el mapping de R8 (`app/build/outputs/mapping/release/mapping.txt`). No hay un paso que suba el bundle a Play.

`PLAY_SERVICE_ACCOUNT_JSON` no lo usa este workflow. Quien publique después lo necesita para la API de Play Console.

## Sentry, aparte de Play

Opcional, y no bloquea el bundle:

| Secret | Uso |
| --- | --- |
| `SENTRY_DSN` | Se hornea en `BuildConfig` del binario. Vacío = la app no inicializa Sentry. |
| `SENTRY_AUTH_TOKEN` | Junto con los dos de abajo, sube el mapping de R8 a Sentry durante el build. |
| `SENTRY_ORG` | Organización de Sentry. |
| `SENTRY_PROJECT` | Proyecto de Sentry. |

Sin el token, la subida del mapping no corre y el build igual termina. El artefacto `r8-mapping` se guarda en GitHub de todas formas.

## Data safety

Política de privacidad: https://hechura.org/privacidad/ (versión de consentimiento `2026-12-02`).

| Dato | ¿Se recoge? | Para qué | ¿Se comparte? |
| --- | --- | --- | --- |
| Cámara | Sí, en uso | Foto del outfit. No hay galería ni `READ_MEDIA`. | Se sube como JPEG a `POST /session/{id}/image` en `https://api.hechura.org`. |
| Micrófono | Sí, en uso | Dictado es-MX (SpeechRecognizer del teléfono). El audio no se manda; se manda el texto confirmado como `voice_response`. | El transcript va en el chat de la sesión. |
| Ubicación precisa y aproximada | Sí, opcional | Un fix de hasta 6 s en el primer turno, si la persona acepta. “Ahora no” sigue sin coordenadas. | `location` (`lat`, `lng`, etiqueta) en `POST /session/{id}/chat`. |
| Fotos | La foto tomada, no la biblioteca | La misma imagen de la cámara. | El mismo upload. No se pide acceso a las fotos del teléfono. |

No hay cuenta de Play para el usuario final: el acceso de la pista es el código `HECH-XXXX-XXXX`.

## Pista

Internal o closed testing. Quien no tenga código de invitación no pasa de la puerta, aunque instale el APK. Los looks de una votación solo los ve quien tenga el link, y el link deja de servir a los 3 días.
