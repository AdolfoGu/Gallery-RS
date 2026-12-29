# Gallery RS

Galería Android ligera, local y de código abierto con núcleo Rust y puente Java/JNI para MediaStore. Sin cuentas, backend, publicidad ni permiso INTERNET. Proyecto independiente de QuickPic, licencia MIT.

**Estado:** v0.3.0 RC1 — LUMEN Selection & Share, código en validación en `main`. Base: v0.2.0 — Media Experience, cierre interno preparado. Las siete etapas de v0.2.0 cuentan con aceptación funcional del usuario: RC1 11/12 (observación de animación resuelta en RC1.1), RC1.1 8/8, RC1.2 11/11, RC2 13/13, RC2.1 8/8, RC3 13/13 y RC4 13/13. Compilación final de versionCode 16 y prueba de actualización pendientes; sin publicación pública. v0.1.0 fusionada previamente. Cargo.lock versionado. Android 10+ (API 29), SDK 35, ARM64 y ARMv7 configurados; matriz de dispositivos y mediciones de rendimiento pendientes.

## Compilar APK en Windows con Docker Desktop

1. Abrir Docker Desktop en modo Linux y situarse en la raíz de un commit limpio de `main`. Sincronizar con `git switch main` y `git pull --ff-only origin main`.
2. Ejecutar:
```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\compilar-android.ps1
```
3. La primera preparación solicita aceptación de licencias del SDK. La imagen reutiliza JDK 17, Gradle 8.11.1, Android SDK 35, NDK 28.2.13676358 y cargo-ndk 4.1.2. No requiere instalar Rust ni Android Studio en Windows.
4. Si todas las comprobaciones pasan, se generan `dist/android/Gallery-RS.apk` y `Gallery-RS.apk.sha256`. APK debug de prueba, no distribución pública. La clave debug persistente permanece en `%LOCALAPPDATA%\Gallery-RS\android-firma`; no subirla a GitHub. La compilación usa git archive HEAD; no incluye cambios locales ni fotos personales.

Docker ejecuta pruebas Rust, pruebas Python del verificador, Gradle assembleDebug y lintDebug, verificación de firma, alineación 16 KB, lista exacta de permisos, ZIP y arquitecturas ELF. Genera BUILD-INFO.txt con commit, imagen Docker, versiones y hash de Cargo.lock. La etiqueta base Rust sigue siendo móvil; se registra la imagen real para trazabilidad sin reconstruir la imagen validada. No reemplaza pruebas reales. Cargo.lock está versionado en core/Cargo.lock. Docker exige ese archivo, usa --locked durante pruebas/compilación y exporta una copia a dist/android/Cargo.lock. Toda compilación y validación se ejecuta localmente en Docker. No usar GitHub Actions ni otros runners remotos: el proyecto no dispone de minutos gratuitos de CI.

## Alcance v0.3.0 RC1 — Selection & Share
Catálogo MediaStore, miniaturas y caché en memoria, álbumes, búsqueda/filtros/orden, visor de fotos inmersivo con decodificación limitada a 3072 px de lado mayor y 6 megapíxeles, video integrado local con Media3 1.6.1, acceso parcial Android 14+. No incluye todavía favoritos, operaciones destructivas ni SQLite persistente. RC2 incorpora identificación de álbumes por volumen y ruta, actualización observada de MediaStore, escaneo cancelable, estados de permisos diferenciados e invalidación de datos en segundo plano. RC3 agrega cancelación de miniaturas por celda y generación, caché adaptativa de 4–32 MiB, cola acotada, serialización del catálogo una vez por escaneo y ordenación Rust con claves precalculadas. El catálogo en memoria aún necesita pruebas con bibliotecas grandes; no es un índice persistente. Los logs de depuración GalleryRSPerf solo contienen duración y conteos, sin nombres ni rutas.

RC4 restaura búsqueda, filtros, álbum y posición de cuadrícula al recrear la actividad; conserva la posición al volver del segundo plano cuando hay acceso. Revalida el alcance de permisos antes de mostrar miniaturas o abrir imágenes. No almacena un índice persistente.

