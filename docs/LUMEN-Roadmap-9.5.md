# Gallery RS · LUMEN Experience Edition
## Roadmap hacia 9.5 antes de v1.0.0

**Estado al 29 de diciembre de 2026** · Diseño de primera iteración aprobado. Integración inicial en Java y recursos Android. Falta compilar y evaluar el APK. El objetivo de 9.5 corresponde a la experiencia completa en Android.

| Referencia | Resultado | Alcance |
|---|---:|---|
| v0.9.0 · 279e6e0 | 6.8 | Estimación histórica por inspección del código |
| Primer prototipo de MagicPath | 8.1 | Estimación heurística de la propuesta web con contenido de muestra |
| Integración Android | Pendiente | Requiere evidencia de dispositivo |
| Candidata a v1.0.0 | ≥ 9.5 | Meta sujeta a las condiciones de aceptación |

Corrección de la auditoría inicial. En la base ya existían accesos directos para compartir y marcar favoritas, además del menú. La mejora consiste en ubicar el corazón arriba y compartir junto a editar abajo. Recalificar estos flujos desde el APK. No interpretar la diferencia entre los dos valores históricos como una mejora medida.

## Qué se integra ahora

- Sistema visual compartido en LumenUi y LumenPalette. Encabezado Horizon, selección de tipo, densidad, etiquetas removibles y portada en MainActivity. Fijado directo de álbumes y menú de pulsación larga.
- Acciones del visor reordenadas, tiempos de video más legibles y títulos diferenciados en LumenMediaInspector. El editor mantiene sus siete herramientas y la comparación queda accesible en las pestañas de color, ajustes, herramientas avanzadas y curvas.
- En LumenCleanerDialog el análisis diferencia inventario y comparación. Se conserva la revisión y se identifica a los favoritos en ella. TrashActivity separa restaurar y borrar con botones de texto. VaultActivity usa recursos localizados para mensajes de acceso. LocalSettingsActivity muestra el tema y las columnas elegidos en una muestra antes de guardar.
- Se conservan MediaStore, Rust, JNI, los formatos de bóveda, el guardado de copias, las preferencias y las reglas de consentimiento. No introducir medios de muestra, dependencias web ni simulaciones en el APK.

La implementación respeta el mosaico y los controles nativos. La maqueta no equivale a una especificación píxel por píxel. Aún hay que revisar la paridad visual, los grupos de álbumes, la composición del editor, la limpieza comparativa y la adaptación de los diálogos a pantallas estrechas.

## Secuencia de entrega

Cada RC es un bloque de trabajo propuesto. La numeración no crea versiones, etiquetas ni publicaciones. Complejidad baja implica cambios locales, media coordina varias vistas y alta requiere pruebas de gestos, estado o rendimiento.

