# LUMEN v1.0.0 — Official Release

Primera versión pública de Gallery RS, una galería multimedia Android con núcleo Rust, interfaz nativa LUMEN y procesamiento local.

### Novedades
- Galería, álbumes fijados, favoritos y filtros avanzados; catálogo SQLite incremental y paginación nativa.
- Visor de imágenes y videos, GIF/WebP animados, gestos, temas y fondos de pantalla.
- Editor no destructivo: rotación, recorte, filtros, ajustes avanzados, curvas, histograma, metadatos y exportación de copias JPEG/PNG.
- Bóveda privada con PIN y biometría en dispositivos compatibles; papelera y limpieza de duplicados con revisión manual.
- Diseño adaptable, español e inglés, navegación configurable y preferencias locales.
- Núcleo Rust optimizado: reutilización de instantáneas verificadas, claves de búsqueda y ordenamientos bajo demanda; las consultas sucesivas evitan reconstruir el catálogo.

### Compatibilidad y privacidad
Android 10 o superior (API 29), ARM64 y ARMv7. Papelera pública desde Android 11. Sin cuentas, publicidad, backend ni permiso INTERNET. La bóveda actual usa almacenamiento privado de Android y control de acceso; los archivos actuales no tienen cifrado individual. Las funciones disponibles dependen de Android y del dispositivo.

### Importante
Esta edición pública no incluye los pesos de superresolución neuronal por revisión de derechos de redistribución. Las demás herramientas del editor permanecen disponibles. No instalar sobre una versión debug con firma distinta ni desinstalar sin recuperar previamente los archivos de bóveda. Verifica el SHA-256 del APK. Código propio bajo licencia MIT; las dependencias conservan sus respectivas licencias.

### Descarga
Adjuntar únicamente Gallery-RS-v1.0.0.apk, Gallery-RS-v1.0.0.apk.sha256 y avisos de terceros revisados. Publicar después de verificar firma, licencias, instalación y funcionamiento del APK firmado.
