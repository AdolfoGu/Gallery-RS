<div align="center">
  <img src="docs/assets/lumen-horizon.svg" width="96" height="96" alt="LUMEN Horizon">
  <h1>LUMEN · Gallery RS</h1>
  <p><strong>Una galería Android local, rápida y sin cuentas.</strong></p>
  <p>
    <a href="https://github.com/AdolfoGu/Gallery-RS/releases/latest"><img src="https://img.shields.io/github/v/release/AdolfoGu/Gallery-RS?label=version&amp;color=6366F1" alt="Latest release"></a>
    <img src="https://img.shields.io/badge/Android-10%2B-3DDC84" alt="Android 10+">
    <img src="https://img.shields.io/badge/core-Rust-orange" alt="Rust">
    <img src="https://img.shields.io/badge/privacy-local%20only-16a34a" alt="Local only">
    <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT license"></a>
  </p>
  <p><a href="https://github.com/AdolfoGu/Gallery-RS/releases/latest"><img src="https://img.shields.io/badge/Descargar-%C3%BAltimo%20release-6366F1?style=for-the-badge&amp;logo=github&amp;logoColor=white" alt="Descargar último release"></a></p>
  <p><a href="https://github.com/AdolfoGu/Gallery-RS/releases">Releases</a> · <a href="docs/SECURITY.md">Security</a> · <a href="docs/PERFORMANCE.md">Performance</a> · <a href="CHANGELOG.md">Changelog</a></p>
</div>

## Qué hace

Gallery RS combina un núcleo **Rust** con una interfaz nativa Android **Java/JNI**, diseñada para gestionar fotografías y videos sin publicidad, servicios en la nube ni permiso INTERNET. Proyecto independiente de QuickPic.