| Bloque | Prioridad y esfuerzo | Trabajo y archivos | Evidencia necesaria para cerrar |
|---|---|---|---|
| RC0 · Base reproducible | P0 · Media | Compilar base y nueva interfaz en árboles limpios separados. Revisar scripts/compilar-android.ps1 y docs/VALIDATION.md. | APK, hash, commit, versión, ABI, resultados de pruebas, Lint y rendimiento. Verificar actualización con la misma firma sin desinstalar. |
| RC1 · Sistema visual | P1 · Media | LumenPalette, LumenUi, recursos ES/EN. Ajustar estados, textos largos, márgenes de sistema y tamaño de controles. | Matriz claro, oscuro, AMOLED y sistema. Contraste de texto normal ≥ 4.5 a 1, texto grande y controles relevantes ≥ 3 a 1. Objetivos de 48 dp. |
| RC2 · Galería, álbumes y búsqueda | P1 · Alta | MainActivity, LumenMosaic. Separar fijados, mantener posición, atajo por fecha, filtros con recuento y estados de acceso parcial. | Cambiar tipo en un toque. Quitar cada filtro sin perder los demás. Verificar 2–6 columnas, favoritos, últimos elementos de página y cero fotos repetidas por el destacado. |
| RC3 · Visor y video | P1 · Alta | MainActivity, LumenVideoDialog, LumenMediaInspector. Transiciones desde miniatura, zoom, gesto para información con botón equivalente y controles que respeten insets. | Volver al mismo archivo y posición. Verificar giro, gesto atrás, GIF, WebP, reproducción, silencio y fin de audio al cerrar. |
| RC4 · Editor | P1 · Alta | LumenPhotoEditor, LumenCropView, LumenHistogramView. Ampliar el lienzo, ajustar el panel horizontal, comparar sin perder ajustes y evaluar historial de edición reversible. | Recorte, rotación, curvas, filtros y comparación accesibles. Exportar JPEG y PNG y verificar integridad del original. Cancelar y simular memoria insuficiente sin pérdida. |
| RC5 · Bóveda, papelera y limpieza | P0 y P1 · Alta | VaultActivity, TrashActivity, LumenCleanerDialog. Afinar bloqueo, grupos visuales, copias conservadas, listas largas y eliminación irreversible. | Android 10 con PIN, biometría cuando proceda, segundo plano y cancelación. Probar 201 copias, máximo 100 por lote, favoritos fuera de selección automática, una conservada por grupo y ninguna eliminación sin confirmación. |
| RC6 · Ajustes | P2 · Media | LocalSettingsActivity. Refinar vista previa, navegación adaptativa, densidad privada y alcance de caché e importación. | Cancelar sin aplicar. Guardar y reiniciar. Exportar e importar solo las siete preferencias admitidas. Rechazar JSON inválido sin cambios. |
| RC7 · Accesibilidad y respuesta | P1 · Alta | Las doce áreas. TalkBack, teclado, orden de foco, texto 100/150/200 %, reducción de movimiento y orientación. | Ninguna acción depende exclusivamente de color, gesto o pulsación larga. Conservar el foco al cerrar controles y completar cada tarea en ambos idiomas. |
| RC8 · Candidata | P0 · Alta | Repetir matriz y evaluación. Revisar docs/PERFORMANCE.md, docs/COMPATIBILITY.md y docs/SECURITY.md. | Evidencia de puntuación, regresiones, permisos, actualización, firma y licencias. No publicar automáticamente. |

**P3 opcional** · Comparar variantes de transiciones y respuesta háptica. Priorizar solo las que reduzcan errores o tiempo de tarea sin degradar rendimiento. Deshacer y rehacer requieren diseño funcional adicional y aprobación antes de modificar el motor de edición.

## Cómo demostrar el 9.5

Mantener los cuatro ejes y el mismo peso de la auditoría anterior. Para cada pantalla puntuar de 0 a 10 claridad visual, interacción, consistencia y accesibilidad. Calcular el promedio de las 48 notas sin redondear antes de tomar la decisión. Cada nota debe tener una captura o registro reproducible y una explicación. Un dato pendiente bloquea el dictamen.

1. **Claridad.** Evaluar si se identifican tarea principal, alcance, selección y consecuencias.
2. **Interacción.** Medir finalización sin ayuda, pasos, tiempo y errores en una tarea representativa.
3. **Consistencia.** Verificar presencia de acciones equivalentes, estados vacío, ocupado y error, retorno y respuesta percibida.
4. **Accesibilidad.** Comprobar lector de pantalla, texto ampliado, toque, contraste, localización, orientación y navegación alternativa.

Usar 5 para una tarea con obstáculos graves, 7 si se completa con fricción, 9 si se completa sin ayuda con detalles menores y 10 solo si pasa todos los escenarios documentados. Una mejora estética por sí sola no autoriza subir la nota de interacción.

### Hoja de evaluación para RC8

| Vista | Tarea observable | Claridad | Interacción | Consistencia | Accesibilidad |
|---|---|---|---|---|---|
| Galería | Encontrar una foto por mes y volver a su posición | — | — | — | — |
| Álbumes | Fijar, abrir y desfijar | — | — | — | — |
| Favoritos | Marcar y retirar sin perder la posición | — | — | — | — |
| Búsqueda | Combinar tres filtros y quitar uno | — | — | — | — |
| Visor | Ampliar, compartir y regresar | — | — | — | — |
| Video | Saltar diez segundos, girar y cerrar | — | — | — | — |
| Editor | Ajustar, comparar y guardar copia | — | — | — | — |
| Metadatos | Localizar resolución y fecha | — | — | — | — |
| Bóveda | Desbloquear, salir y comprobar bloqueo | — | — | — | — |
| Papelera | Restaurar una copia y cancelar borrado de otra | — | — | — | — |
| Limpieza | Revisar un lote y conservar favoritos | — | — | — | — |
| Ajustes | Previsualizar, guardar y restaurar preferencias | — | — | — | — |

