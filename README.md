# Gallery RS — v0.1.0 RC1 (borrador)

Galería Android local, independiente de QuickPic. Núcleo de catálogo en Rust con JNI; interfaz y acceso a MediaStore en Java nativo. Sin backend, cuentas, SDK de publicidad ni permiso INTERNET.

## Alcance
- Catálogo de imágenes y videos accesibles por permisos Android.
- Miniaturas del sistema y caché en memoria, lista de álbumes, búsqueda, filtros y ordenamiento por nombre o fecha de modificación.
- Visor de imágenes estáticas limitado a 2048 px y reproducción delegada a otra app compatible.
- Permisos Android 10–12, 13 y acceso parcial de Android 14+.
- Android 10+ (API 29), compilación API 35, ARM64 y ARMv7.

No incluye aún zoom, video integrado, favoritos, temas configurables, gestión destructiva, animación GIF ni índice SQLite persistente. Álbumes agrupados por ruta relativa; rutas homónimas de distintos volúmenes pueden agruparse en esta RC. El catálogo se reconstruye en memoria, por lo que requiere paginación/índice en bibliotecas grandes antes de producción. No se ha compilado ni probado en Android en el entorno de creación.

## Requisitos de compilación
Rust estable, JDK 17, Android SDK Platform 35, Android NDK 28.2.13676358, Gradle 8.11.1 y cargo-ndk. Instalar Android Studio y componentes SDK mediante SDK Manager. Configurar ANDROID_HOME y ANDROID_NDK_HOME.

### Windows PowerShell
```powershell
rustup target add aarch64-linux-android armv7-linux-androideabi
cargo install cargo-ndk --locked
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_NDK_HOME = "$env:ANDROID_HOME\ndk\28.2.13676358"
cargo test --manifest-path core/Cargo.toml
Push-Location core
cargo ndk -t arm64-v8a -t armeabi-v7a -o ../android/app/src/main/jniLibs build --release
Pop-Location
gradle -p android :app:assembleDebug
```
Si no tienes Gradle en PATH, abre `android/` en Android Studio (JDK 17 y Gradle 8.11.1), sincroniza el proyecto y selecciona Build APK después de compilar el núcleo. No se incluye Gradle Wrapper ni binarios.

APK de depuración esperado: `android/app/build/outputs/apk/debug/app-debug.apk`.

## Validación de RC1
1. `cargo test`: nueve pruebas del núcleo.
2. Compilar ambas bibliotecas JNI y APK; verificar firma de depuración y ABIs.
3. Probar en teléfono Android 13 y 14+ (incluyendo permiso parcial, negado y revocado), y Android 10 si está disponible.
4. Comprobar álbumes, fotos/videos, búsqueda, orden, rotación, apertura y bibliotecas vacías/grandes. Comprobar que la app no tiene permiso INTERNET.
5. Confirmar que el APK inicia en ARM64 y medir tiempo de carga y memoria.

CI está configurada para realizar compilación y pruebas cuando se suba a GitHub; aún no se ha ejecutado. No es una versión lista para distribución.

## Roadmap
- RC2: permisos y compatibilidad reales, visor y rendimiento.
- v0.2: zoom y gestos, reproducción de video integrada.
- v0.3: mover, copiar, eliminar y papelera mediante MediaStore/SAF con consentimiento.
- v0.4: favoritos, álbumes, ajustes, índice persistente.
- v1.0: accesibilidad, optimización, auditoría y distribución.

Licencia MIT propuesta para el código original. Sin código ni recursos de QuickPic.
