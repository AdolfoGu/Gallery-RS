# LUMEN · Gallery RS

**Una galería Android local, rápida y sin cuentas.**

![Version](https://img.shields.io/badge/version-1.0.0-6366F1)
![Android](https://img.shields.io/badge/Android-10%2B-3DDC84)
![Rust](https://img.shields.io/badge/core-Rust-orange)
![License](https://img.shields.io/badge/license-MIT-blue)
![Offline](https://img.shields.io/badge/privacy-local%20only-16a34a)

Gallery RS combina un núcleo **Rust** con una interfaz nativa Android **Java/JNI**, diseñada para gestionar fotografías y videos sin publicidad, servicios en la nube ni permiso INTERNET. Proyecto independiente de QuickPic.

> **Estado:** v1.0.0, primera candidata de distribución pública. El APK firmado, la revisión final de licencias y las pruebas de instalación deben completarse antes de publicar la release.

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
- Consulta [Releases](https://github.com/AdolfoGu/Gallery-RS/releases) cuando la primera distribución esté publicada. Verifica el SHA-256 del archivo antes de instalar.

**Si utilizaste una compilación de desarrollo:** el APK público tiene una firma diferente y no se instala como actualización de la versión debug. No desinstales ni borres datos antes de recuperar los archivos de la bóveda. Prueba la candidata en un dispositivo o perfil separado.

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