> **Versión:** v1.0.0 — Official Release. Los archivos APK y SHA-256 están disponibles en la [Release de GitHub](https://github.com/AdolfoGu/Gallery-RS/releases/tag/v1.0.0), en el repositorio público. La revisión de los avisos de terceros y la validación del APK de distribución deben quedar documentadas.

## Descarga

[![Descargar APK](https://img.shields.io/badge/Descargar-APK%20v1.0.0-6366F1?style=for-the-badge&logo=android&logoColor=white)](https://github.com/AdolfoGu/Gallery-RS/releases/download/v1.0.0/Gallery-RS-v1.0.0.apk)

| Archivo | Enlace |
|---|---|
| Gallery-RS-v1.0.0.apk (34.74 MiB) | [Descargar APK](https://github.com/AdolfoGu/Gallery-RS/releases/download/v1.0.0/Gallery-RS-v1.0.0.apk) |
| Gallery-RS-v1.0.0.apk.sha256 | [Descargar suma de verificación](https://github.com/AdolfoGu/Gallery-RS/releases/download/v1.0.0/Gallery-RS-v1.0.0.apk.sha256) |
| Notas de la versión | [v1.0.0](docs/RELEASE-NOTES-v1.0.0.md) |

SHA-256 del APK registrado por GitHub:

```text
f318aa2e7976708b7553c6dbf9cd67562c18472bdf6e0862efbcef408e1cb34b
```

Comprueba el hash del archivo descargado en Windows con `Get-FileHash .\Gallery-RS-v1.0.0.apk -Algorithm SHA256`. El tag de distribución apunta al commit `8c3f4ab`.

## Funcionalidades

| Organización | Experiencia multimedia |
|---|---|
| Galería cronológica y álbumes | Visor de fotos, video y GIF/WebP |
| Favoritos y álbumes fijados | Zoom, navegación por gestos y fondos |
| Búsqueda por nombre, álbum, fecha, formato y tamaño | Temas claro, oscuro, AMOLED y sistema |
| Índice local incremental y paginación Rust | Español e inglés, navegación adaptable |

| Herramientas de edición | Gestión local |
|---|---|
| Recorte, rotación y volteo | Renombrar, copiar, mover y compartir |
| Filtros, color, curvas e histograma | Papelera pública (Android 11+) |
| Inspector de metadatos | Limpiador de duplicados exactos |
| Exportación no destructiva JPEG/PNG | Bóveda privada con PIN/biometría compatible |

La edición pública no incluye los pesos neuronales Real-ESRGAN mientras se revisan sus derechos de redistribución. El resto del editor se conserva. La compilación debug privada mantiene esta función para desarrollo, no para distribución.

## Rendimiento

Rust administra el catálogo y las consultas; Java integra MediaStore y la interfaz. Las instantáneas públicas verificadas de hasta 30,000 registros comparten filas, índices de orden y claves de búsqueda bajo demanda. Se conservan la paginación de 128 elementos y el procesamiento alternativo para catálogos mayores o acceso parcial.

Los benchmarks locales con 1,000 y 10,000 registros y comparaciones A/B están documentados en [Rendimiento](docs/PERFORMANCE.md). Miden procesamiento Rust en el host, no FPS ni memoria total de Android.

## Instalación

- Android 10 (API 29) o superior; ARM64 y ARMv7.
- La papelera requiere Android 11 o superior. Algunas funciones dependen de la versión y los permisos otorgados.
- Descarga desde la [Release v1.0.0](https://github.com/AdolfoGu/Gallery-RS/releases/tag/v1.0.0). Verifica el SHA-256 antes de instalar y concede únicamente los permisos necesarios.

**Si utilizaste una compilación de desarrollo:** la distribución utiliza una firma diferente de la versión debug. Android no permite actualizar directamente entre firmas distintas. No desinstales ni borres datos antes de recuperar los archivos de la bóveda. Prueba la distribución en un dispositivo o perfil separado.

## Privacidad

- Sin cuentas, backend ni permiso INTERNET.
- MediaStore y permisos de Android determinan qué archivos se pueden mostrar; el índice local no otorga permisos.
- La bóveda usa almacenamiento privado sin respaldo y control de acceso mediante PIN/biometría compatible. Los registros actuales no se cifran individualmente; no protege frente a un sistema comprometido.
- Las operaciones de eliminación requieren revisión explícita. El editor guarda copias y no sobrescribe originales.

Consulta [seguridad](docs/SECURITY.md) y [compatibilidad](docs/COMPATIBILITY.md) para conocer límites y requisitos.

## Compilación local

Windows con Docker Desktop en modo contenedores Linux, Git y PowerShell.

```powershell
git clone https://github.com/AdolfoGu/Gallery-RS.git
cd Gallery-RS
powershell -NoProfile -ExecutionPolicy Bypass -File ./scripts/compilar-android.ps1 -PublicRelease -CreateReleaseKey -AuditOnline
```

La primera compilación pública crea una firma local persistente. En compilaciones siguientes omite `-CreateReleaseKey`. El APK candidato se genera en `dist/release/v1.0.0/`. Conserva la clave y contraseña en privado. Consulta la [guía de release](docs/RELEASE-v1.0.0.md) antes de distribuir. No se utiliza GitHub Actions.

## Documentación

- [Historial de cambios](CHANGELOG.md)
- [Roadmap LUMEN](docs/LUMEN-Roadmap-9.5.md)
- [Diseño](docs/DESIGN.md)
- [Rendimiento](docs/PERFORMANCE.md)
- [Privacidad y seguridad](docs/SECURITY.md)
- [Dependencias y licencias](docs/LICENSE-REVIEW.md)
- [Validación final](docs/RC8-FINAL-CANDIDATE.md)
- [Publicación v1.0.0](docs/RELEASE-v1.0.0.md)
- [Historial de desarrollo previo al cierre](https://github.com/AdolfoGu/Gallery-RS/blob/3ff5ec8b535063daa9c06d13046d8d9d03852c75/README.md)

## Licencia

El código propio se distribuye bajo [MIT](LICENSE). Los componentes de terceros conservan sus licencias; los avisos de distribución deben acompañar al APK publicado. No se concede licencia sobre pesos neuronales no incluidos ni sobre recursos de terceros ajenos a la licencia del proyecto.