**Criterios de salida propuestos** · Promedio ≥ 9.5, ninguna vista por debajo de 9, cero P0 y P1 abiertos, al menos 95 % de tareas completadas sin ayuda en pruebas con usuarios y cero pérdidas de originales. Registrar numerador y denominador. Usar como mínimo cinco participantes y las doce tareas por participante. La muestra orienta la decisión y no demuestra representatividad estadística.

Comparar en el mismo hardware y con los mismos medios de prueba los tiempos de arranque, desplazamiento, picos de memoria y regreso del visor. Repetir con 1,000 y 10,000 registros. Investigar toda regresión reproducible antes de cerrar. Separar mediciones Rust de mediciones Android.

### Compilación local en Windows

Desde un clon limpio con Docker Desktop en contenedores Linux y la firma local habitual. No usar GitHub Actions.

```powershell
git switch main
git pull --ff-only origin main
git log -1 --oneline
powershell -NoProfile -ExecutionPolicy Bypass -File ./scripts/compilar-android.ps1
```

Salida esperada tras una compilación satisfactoria en dist/android/Gallery-RS.apk. Guardar BUILD-INFO.txt, informe Lint, PERFORMANCE.csv y evidencias de dispositivo sin medios privados. Al registrar resultados incluir commit, modelo, sistema, ABI, permisos, tema, idioma, escala, orientación y resultado. El número de versión de la base sigue siendo 0.9.0 (74). Identificar la compilación por commit.


### Ajuste visual solicitado por el propietario — 29 de diciembre de 2026
Se restaura el selector compacto de tipo de multimedia de v0.9.0 junto al contador en las vistas de Fotos y contenido de álbumes (también Favoritos, que comparte la misma vista multimedia). La lista de álbumes mantiene el comportamiento previo, sin selector de tipo. Se eliminan las pastillas permanentes Todo/Fotos/Videos/columnas y las etiquetas removibles de filtros avanzados; tipo, orden, densidad y filtros avanzados siguen disponibles mediante el menú superior y el selector. Para RC2 se sustituye el criterio de cambio de tipo en un toque por acceso al selector en un toque y elección explícita del tipo; la eliminación individual de filtros deberá comprobarse en el diálogo avanzado. No cambia la lógica de búsqueda ni el resto del rediseño. Validar en APK antes de cerrar RC0.


### RC1 — Sistema visual (implementación inicial)
El propietario autorizó continuar tras el ajuste del filtro compacto; no se recibieron informes comparativos completos de RC0. Separar borde decorativo de borde interactivo (3:1), foco de teclado visible, estado seleccionado con contorno, tooltips en iconos, campo de búsqueda y botones con borde accesible, selector compacto con altura adaptable y navegación lateral ajustada al escalado. Aplicado en componentes compartidos, galería, ajustes, limpiador y controles de autenticación de bóveda. No se modifica el modelo de datos, filtros, autenticación ni permisos. Mantener versionCode 74 / 0.9.0. Validar contraste de tokens, temas, 100/150/200%, márgenes, diálogos, ES/EN y foco real; puntuación 9.5 sigue pendiente. No se declara RC0 ni RC1 certificados sin evidencia de dispositivo.

### RC1 — Aceptación funcional del propietario (30 de diciembre de 2026)
El propietario confirma RC1 y autoriza continuar con RC2. La aceptación funcional no sustituye la matriz formal de contraste, escalado, temas y accesibilidad pendiente de RC7/RC8. RC0 conserva su aceptación funcional; no se afirma una certificación de rendimiento.