RC5 introduce barra compacta, búsqueda bajo demanda, filtros/orden mediante menú, navegación real Fotos/Álbumes (barra inferior vertical, lateral horizontal), cuadrícula adaptable con miniaturas cuadradas y portadas de álbum calculadas por Rust. Temas Sistema/Claro/Oscuro/AMOLED persistentes. RC1 adelanta agrupación por mes/año, mosaicos con teselas de tamaños distintos, foto destacada inicial cuando corresponde, y cinco densidades persistentes mediante pellizco o menú. Orden temporal por captura cuando disponible, con modificación como respaldo; orden por nombre conserva la secuencia alfabética sin encabezados de fecha. Favoritos, duración de videos y ajustes completos siguen pendientes. RC1.1 incorpora previsualización durante el pellizco, animación de posición y escala (220 ms), ajuste suave (180 ms) y reutilización de miniaturas. RC1.2 incorpora visor negro a pantalla completa, barra superpuesta ocultable por toque, detalles de solo lectura (nombre, álbum, MIME, resolución, tamaño y fecha disponibles), indicador de carga y estado de error. La vista previa conserva proporciones y limita memoria; no cambia el archivo original. El regreso normal mantiene la posición de la galería. RC2 añade zoom focal de 1x a 5x sobre la vista previa, doble toque animado, desplazamiento acotado, navegación lateral por fotografías del resultado actual (omite videos), controles anterior/siguiente y contador. Al recrear la actividad se intenta recuperar la misma URI únicamente desde el catálogo nuevamente autorizado; el zoom se reajusta al tamaño de pantalla. El visor se cierra al invalidar acceso o pasar a segundo plano. No se modifica el archivo original. RC2.1 mantiene la foto anterior visible hasta decodificar la siguiente y anima ambas en direcciones opuestas durante 260 ms; sin capturas de pantalla, respeta animaciones desactivadas y limita la transición a dos imágenes decodificadas. Se bloquea una nueva navegación mientras carga o anima. Añade filtro visible Todo/Fotos/Videos junto al contador en Fotos y dentro de álbumes; usa el mismo filtro Rust que el menú existente.

RC3 usa Media3/ExoPlayer 1.6.1 con fuente progresiva ContentDataSource local, controles LUMEN, barra de tiempo, saltos de 10 segundos, pausa, silencio y error de formato. Libera el reproductor al cerrar o invalidar acceso; al recrear recupera video autorizado y posición en pausa. Sin servicio de reproducción ni red; elimina permisos de red heredados. AndroidX añade únicamente el permiso interno de firma DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION, incluido en la lista exacta del verificador. La primera compilación descarga dependencias Maven en Docker. Formatos y códecs dependen del dispositivo; no se añade soporte universal ni reproducción en segundo plano.

RC4 usa ImageDecoder/AnimatedImageDrawable de Android para GIF y WebP animados, con reproducción en bucle, pausa/reanudación, zoom y navegación del visor. Limita la resolución animada a 1280 px y un megapíxel por cuadro decodificado; no garantiza un límite total de memoria del decodificador. Si falla la decodificación de drawable, intenta vista estática; si también falla, muestra error. Detiene animaciones al cambiar de imagen, perder visibilidad o cerrar. Sin dependencias ni permisos nuevos.

RC1 añade selección por pulsación larga en Fotos y dentro de álbumes, toque para marcar/desmarcar, seleccionar todo el resultado actual, cancelar, contador y compartir individual/múltiple mediante ACTION_SEND/ACTION_SEND_MULTIPLE y ClipData con permiso de lectura temporal. Un máximo de 100 archivos por envío (sin truncar silenciosamente); se pueden seleccionar más y reducir la selección antes de compartir. Se cancela la selección al cambiar de vista, actualizar catálogo, perder acceso o pasar a segundo plano. El visor de fotos permite compartir la imagen actual. No copia ni modifica archivos, no elimina nada, no añade permisos ni dependencias. El cierre 0.2.0 con versionCode 16 no se reportó por separado antes de avanzar por solicitud del usuario.

## Permisos en el primer inicio
En una instalación nueva sin acceso multimedia, Gallery RS solicita automáticamente los permisos de lectura mediante el diálogo del sistema. Si se concede acceso parcial o se rechaza, no vuelve a solicitarlo automáticamente; Gestionar acceso permite solicitarlo manualmente. Si Android ya no muestra el diálogo, habilitar los permisos desde Ajustes del sistema. En actualizaciones con acceso existente no se vuelve a solicitar. No se requiere acceso a todos los archivos.

## Validación
- Permisos completos/parciales/negados/revocados, Android 10, 13 y 14+ cuando estén disponibles.
- Álbumes, fotos/videos, búsqueda, orden, rotación, apertura, bibliotecas vacías y grandes.
- Instalar en ARM64; registrar tiempos y memoria. No confundir éxito de compilación con validación funcional.

## Dirección de producto
- [Backlog y criterios de aceptación](docs/BACKLOG.md).
- [Sistema visual LUMEN](docs/DESIGN.md).
- RC1–RC5: núcleo, permisos, rendimiento, estabilidad e interfaz LUMEN. v0.2 visor multimedia y gestos; v0.3 gestión segura; v0.4 organización e índice Rust; v0.5 diseño; v0.6–0.8 funciones locales; v0.9 auditoría; v1.0 publicación.

Licencia MIT para nuestro código original; sin recursos ni código de QuickPic.
