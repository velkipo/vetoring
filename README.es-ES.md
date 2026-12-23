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

Sin acceso a internet · No lee el registro de llamadas · Sin publicidad · Sin suscripciones · Software libre (GPL-3.0)

[Web oficial](https://vetoring.app/) · [Política de privacidad](PRIVACY.md) · [Privacidad en la web](https://vetoring.app/privacy) · [Licencia GPL-3.0](LICENSE) · [Traducir en Weblate](https://hosted.weblate.org/projects/vetoring/)

</div>

---

## Funciones principales

- **Privacidad 100 % offline por diseño:** VetoRing no declara el permiso `android.permission.INTERNET`, mantiene `android:allowBackup="false"` y no incluye anuncios, analíticas, cuentas ni nube.
- **Filtrado nativo (`CallScreeningService`):** evalúa las llamadas entrantes antes de que suene el teléfono sin sustituir tu app habitual de Teléfono y sin pedir acceso a `READ_CALL_LOG`.
- **Gestión independiente Multi-SIM y eSIM:** configura una regla **Global** o reglas y listas negra/blanca separadas para **SIM 1**, **SIM 2** y perfiles **eSIM** (`subscriptionId`).
- **Modos flexibles y acción al bloquear:**
  - Bloquea números ocultos, números o patrones de la lista negra, todas las llamadas o desconocidos (exceptuando Contactos y/o Lista blanca).
  - Elige entre **Rechazar llamada** o **Silenciar llamada** (con aviso discreto opcional).
- **Excepción por llamada repetida:** permite llamadas urgentes si el mismo número insiste (`2.ª` a `10.ª` llamada) dentro de una ventana configurable `MM:SS`.
- **Horarios múltiples y modo invertido:** activa el filtro solo en determinados días y franjas horarias, o invierte la regla para *no filtrar* dentro de ese horario (incluidos tramos nocturnos).
- **Asistente de patrones y probador en vivo:** reglas por **Número exacto** (cubre automáticamente el formato nacional y con prefijo internacional), **Empieza por**, **Termina en**, **Contiene** o **Comodines (`*` y `?`)**, con **Probador en vivo** y **Simulador de reglas** sin llamar.
- **Historial local con filtros y copias JSON:** busca por nombre, número o dígitos, filtra por SIM o resultado, añade o quita reglas con un toque, configura la retención (`7 días` a `Ilimitado`) y exporta/importa copias locales en JSON mediante SAF.
- **Interfaz Material 3 Expressive:** sigue automáticamente el modo Claro y Oscuro del sistema, con **VetoRing Coral** por defecto, **Color dinámico (Material You)** opcional y selector de idioma propio en Ajustes.

---

## Capturas de pantalla

<table>
  <tr>
    <td align="center"><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/1.png" width="190" alt="Reglas Oscuro" /><br /><sub><b>Reglas y Multi-SIM</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/2.png" width="190" alt="Repetición y Horarios" /><br /><sub><b>Repetición y Horarios</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/3.png" width="190" alt="Probador en vivo" /><br /><sub><b>Patrones y Probador en vivo</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/4.png" width="190" alt="Historial" /><br /><sub><b>Historial de llamadas</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/5.png" width="190" alt="Listas Negra y Blanca" /><br /><sub><b>Listas Negra y Blanca</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/6.png" width="190" alt="Ajustes" /><br /><sub><b>Ajustes y Apariencia</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/7.png" width="190" alt="Simulador de reglas" /><br /><sub><b>Simulador offline</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/8.png" width="190" alt="Asistente inicial" /><br /><sub><b>Asistente de bienvenida</b></sub></td>
  </tr>
</table>

---

## Modelo de permisos mínimos

Solo es obligatorio el rol de identificador y filtro de llamadas. El resto son opcionales y se solicitan bajo demanda tras explicar su uso:

| Permiso / Rol | ¿Obligatorio? | Finalidad |
| :--- | :---: | :--- |
| **`RoleManager.ROLE_CALL_SCREENING`** | Sí | Permite que Android consulte a VetoRing antes de hacer sonar una llamada entrante. |
| `READ_PHONE_STATE` y `READ_PHONE_NUMBERS` | Opcional | Detecta las tarjetas SIM activas, operadoras y perfiles eSIM para reglas independientes. |
| `READ_CONTACTS` | Opcional | Comprueba la excepción *«No bloquear a mis contactos»* e importa números desde tu agenda. *(En Android 11+, si no se concede, el sistema no envía las llamadas de contactos guardados a `CallScreeningService`.)* |
| `POST_NOTIFICATIONS` *(Android 13+)* | Opcional | Muestra notificaciones discretas al bloquear o silenciar una llamada. |
| `INTERNET` / `READ_CALL_LOG` | **Nunca se usan** | Omitidos por completo de `AndroidManifest.xml`. |

---

## Compilación y pruebas en local

- **Requisitos:** Android 11+ (`minSdk = 30`, `compileSdk = 36`, `targetSdk = 36`), **OpenJDK 17** y Android SDK (`platforms;android-36`).
- Clona el repositorio y configura `local.properties` (o `ANDROID_HOME`) apuntando a tu Android SDK:

```bash
# Ejecutar tests unitarios y compilar APK debug
./gradlew testDebugUnitTest assembleDebug

# Compilar APK y AAB release (sin firma si no existe keystore.properties)
./gradlew assembleRelease bundleRelease
```

Si no existe `keystore.properties` en la raíz, Gradle compila igualmente artefactos `release` limpios sin firmar, listos para verificación local, CI o compilación reproducible.

---

## Traducciones y colaboración

[![Estado de traducción](https://hosted.weblate.org/widget/vetoring/app/svg-badge.svg)](https://hosted.weblate.org/projects/vetoring/)

Las traducciones comunitarias son bienvenidas. VetoRing utiliza [**Hosted Weblate**](https://hosted.weblate.org/projects/vetoring/) para la localización continua de la app y las fichas de tienda (consulta la guía de configuración y revisión en [`docs/WEBLATE.md`](docs/WEBLATE.md)):

- **Textos de la app (Weblate):** `app/src/main/res/values/strings.xml` (base en inglés), `app/src/main/res/values-<idioma>/strings.xml` y `app/src/main/res/xml/locales_config.xml`.
- **Metadatos de tienda (Weblate):** `fastlane/metadata/android/<idioma>/` (`title.txt`, `short_description.txt`, `full_description.txt`, `changelogs/`).
- **Traducciones del README (vía Git / PR):** `README.md` (base en inglés) y `README.<idioma>.md` en la raíz (por ejemplo, este archivo [`README.es-ES.md`](README.es-ES.md)).

Para mantener coherencia en toda la interfaz, redacta siempre en **lenguaje neutro, inclusivo y sin presuponer el género de la persona que usa el teléfono**.

---

## Distribución abierta, accesibilidad y estándares

- **Keep Android Open:** VetoRing apoya la distribución abierta en Android y la libertad de instalar software desde fuentes independientes. Más información en [keepandroidopen.org](https://keepandroidopen.org/).
- **Distribución abierta (`DMA`):** VetoRing se distribuye con APKs reproducibles (sin metadatos cifrados de Google) en GitHub Releases y F-Droid además de Google Play, sin bloqueos del instalador.
- **Accesibilidad:** diseñada buscando el máximo nivel práctico de accesibilidad universal, alineándose voluntariamente con la norma europea **UNE-EN 301 549**, el **Acta Europea de Accesibilidad (`EAA`, Directiva `2019/882` / Ley `11/2023`)**, **WCAG 2.2 AA/AAA** y las guías **W3C COGA**.
- **Seguridad y alineación voluntaria con `CRA`:** aunque el software libre no comercial está exento de obligaciones mercantiles bajo la **Ley de Ciberresiliencia Europea (`CRA`, Reglamento (UE) `2024/2847`)**, VetoRing adopta voluntariamente sus buenas prácticas técnicas (seguridad por diseño, permisos mínimos offline, sumas SHA-256, binarios firmados y reporte privado de vulnerabilidades).

---

## Documentación, privacidad y licencia

- **Registro de cambios:** [`CHANGELOG.md`](CHANGELOG.md)
- **Guía de localización / Weblate:** [`docs/WEBLATE.md`](docs/WEBLATE.md)
- **Política de privacidad:** [`PRIVACY.md`](PRIVACY.md) · [`https://vetoring.app/privacy`](https://vetoring.app/privacy)
- **Licencia:** [`LICENSE`](LICENSE) (GNU GPL-3.0)
- **Web oficial y contacto:** [`https://vetoring.app/`](https://vetoring.app/) · `hello@velkipo.dev`

---

*Esta es una traducción del documento original en inglés ([`README.md`](README.md)). En caso de discrepancia o duda, prevalece la versión en inglés.*