### RC2 — Galería, álbumes y búsqueda (implementación para validar)
Se conserva el selector compacto aprobado, sin pastillas persistentes. En Álbumes el selector ofrece Todos/Fijados/Otros y recuentos; al regresar de un álbum se restaura la búsqueda, grupo y posición, y al fijar/desfijar se intenta mantener el primer álbum visible por ID. El menú de filtros incluye salto por mes cuando se agrupa por fecha y retiro individual de fecha, tamaño, formato o tipo; el selector muestra el número de filtros avanzados activos. El estado de acceso parcial permite gestionar permisos con el flujo Android existente. No se modifica Rust, el índice, permisos declarados ni versión. Pendiente compilar localmente y validar paginación, 2–6 niveles de densidad, ausencia de duplicados por destacado, favoritos y retorno. No fusionar ni publicar automáticamente.

### RC2 — Aceptación funcional (30 de diciembre de 2026)
El propietario confirmó los 14 escenarios de RC2 y autorizó integrar la rama. main avanzó por fast-forward a c2da51c; no implica certificación de rendimiento o puntuación 9.5.

### RC3 — Visor, video y fondos de pantalla
Ampliación aprobada por el propietario: acción Establecer como fondo de pantalla en el menú de fotografías públicas estáticas, vista previa centrada, selección explícita de inicio/bloqueo/ambas, confirmación y uso de WallpaperManager con backup deshabilitado para la imagen suministrada. No leer fondos actuales ni modificar originales; no ofrecer en bóveda, videos o imágenes animadas. Android y el fabricante pueden ajustar el recorte. Añadir transición de entrada suave respetando reducción de movimiento, gesto vertical ascendente de información junto al botón existente, restauración de posición/pausa/silencio de video al recrear, controles con tooltips y animación. La transición inicial es un fundido, no una transición compartida exacta desde la miniatura. Mantener zoom, navegación, insets y acceso vigente. Permiso normal SET_WALLPAPER agregado a la lista estricta de verificación; sin red ni permisos de almacenamiento nuevos. Pendiente compilación local y pruebas en dispositivo; no fusionar ni publicar sin aceptación.

### RC3.1 — Editor de fondos LUMEN (ajuste solicitado por el propietario)
Sustituir el diálogo anterior por una pantalla nativa completa con LumenPalette/LumenUi, panel de vista previa proporcional a la pantalla, destinos Inicio/Bloqueo/Ambas, acciones de encuadre y botón Aplicar fijo. Ajuste mediante arrastre, pellizco, zoom 100–500 %, botones de dirección y restablecer; el modelo WallpaperCrop limita el recorte a los píxeles disponibles. Renderizar el mismo recorte que se entrega a WallpaperManager, sin modificar el original, sin permisos nuevos. Android/OEM aún puede escalar o adaptar el fondo. La edición no confirmada se descarta al salir/pausar, incluida la rotación. Validar en APK antes de fusionar RC3.

### RC3.2 — Encuadre táctil directo
El propietario solicita encuadrar directamente con la mano, no mediante controles. Se eliminan barra, botones +/- y flechas visibles; se amplía la vista previa. Arrastre con un dedo, zoom y desplazamiento simultáneo con dos dedos, continuidad al levantar un dedo. Conservar Restablecer, destinos y Aplicar; acciones equivalentes no visuales para TalkBack. Sin cambios en el recorte final, versión ni permisos. Pendiente validar APK.

### RC3 — Aceptación funcional
El propietario confirmó el funcionamiento de RC3.2 tras corregir el error de compilación en 64a6694; main integrado por fast-forward. La matriz formal sigue pendiente. Se solicita retirar gesto vertical de información en el visor de fotos en RC4 por conflicto con navegación Android.

### RC4 — Editor fotográfico (implementación para validar)
Eliminar únicamente el gesto ascendente del visor de fotos, conservar botón de información, zoom y deslizamiento lateral; no modificar gesto de video. Ampliar lienzo con modo ocultar herramientas, panel adaptable a horizontal/tablet, menor altura de controles desplazables en vertical, contraste de histograma y foco de botones. Comparación original completo/edición en todas las pestañas sin cambiar geometría, color ni curvas, sin recalcular solo por alternar. Exportación JPEG/PNG como copia y protección del original se conservan. Historial deshacer/rehacer evaluado, no incorporado todavía: requiere aprobación y diseño de snapshots para todas las herramientas. Pendiente compilación local y dispositivo, cancelación y simulación de memoria insuficiente; no fusionar automáticamente.

