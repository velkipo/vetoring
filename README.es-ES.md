<div align="right">

[English](README.md) · [Español (España)](README.es-ES.md)

</div>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="branding/svg/vetoring-logo-mark-horizontal-negative.svg" />
    <source media="(prefers-color-scheme: light)" srcset="branding/svg/vetoring-logo-mark-horizontal-positive.svg" />
    <img src="branding/svg/vetoring-logo-mark-horizontal-negative.svg" alt="VetoRing" width="320" />
  </picture>
</p>

<div align="center">

### Filtro de llamadas 100 % offline para Android con reglas independientes por SIM y eSIM

Sin acceso a internet · No lee el registro de llamadas · Sin publicidad · Sin
suscripciones · Software libre (GPL-3.0)

[Official Website](https://vetoring.app/) · [Privacy Policy](PRIVACY.md) · [Web
Privacy Policy](https://vetoring.app/privacy) · [GPL-3.0 License](LICENSE) ·
[Translate on Weblate](https://hosted.weblate.org/projects/vetoring/)

</div>

---

## Funciones principales

- **Privacidad 100 % offline por diseño:** VetoRing no declara el permiso
  `android.permission.INTERNET`, mantiene `android:allowBackup="false"` y no
  incluye anuncios, analíticas, cuentas ni nube.
- **Filtrado nativo (`CallScreeningService`):** evalúa las llamadas entrantes
  antes de que suene el teléfono sin sustituir tu app habitual de Teléfono y sin
  pedir acceso a `READ_CALL_LOG`.
- **Gestión independiente Multi-SIM y eSIM:** configura una regla **Global** o
  reglas y listas negra/blanca separadas para **SIM 1**, **SIM 2** y perfiles
  **eSIM** (`subscriptionId`).
- **Modos flexibles y acción al bloquear:**
  - Bloquea números ocultos, números o patrones de la lista negra, todas las
    llamadas o desconocidos (exceptuando Contactos y/o Lista blanca).
  - Elige entre **Rechazar llamada** o **Silenciar llamada** (con aviso discreto
    opcional).
- **Excepción por llamada repetida:** permite llamadas urgentes si el mismo
  número insiste (`2.ª` a `10.ª` llamada) dentro de una ventana configurable
  `MM:SS`.
- **Horarios múltiples y modo invertido:** activa el filtro solo en determinados
  días y franjas horarias, o invierte la regla para *no filtrar* dentro de ese
  horario (incluidos tramos nocturnos).
- **Asistente de patrones y probador en vivo:** reglas por **Número exacto**
  (cubre automáticamente el formato nacional y con prefijo internacional),
  **Empieza por**, **Termina en**, **Contiene** o **Comodines (`*` y `?`)**, con
  **Probador en vivo** y **Simulador de reglas** sin llamar.
- **Historial local con filtros y copias JSON:** busca por nombre, número o
  dígitos, filtra por SIM o resultado, añade o quita reglas con un toque,
  configura la retención (`7 días` a `Ilimitado`) y exporta/importa copias
  locales en JSON mediante SAF.
- **Interfaz Material 3 Expressive:** sigue automáticamente el modo Claro y
  Oscuro del sistema, con **VetoRing Coral** por defecto, **Color dinámico
  (Material You)** opcional y selector de idioma propio en Ajustes.

---

## Capturas de pantalla

<table>
  <tr>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="190" alt="Rules Dark" /><br /><sub><b>Rules &amp; Multi-SIM</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="190" alt="Repeat Call &amp; Schedules" /><br /><sub><b>Repeat Call &amp; Schedules</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="190" alt="Pattern Live Tester" /><br /><sub><b>Pattern Builder &amp; Live Tester</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="190" alt="Call History" /><br /><sub><b>Call History</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="190" alt="Whitelist &amp; Blacklist" /><br /><sub><b>Blacklist &amp; Whitelist</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="190" alt="Settings" /><br /><sub><b>Settings &amp; Appearance</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/7.png" width="190" alt="Rule Simulator" /><br /><sub><b>Offline Rule Simulator</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/8.png" width="190" alt="Onboarding" /><br /><sub><b>Guided Onboarding</b></sub></td>
  </tr>
</table>

---

## Modelo de permisos mínimos

Solo es obligatorio el rol de identificador y filtro de llamadas. El resto son
opcionales y se solicitan bajo demanda tras explicar su uso:

| Permiso / Rol                             |   ¿Obligatorio?   | Finalidad                                                                                                                                                                                                         |
| ----------------------------------------- | :---------------: | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`RoleManager.ROLE_CALL_SCREENING`**     |        Sí         | Permite que Android consulte a VetoRing antes de hacer sonar una llamada entrante.                                                                                                                                |
| `READ_PHONE_STATE` y `READ_PHONE_NUMBERS` |     Opcional      | Detecta las tarjetas SIM activas, operadoras y perfiles eSIM para reglas independientes.                                                                                                                          |
| `READ_CONTACTS`                           |     Opcional      | Comprueba la excepción *«No bloquear a mis contactos»* e importa números desde tu agenda. *(En Android 11+, si no se concede, el sistema no envía las llamadas de contactos guardados a `CallScreeningService`.)* |
| `POST_NOTIFICATIONS` *(Android 13+)*      |     Opcional      | Muestra notificaciones discretas al bloquear o silenciar una llamada.                                                                                                                                             |
| `INTERNET` / `READ_CALL_LOG`              | **Nunca se usan** | Omitidos por completo de `AndroidManifest.xml`.                                                                                                                                                                   |

---

## Compilación y pruebas en local

- **Requisitos:** Android 11+ (`minSdk = 30`, `compileSdk = 35`,
  `targetSdk = 35`), **OpenJDK 17** y Android SDK (`platforms;android-35`,
  `build-tools;35.0.0`).
- Clona el repositorio y configura `local.properties` (o `ANDROID_HOME`)
  apuntando a tu Android SDK:

```bash
# Run unit tests and build debug APK
./gradlew testDebugUnitTest assembleDebug

# Build release APK & AAB (unsigned if keystore.properties is absent)
./gradlew assembleRelease bundleRelease
```

Si no existe `keystore.properties` en la raíz, Gradle compila igualmente
artefactos `release` limpios sin firmar, listos para verificación local, CI o
compilación reproducible.

---

## Traducciones y colaboración

[![Translation
Status](https://hosted.weblate.org/widget/vetoring/vetoring-app/svg-badge.svg)](https://hosted.weblate.org/projects/vetoring/)

Community translations are welcome! VetoRing uses [**Hosted
Weblate**](https://hosted.weblate.org/projects/vetoring/) for continuous
localization (see [`docs/WEBLATE.md`](docs/WEBLATE.md) for component setup and
validation):

- **Textos de la app:** `app/src/main/res/values/strings.xml` (base en inglés),
  `app/src/main/res/values-<idioma>/strings.xml` y
  `app/src/main/res/xml/locales_config.xml`.
- **Metadatos de tienda:** `fastlane/metadata/android/<idioma>/` (`title.txt`,
  `short_description.txt`, `full_description.txt`, `changelogs/`).
- **Traducciones del README:** `README.md` (base en inglés) y
  `README.<idioma>.md` en la raíz (por ejemplo, este archivo
  [`README.es-ES.md`](README.es-ES.md)).

Para mantener coherencia en toda la interfaz, redacta siempre en **lenguaje
neutro, inclusivo y sin presuponer el género de la persona que usa el
teléfono**.

---

## Documentación, privacidad y licencia

- **Guía de localización / Weblate:** [`docs/WEBLATE.md`](docs/WEBLATE.md)
- **Política de privacidad:** [`PRIVACY.md`](PRIVACY.md) ·
  [`https://vetoring.app/privacy`](https://vetoring.app/privacy)
- **Licencia:** [`LICENSE`](LICENSE) (GNU GPL-3.0)
- **Web oficial y contacto:** [`https://vetoring.app/`](https://vetoring.app/) ·
  `hello@velkipo.dev`
