# Gallery RS

Galería Android ligera, local y de código abierto con núcleo Rust y puente Java/JNI para MediaStore. Sin cuentas, backend, publicidad ni permiso INTERNET. Proyecto independiente de QuickPic, licencia MIT.

**Estado:** v0.1.0 RC2.1 en desarrollo. RC1: 9/9 pruebas Rust, APK Docker generado y 12/12 pruebas de aceptación reportadas por el usuario. RC2: Cargo.lock publicado. RC2.1 incorpora la solicitud automática inicial de permisos; pendiente recompilación y validación. Android 10+ (API 29), SDK 35, ARM64 y ARMv7.

## Compilar APK en Windows con Docker Desktop

1. Abrir Docker Desktop en modo Linux y situarse en la raíz de un commit limpio.
2. Ejecutar:
```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\compilar-android.ps1
```
3. La primera preparación solicita aceptación de licencias del SDK. La imagen reutiliza JDK 17, Gradle 8.11.1, Android SDK 35, NDK 28.2.13676358 y cargo-ndk 4.1.2. No requiere instalar Rust ni Android Studio en Windows.
4. Si todas las comprobaciones pasan, se generan `dist/android/Gallery-RS.apk` y `Gallery-RS.apk.sha256`. APK debug de prueba, no distribución pública. La clave debug persistente permanece en `%LOCALAPPDATA%\Gallery-RS\android-firma`; no subirla a GitHub. La compilación usa git archive HEAD; no incluye cambios locales ni fotos personales.

Docker ejecuta pruebas Rust, Gradle assembleDebug y lintDebug, verificación de firma, alineación 16 KB, permisos, ZIP y arquitecturas ELF. No reemplaza pruebas reales. Cargo.lock está versionado en core/Cargo.lock. Docker exige ese archivo, usa --locked durante pruebas/compilación y exporta una copia a dist/android/Cargo.lock. Toda compilación y validación se ejecuta localmente en Docker. No usar GitHub Actions ni otros runners remotos: el proyecto no dispone de minutos gratuitos de CI.

## Alcance RC2
Catálogo MediaStore, miniaturas y caché en memoria, álbumes, búsqueda/filtros/orden, visor estático limitado a 2048 px, video delegado, acceso parcial Android 14+. No incluye todavía zoom, video integrado, GIF animado, favoritos, temas, operaciones destructivas ni SQLite persistente. RC2 incorpora identificación de álbumes por volumen y ruta, actualización observada de MediaStore, escaneo cancelable, estados de permisos diferenciados e invalidación de datos en segundo plano. El catálogo en memoria aún necesita pruebas con bibliotecas grandes.

## Permisos en el primer inicio
En una instalación nueva sin acceso multimedia, Gallery RS solicita automáticamente los permisos de lectura mediante el diálogo del sistema. Si se concede acceso parcial o se rechaza, no vuelve a solicitarlo automáticamente; Gestionar acceso permite solicitarlo manualmente. Si Android ya no muestra el diálogo, habilitar los permisos desde Ajustes del sistema. En actualizaciones con acceso existente no se vuelve a solicitar. No se requiere acceso a todos los archivos.

## Validación
- Permisos completos/parciales/negados/revocados, Android 10, 13 y 14+ cuando estén disponibles.
- Álbumes, fotos/videos, búsqueda, orden, rotación, apertura, bibliotecas vacías y grandes.
- Instalar en ARM64; registrar tiempos y memoria. No confundir éxito de compilación con validación funcional.

## Dirección de producto
- [Backlog y criterios de aceptación](docs/BACKLOG.md).
- [Sistema visual LUMEN](docs/DESIGN.md).
- RC1–RC4: núcleo, permisos, rendimiento, estabilidad. v0.2 visor; v0.3 gestión segura; v0.4 organización e índice Rust; v0.5 diseño; v0.6–0.8 funciones locales; v0.9 auditoría; v1.0 publicación.

Licencia MIT para nuestro código original; sin recursos ni código de QuickPic.