### RC4.1 — LUMEN Super Resolution (nueva función propuesta)
Superresolución neuronal local, no interpolación ni enfoque únicamente. Empezar por 2×, evaluar 4× según calidad y recursos. Comparación antes/después a igual magnificación, progreso/cancelación, exportación como copia y preservación de ajustes. Validar licencia de pesos, motor/ABI, límites de memoria y resultados frente a interpolación. Véase [diseño y criterios de aceptación](LUMEN-Super-Resolution.md). Estado: diseño documentado; integración y pruebas de inferencia pendientes. No cambia el APK de RC4, no usar CI remoto.

### RC4.1 — Entregable único (implementación)
RC4 y superresolución integradas en una misma rama para validar. Nueva pestaña Resolución, vista previa de muestra real con comparación/zoom, activar mejora 2× y guardar copia JPEG/PNG. Motor Real-ESRGAN general x4v3 mediante ONNX Runtime 1.22.0 CPU ARM64, inferencia x4 seguida de reducción a x2, sin fallback. 4× no expuesto; límite inicial de 1.5 MP de entrada editada, opaca. Descargar/verificar pesos solo durante compilación local Docker, licencia de redistribución pendiente, APK debug privado; release bloqueado. Ver [detalle técnico](LUMEN-Super-Resolution.md). Compilación y pruebas de dispositivo pendientes, no fusionar automáticamente.

### RC4.2 — Ajustes de recorte y superresolución (entregable único)
Quitar controles visibles de desplazamiento/escala del marco; conservar arrastre, esquinas, proporción y acciones no visuales accesibles. Vista previa IA por región original sin exigir que toda la imagen esté dentro de 1.5 MP. Exportación PNG neuronal por franjas, 2× sin reducir imagen, máximo de entrada 24 MP y 8192 px/lado, JPEG hasta 8 MP y RAM disponible. Codificador PNG probado en JVM con 64 MB de heap (salida sintética 48 MP); APK e inferencia de fotos grandes pendientes de validación en Android. Misma rama y estética LUMEN, sin CI remoto ni fusión automática.

### RC4.3 — Zoom de recorte y exportación en segundo plano (entregable único)
Pellizco focal 1×–5× y desplazamiento del lienzo con dos dedos, independiente de las coordenadas del recorte; arrastre del marco/esquinas sigue activo, sin botones visibles. Exportaciones públicas confirmadas pasan a un servicio local en primer plano independiente del editor, con progreso/cancelación por notificación o menú Guardado en segundo plano, permiso de notificaciones opcional. El editor se cierra al minimizar/bloquear como antes, pero no cancela el trabajo confirmado. Android 15+ mediaProcessing, Android 10–14 dataSync, wakelock parcial acotado a 3 h y liberado al finalizar. No persistencia/reanudación tras muerte del proceso, no ejecución al arrancar ni exportación de bóveda. Se conservan límites de resolución RC4.2 y originales. Prueba JVM exacta de CropViewport aprobada; compilación Docker y pruebas Android pendientes, no fusionar automáticamente.

### RC4.4 — LUMEN Fluid Experience (entregable único)
Referencia: grabación de otra galería aportada por el propietario; emular comportamiento y fluidez, no diseño. Precarga local de hasta dos fotos por lado (vistas estáticas acotadas a 1280 px/0.8 MP, caché adaptativa 4–12 MiB), miniatura disponible para apertura inmediata y refinamiento con el decodificador existente; gesto horizontal ligado al dedo, resistencia en extremos, decisión por distancia/velocidad y retorno suave. Transición geométrica entre miniatura visible y visor, regreso con fundido cuando no hay miniatura visible o hay zoom; respeta reducción de animaciones. Eliminación confirmada por Android: restaurar siguiente foto, anterior si es la última, original si se cancela; requiere recenso y reapertura, no transición continua a través del diálogo de Android. Refresco conserva posición aproximada y reaprovecha miniaturas cuya URI, namespace y generation_modified siguen válidos tras el censo completo; no reutiliza píxeles sin revalidar permisos ni elimina el recenso. Reintento de miniaturas cuando se satura la cola y evita rebindeo innecesario. No cambia Rust, permisos ni versión. Prueba Java FluidPaging aprobada; APK y rendimiento en dispositivo pendientes. No CI ni fusión automática.

