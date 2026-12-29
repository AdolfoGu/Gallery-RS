# Gallery RS

Galería Android ligera, local y de código abierto con núcleo Rust y puente Java/JNI para MediaStore. Sin cuentas, backend, publicidad ni permiso INTERNET. Proyecto independiente de QuickPic, licencia MIT.

**Estado:** v0.1.0 RC1, código inicial publicado; imagen Docker preparada y 9/9 pruebas Rust aprobadas en la primera ejecución; compilación JNI/APK y pruebas en dispositivo pendientes. Android 10+ (API 29), SDK 35, ARM64 y ARMv7.

## Compilar APK en Windows con Docker Desktop

1. Abrir Docker Desktop en modo Linux y situarse en la raíz de un commit limpio.
2. Ejecutar:
```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\compilar-android.ps1
```
3. La primera preparación solicita aceptación de licencias del SDK. La imagen reutiliza JDK 17, Gradle 8.11.1, Android SDK 35, NDK 28.2.13676358 y cargo-ndk 4.1.2. No requiere instalar Rust ni Android Studio en Windows.
4. Si todas las comprobaciones pasan, se generan `dist/android/Gallery-RS.apk` y `Gallery-RS.apk.sha256`. APK debug de prueba, no distribución pública. La clave debug persistente permanece en `%LOCALAPPDATA%\Gallery-RS\android-firma`; no subirla a GitHub. La compilación usa git archive HEAD; no incluye cambios locales ni fotos personales.

Docker ejecuta pruebas Rust, Gradle assembleDebug y lintDebug, verificación de firma, alineación 16 KB, permisos, ZIP y arquitecturas ELF. No reemplaza pruebas reales. Cargo.lock se generó dentro del contenedor de la primera prueba, pero aún no se ha incorporado al repositorio; se fijarán las dependencias antes de aceptar v0.1. Toda compilación y validación se ejecuta localmente en Docker. No usar GitHub Actions ni otros runners remotos: el proyecto no dispone de minutos gratuitos de CI.

## Alcance RC1
Catálogo MediaStore, miniaturas y caché en memoria, álbumes, búsqueda/filtros/orden, visor estático limitado a 2048 px, video delegado, acceso parcial Android 14+. No incluye todavía zoom, video integrado, GIF animado, favoritos, temas, operaciones destructivas ni SQLite persistente. Álbumes de distintos volúmenes con rutas iguales pueden agruparse; catálogo en memoria necesita pruebas con bibliotecas grandes.

## Validación
- Permisos completos/parciales/negados/revocados, Android 10, 13 y 14+ cuando estén disponibles.
- Álbumes, fotos/videos, búsqueda, orden, rotación, apertura, bibliotecas vacías y grandes.
- Instalar en ARM64; registrar tiempos y memoria. No confundir éxito de compilación con validación funcional.

## Dirección de producto
- [Backlog y criterios de aceptación](docs/BACKLOG.md).
- [Sistema visual LUMEN](docs/DESIGN.md).
- RC1–RC4: núcleo, permisos, rendimiento, estabilidad. v0.2 visor; v0.3 gestión segura; v0.4 organización e índice Rust; v0.5 diseño; v0.6–0.8 funciones locales; v0.9 auditoría; v1.0 publicación.

Licencia MIT para nuestro código original; sin recursos ni código de QuickPic.
