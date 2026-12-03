# Hechura en Google Play

Ficha para la pista interna. Este repositorio arma el Android App Bundle, el mapping de R8 y, cuando se publica, los símbolos nativos. El job `publish` los sube a la pista `internal` con estado `completed`. Eso solo corre al crear un tag `v*` (por ejemplo `v0.2.0`) o al lanzar el workflow `android` a mano. Un push normal, un pull request y un pull request de un fork no publican.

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

Si falta cualquiera, o si el base64 no se puede decodificar, `bundleRelease` sigue y produce un AAB sin firmar. El job no falla. En una publicación (tag o ejecución manual) sí falla: Play no acepta un AAB sin la clave de subida.

El job `release` sube el AAB (`app/build/outputs/bundle/release/*.aab`) y el mapping de R8 (`app/build/outputs/mapping/release/mapping.txt`) en cada corrida. En una publicación también sube `native-debug-symbols.zip`. El job `publish` los manda a Play.

## Publicar en la pista interna

Hace falta que `check` y `release` terminen bien. `publish` usa [r0adkll/upload-google-play@v1](https://github.com/r0adkll/upload-google-play) con `tracks: internal` y `status: completed`. No hay fracción de usuarios: `completed` llega a todos los testers de esa pista. La cuenta de servicio solo puede publicar en pistas de prueba de esta app.

La primera subida, hecha a mano, es `versionCode` 1 y `versionName` `0.1.0`, con Play App Signing (clave generada por Google). Play rechaza otro archivo cuyo `versionCode` no sea mayor.

### Cómo se numera

En local y en CI normal (push o pull request) el binario sigue en `versionCode` 1 y `versionName` `0.1.0`. Compilar no pide secretos.

En una publicación el `versionCode` es `github.run_number + 1`. `run_number` cuenta cada corrida de `.github/workflows/android.yml`: pushes, pull requests y publicaciones. El `+ 1` deja el primer valor posible en 2, por encima del 1 que ya está en la pista. Una corrida nueva siempre saca un código mayor que una publicación anterior de este workflow. Reejecutar la misma corrida reutiliza el código; si la primera sí llegó a Play, la segunda la rechaza. Para otro código hace falta un tag nuevo u otra ejecución manual.

El `versionName` es lo que ve el tester:

| Disparo | versionName |
| --- | --- |
| Tag `v0.2.0` | `0.2.0` (se quita una sola `v` inicial) |
| Tag `v1.2.3-rc.1` | `1.2.3-rc.1` |
| Ejecución manual con el input `version_name` | ese texto |
| Ejecución manual sin input | `0.1.<versionCode>` |

El tag tiene que ser `v` seguida de un dígito (`v0.2.0`, `v1`). `vanilla` o `V0.2.0` no publican. El nombre mide entre 1 y 50 caracteres y solo usa letras, dígitos, `.`, `+`, `_` y `-`.

`versionCode` y `versionName` no van atados. El tag `v0.2.0` puede salir con `versionCode` 41 si esa corrida es la número 40.

Para armar un bundle con otro número en local, sin publicarlo:

```bash
./gradlew bundleRelease -PhechuraVersionCode=42 -PhechuraVersionName=0.2.0
```

Sin esas propiedades, y sin `HECHURA_VERSION_CODE` / `HECHURA_VERSION_NAME`, el default sigue en 1 / `0.1.0`.

### Con un tag

En el commit que se quiere publicar, en `haactech/hechura-android` (un fork no tiene los secrets y el job no se habilita):

```bash
git tag v0.2.0
git push origin v0.2.0
```

Eso corre `check`, `release` y `publish`. El AAB de esa corrida lleva el `versionCode` de arriba y el `versionName` del tag.

### A mano

En GitHub: Actions → `android` → Run workflow. Elige la rama. Si quieres un `versionName` distinto de `0.1.<versionCode>`, llénalo. Run workflow. Misma secuencia de jobs. Hace falta permiso de escritura en este repositorio.

Dos publicaciones no suben a la vez: el workflow las encola. El `versionCode` sigue el número de la corrida.

No subas en paralelo, desde Android Studio o la consola, un `versionCode` más alto que el de la próxima corrida. Play se queda con el mayor, y la corrida de CI quedaría por debajo y sería rechazada.

### Qué se sube

- El AAB firmado con la clave de subida.
- `mapping.txt` de R8, para las trazas ofuscadas.
- `native-debug-symbols.zip`, para las trazas nativas. El release de una publicación pone `ndk.debugSymbolLevel` en `SYMBOL_TABLE` e instala el NDK `27.0.12077973` (el default de Android Gradle Plugin 8.13, `hechuraNdkVersion` en `gradle.properties`). Ese NDK solo se instala al publicar: un `bundleRelease` sin él sigue terminando, y el AAB de CI normal no lleva símbolos. Con el NDK, AGP mete los `.sym` en el AAB en `BUNDLE-METADATA/com.android.tools.build.debugsymbols/<abi>/`. Play los lee del bundle. El workflow además zipea esos `.sym` y el action los manda como `debugSymbols`. No hace falta el `native-debug-symbols.zip` que AGP solo escribe para un APK. CameraX, Graphics Path y Sentry ya vienen sin metadata nativa: Gradle avisa `native debug metadata has already been stripped`. ML Kit Pose sí deja `libxeno_native.so.sym` (unos 15–20 MB por ABI, metadata que no se instala en el teléfono). Play solo simboliza esa librería.

`HECHURA_NATIVE_DEBUG_SYMBOLS=true` enciende ese `debugSymbolLevel` y exige `versionCode` mayor que 1. El workflow lo exporta solo al publicar.

### Secrets

Ningún secreto ni el keystore se commitean. El DSN de Sentry, si está definido, sí queda dentro del binario; la clave de Play no.

| Secret | Quién lo lee | Uso |
| --- | --- | --- |
| `HECHURA_UPLOAD_KEYSTORE_BASE64` | `release` | Keystore de subida, en base64. CI lo decodifica a `$RUNNER_TEMP/hechura-upload.keystore`. |
| `HECHURA_UPLOAD_KEYSTORE_PASSWORD` | `release` | Contraseña del keystore. |
| `HECHURA_UPLOAD_KEY_ALIAS` | `release` | Alias de la clave de subida. |
| `HECHURA_UPLOAD_KEY_PASSWORD` | `release` | Contraseña de esa clave. |
| `PLAY_SERVICE_ACCOUNT_JSON` | `publish` | JSON de la cuenta de servicio, con permiso de publicar en pistas de prueba de `org.hechura.app`. El action lo recibe como `serviceAccountJsonPlainText`. |
| `SENTRY_DSN` | `release` | Se hornea en `BuildConfig`. Vacío = la app no inicializa Sentry. |
| `SENTRY_AUTH_TOKEN` | `release` | Con los dos de abajo, sube el mapping de R8 a Sentry durante el build. |
| `SENTRY_ORG` | `release` | Organización de Sentry. |
| `SENTRY_PROJECT` | `release` | Proyecto de Sentry. |

Sin el token de Sentry el build igual termina. El artefacto `r8-mapping` se guarda en GitHub y, en una publicación, también va a Play.

## Sentry, aparte de Play

Opcional, y no bloquea el bundle. Los cuatro secrets están en la tabla de arriba. Sin `SENTRY_AUTH_TOKEN`, `SENTRY_ORG` y `SENTRY_PROJECT` juntos, la subida del mapping a Sentry no corre y el build igual termina.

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

El workflow publica en internal testing. Closed testing sigue siendo un paso de consola, si más adelante hace falta. Quien no tenga código de invitación no pasa de la puerta, aunque instale el APK. Los looks de una votación solo los ve quien tenga el link, y el link deja de servir a los 3 días.