### RC4.5 — LUMEN Fluid Experience en la bóveda (entregable único)
El propietario confirmó RC4.4 funcionalmente. Se extiende al visor privado el gesto horizontal continuo, decisión por distancia/velocidad, miniatura disponible inmediata, precarga de hasta dos fotos vecinas por lado (1280 px/0.8 MP, caché adaptativa 4–12 MiB exclusivamente en memoria de sesión), refinamiento al decodificar y transiciones compartidas de entrada/regreso. La bóveda conserva su caché privada de miniaturas existente; se añade reintento de cola y descarte de resultados obsoletos. Eliminación individual confirmada desde el visor: se verifica la lista de registros privados, se actualiza el mosaico existente conservando el ancla por ID y se avanza a la siguiente foto válida o a la anterior; si no queda ninguna, se cierra el visor. No cambia la eliminación por lotes. Se conserva FLAG_SECURE, PIN/biometría, bloqueo al pausar y cancelación/limpieza de sesión; los blobs cifrados de formato anterior no se descifran especulativamente para la precarga. No se usa la caché pública ni el servicio de exportación en segundo plano. Sin cambios de Rust, permisos ni esquema. Prueba Java VaultPaging aprobada; APK, animaciones, rendimiento y bloqueo durante precarga pendientes de validación. Misma rama privada RC4; sin CI remoto ni fusión automática.

### RC4.5 — Cierre funcional
El propietario validó RC4.5 y autorizó fusionar toda RC4. La rama feature/lumen-rc4-photo-editor se integró en main por fast-forward al commit 81388b441cb1b76280e9034982391534fb9ef618 (97 commits, sin divergencia). La aceptación funcional no reemplaza las métricas de rendimiento ni la matriz final 9.5. Superresolución conserva el límite de publicación privada de los pesos.

### RC5 — Private & Storage Experience (implementación para validar)
Nueva rama feature/lumen-rc5-vault-trash-cleaner sobre main validada. Bóveda: acceso directo a bloquear, confirmación irreversible con cantidad/tamaño, selección manual, por arrastre y masiva limitada a 100; conservar PIN Android 10, biometría, bloqueo y cancelación. Papelera: resumen de espacio y tipos, orden por vencimiento y posición restaurada tras inventario autorizado; límite de 100 tanto para selección como para vaciar, cada lote adicional exige otra confirmación explícita. Limpiador: grupos con contador de copias conservadas/seleccionadas, etiqueta individual textual, cancelación del análisis/verificación sin cerrar el diálogo, token para descartar resultados tardíos y progreso de inventario/comparación. Se conserva selección automática sin favoritos, hash SHA-256 y verificación de una copia conservada por grupo antes de solicitar consentimiento. Prueba JVM con 201 registros aprobada; compilación local y pruebas reales Android pendientes. Sin cambios de permisos, Rust ni formato de bóveda; sin CI remoto. No fusionar RC5 hasta validación.

### RC5 — Cierre funcional
El propietario validó RC5 y autorizó su fusión. main integrado por fast-forward al commit 30c428c72c18b161ceeb14a9d1dd5d0242fc3408 (14 commits, sin divergencia).

### RC6 — LUMEN Personalization Experience (implementación para validar)
Nueva rama feature/lumen-rc6-settings sobre main. Ajustes de apariencia como borrador: estado explícito, guardar o descartar, confirmar salida si hay cambios, preservar borrador durante recreación y no aplicarlo automáticamente. Vista previa abstracta sin acceso a medios: tema, 2–6 columnas públicas/privadas independientes, portada, sección inicial y navegación automática/inferior; simulación teléfono/pantalla amplia. Ajustes en dos columnas a partir de 720 dp con escala de texto hasta 130%, una columna en otros casos. El cambio de idioma y tema real se aplica al guardar; vista previa no es una réplica exacta del mosaico. Privacidad/papelera conserva confirmación independiente y no forma parte del borrador portable. Separar liberación de miniaturas públicas de la caché compartida RAM y borrado del índice público regenerable; ninguna operación toca la bóveda ni favoritos/archivos originales. Exportar solo preferencias guardadas, importar mediante revisión localizada de diferencias antes de confirmar y advertir si reemplaza borrador. Se conserva parser estricto y esquema 1 de siete campos, sin credenciales ni permisos. Prueba LocalPreferenceRulesTest pasó en JVM con blobs exactos. APK y pruebas Android pendientes. No nuevos permisos, no CI remoto ni fusión automática.

### RC6 — Cierre funcional
El propietario validó RC6 y autorizó avanzar. main integrado por fast-forward al commit f3952dcdf5b33b4fa081d0da29eee6b50180adfe, 11 commits, sin divergencia; comparación final idéntica.

### RC7 — LUMEN Inclusive Experience (implementación para validar)
Acciones TalkBack del visor compartido público/privado: anterior/siguiente solo si existe vecino, acercar/alejar/restablecer zoom con límites y estado porcentual en Android 11+; teclado Page Up/Page Down, +/−/0 sobre el visor enfocado. No se cambia la navegación táctil habitual ni el bloqueo de bóveda. Controles de video y visores no se ocultan al tocar cuando la exploración táctil está activa; botones y pestañas compartidas anuncian rol y estado seleccionado; foco del reproductor y mosaico reforzado. Encabezados/selección con altura flexible, resumen de filtros en vertical para texto grande, panel de editor más alto y desplazable, ajustes de una columna en fuentes grandes. Conserva respeto al ajuste de animaciones del sistema en las transiciones existentes. Localización adicional ES/EN de acciones del visor y confirmaciones de eliminación/papelera; no equivale a auditoría exhaustiva de todas las cadenas heredadas. AccessibleLayoutTest pasó 12 verificaciones JVM, blobs exactos verificados. Pendientes APK, TalkBack, teclado físico, 100/150/200% visuales, orientación, contraste real y recorrido de todas las pantallas antes de RC8. No permisos/dependencias nuevos, no CI remoto ni fusión automática.

### RC7 — Cierre funcional
El propietario confirmó RC7 tras corregir el formato entero de densidad en ajustes y autorizó continuar. main integrado por fast-forward a 989fba7aa907993773adeb32b1be4aebc813fa3d (21 commits, sin divergencia).

### RC8 — LUMEN Final Candidate (candidata privada para validar)
Ver [protocolo de aceptación RC8](RC8-FINAL-CANDIDATE.md). Conserva versión 0.9.0 (74) y todas las funcionalidades. Se agrega preservación de diagnósticos si falla Gradle/Lint, informes de firma, alineación, permisos y verificación APK, plantilla RC8 ligada al commit/hash y evaluador local con las metas originales: 12 vistas × 4 ejes, promedio 9.5, cada vista 9, cinco participantes/60 tareas como mínimo, 95 % sin ayuda, cero P0/P1 y pérdidas de originales, comparación Android 1k/10k con revisión de regresiones. 9 pruebas sintéticas locales aprobadas. No se han obtenido calificaciones, pruebas de usuarios o métricas reales nuevas; el evaluador no certifica observaciones. No se altera la restricción de distribución de pesos neuronales ni firma release; APK debug privado. Sin CI remoto ni publicación/fusión automática.

### RC8.1 — LUMEN Final Polish & Hardening (entregable único)
Tras los informes RC8 del propietario (0 errores/96 advertencias, APK verificado, benchmark Rust favorable, OSV no ejecutado), se corrigen guardas biométricas/API, asignaciones durante dibujo y gesto, semántica accesible, textos ES/EN y recursos obsoletos; se conecta capa monocromática existente del icono sin cambiar su arte normal. No se añaden permisos, dependencias, cambios de esquema ni funciones ajenas al pulido. Prueba JVM de WallpaperCrop aprobada con blobs exactos y comprobación estática de 25 recursos nuevos; falta compilar Android y comparar Lint real, ejecutar auditoría OSV y obtener evidencia de dispositivo/usuarios. Ver [protocolo RC8 y revisión de avisos](RC8-FINAL-CANDIDATE.md). Mantener versionCode 74, debug privado, sin CI ni publicación, main intacta hasta autorización.
