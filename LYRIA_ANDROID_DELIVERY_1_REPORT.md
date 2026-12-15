# Entrega 1 (parcial)

**Estado: sin compilar ni probar.** El entorno no tiene Android SDK ni red.

## Cambios
- Densidad: Compacta / Cómoda / Amplia escalan toda la interfaz (Theme.kt).
- Rojo más intenso.
- Menú lateral: texto legible (antes salía negro), respeta las barras del sistema y muestra "Ver y editar perfil".
- Intro: sin "toca para continuar"; precarga real del inicio (máx. 6 s).
- Caché en memoria de 60 s para el catálogo.
- Auto-scroll: hasta unos 2000 dp/s, sincronizado por fotograma; el dedo ya no lo detiene para siempre.

### Segunda tanda
- Tipografías Poppins (por defecto), Lora y Sistema, elegibles en Personalización.
- Selección de capítulos: barra inferior animada con iconos, fila resaltada y "atrás" cancela la selección.
- Archivos nuevos: 4 fuentes en res/font (licencia SIL OFL).

## Pendiente de la Entrega 1
Temas ampliados, rediseño de pantallas y botones, selección larga fuera de la ficha, animaciones y mejoras de la intro, calidad/ahorro de imágenes (no auditado) y caché en disco para abrir sin conexión.

## Qué probar
`./gradlew test assembleDebug`; luego densidad, menú, arranque con y sin red, y auto-scroll en 1, 50 y 100.

### Tercera tanda (sin compilar)
- Inicio: obra destacada y encabezados de sección nuevos.
- Portadas: borde, fondo de carga y animación al pulsar.
- Transiciones entre pantallas.
- Ficha: botones de continuar y favorito rediseñados.
- release.yml genera solo APK (sin AAB).

Sigue pendiente: rediseño de búsqueda, biblioteca, perfil y ajustes; resto de botones; temas; intro; calidad de imágenes; caché sin conexión.

### Cuarta tanda (sin compilar)
- Calidad: el servidor manda `saver` igual a `full` (Olympus y la respuesta general en manhwa.js). En ese caso, "Ahorro" decodifica a 720 px de ancho: baja la nitidez y la memoria, **no el consumo de datos**.
- Para ahorrar datos de verdad el servidor tiene que entregar una variante reducida. No hay modo "Automática".

### Quinta tanda (sin compilar; la anterior compiló bien según el usuario)
- Personalización: color de acento y forma de las esquinas, guardados y aplicados al instante.
- Menú lateral sigue el color elegido.
- Intro: resplandor animado, mensajes rotativos y barra de carga.

### Sexta tanda (sin compilar)
- Búsqueda y biblioteca: encabezado nuevo; buscador redondeado con icono; estados vacíos con icono.
- Ajustes: la sección de IA va en una tarjeta.
- Archivo nuevo: ui/common/Decor.kt.
- Pendiente: perfil, resto de ajustes y botones, caché sin conexión.

### Séptima tanda (sin compilar)
- **Información** deja de ser "fase 3": pantalla nativa con Acerca de, Contacto, Reportar problema y Sugerencias, igual que la web.
  - Reportar y Sugerencias usan los endpoints reales `POST /api/feedback/report` y `/api/feedback/suggestion` (plataforma `app-android`, versión de la app, idioma `es`; si hay sesión el servidor añade el correo).
  - Validaciones locales con los mismos mínimos que el servidor; mensajes distintos para sin conexión, límite de envíos (5 cada 10 min) y error del servidor.
  - Contacto abre la app de correo (`mailto:`) o copia la dirección.
  - Atrás desde una subpágina vuelve al menú de Información.
- Archivos nuevos: `ui/info/InfoScreen.kt`, `ui/info/InfoViewModel.kt`, `test/.../ui/info/InfoViewModelTest.kt`. Modificados: `LyriaApi.kt`, `Dtos.kt`, `strings.xml`, `LyriaRoot.kt`.
- Nota: los DTO de envío no llevan valores por defecto a propósito, porque el `Json` de la app no codifica los valores por defecto y el servidor necesita `platform`.
- Sigue pendiente: Descargas (Entrega 3), Lyria AI (Entrega 2), perfil/ajustes completos, unificar botones, temas ampliados, intro, calidad de imágenes, caché sin conexión.

### Octava tanda (sin compilar)
- **Ajustes** pasa de una tarjeta suelta a una pantalla completa con secciones:
  - Cuenta (nombre, correo y Cerrar sesión, solo con sesión iniciada).
  - General: accesos a Personalización, Lyria AI e Información.
  - Lyria AI: el interruptor de consentimiento que ya existía.
  - Almacenamiento: tamaño real de la caché de imágenes de disco y botón "Borrar caché de imágenes" (limpia memoria y disco de Coil; no toca progreso, sesión ni preferencias; las descargas aún no existen).
  - Repetir la introducción.
  - Versión y Buscar actualización (misma lógica de antes).
- Archivos nuevos: `ui/settings/SettingsHub.kt`, `test/.../ui/settings/FormatBytesTest.kt`. Modificados: `SettingsScreen.kt` (ahora recibe `onNavigate`), `LyriaRoot.kt`, `strings.xml`.
- Las pantallas de Coil usan `@OptIn(ExperimentalCoilApi::class)` porque `DiskCache.size` y `clear()` son experimentales en Coil 2.x. Si tu versión de Coil no los marca, el OptIn sobra pero no rompe.
- No se añadieron ajustes que no funcionen: Idioma, Notificaciones, Orden de pestañas, Fondo y Vista de biblioteca de la web siguen pendientes porque la app aún no tiene esas funciones.

### Novena tanda: introducción rediseñada (sin compilar)
- **Onboarding (6 pasos)** reescrito en `ui/onboarding/OnboardingScreen.kt`; la lógica no cambia (carpeta SAF con comprobación de escritura, géneros, consentimiento de IA, "atrás" del sistema, estado guardado al rotar).
  - Progreso en 6 segmentos animados + "Paso n de 6".
  - Cada paso tiene un icono grande con halo y anillo pulsante, título, texto y tarjetas con borde; transición lateral con fundido entre pasos (dirección según avances o retrocedas).
  - Bienvenida con etiquetas Manga / Manhwa / Manhua. Funciones en 4 tarjetas con icono, título y descripción.
  - Carpeta: tarjeta de estado (verde de acento al elegir, roja si falla), botón grande y nota de privacidad.
  - Géneros: contador de seleccionados y chips con check.
  - Lyria AI: lista de capacidades, tarjeta de privacidad y dos tarjetas de elección tipo radio (Activar / Ahora no).
  - Final: resumen de lo elegido (carpeta, géneros, Lyria AI).
  - Botones de 54 dp con esquinas de 16 dp, borde de acento en "Atrás" y flecha o check al final; el botón principal dice "Más tarde" si omites carpeta o IA.
- **Intro inicial (splash):** añade la línea "MANGA · MANHWA · MANHUA" y mete el mensaje y la barra de carga en una tarjeta con borde y barra gruesa redondeada.
- Los colores salen del tema elegido (acento, esquinas por defecto en dp fijos), así que siguen la personalización.
- Strings nuevas `ob_*` en `strings.xml`. Iconos solo de `material-icons-core`.
- Riesgo al compilar: `Icons.Filled.List` puede dar aviso de obsoleto (no rompe).

### Décima tanda: el tema no llegaba al perfil (sin compilar)
- Causa: `ProfileScreen`, `PersonalizationScreen`, `SideDrawer` e `IntroScreen` usaban la constante `LyriaRed` (y `LyriaRedDark`/`LyriaBlack`) en vez del color del tema. Por eso, al cambiar preset o acento, la barra superior, el indicador de pestaña y la barra inferior cambiaban, pero el nombre, las cifras, la barra de XP, los títulos y los logros seguían en rojo.
- Arreglo: todos esos usos pasan a `MaterialTheme.colorScheme.primary` / `background`. Ya no queda ningún `LyriaRed` fuera de `Theme.kt` (allí solo define el preset "Lyria").
- Se mantienen a propósito colores fijos: las muestras de color de los presets en Personalización, los fondos del lector (Oscuro/Claro/Sepia) y el degradado negro del banner del Inicio.
- Pendiente conocido: el fondo de la ventana (`themes.xml`) es un negro fijo `#0B0709`; con temas claros puede verse un destello oscuro al abrir la app antes de que cargue Compose.


---

# Tanda 2 — Descargas y modo sin conexión (prioridades 1–3)

**Estado: código escrito, NO compilado ni ejecutado.** El entorno de trabajo no tiene Android SDK ni acceso a Maven/Google. Hay que compilar y probar en un dispositivo antes de darlo por bueno.

## Qué se hizo
- **Room v2** con migración explícita 1→2: obras descargadas, capítulos/tareas, páginas y progreso pendiente de sincronizar.
- **Carpeta (SAF)**: selector del sistema, permiso persistente, comprobación de salud (sin carpeta / permiso perdido / no disponible) con diálogo explicativo, cambio en Ajustes con aviso de consecuencias (no se copia ni se mueve nada; el permiso anterior se conserva). Estructura: `Lyria Downloads/<Obra>/portada.* + Capítulo 001/001.jpg…`.
- **Motor** (`DownloadEngine`): 3 páginas en paralelo por capítulo, capítulos simultáneos configurables (1–3), reintentos, verificación de tamaño, borrado de parciales, progreso/velocidad/ETA, pausa/reanudar/cancelar/reintentar reales, espera de red, error de espacio.
- **Segundo plano**: WorkManager (expedited, restricción de red, «solo Wi-Fi») + servicio en primer plano `dataSync`; notificaciones con Pausar/Cancelar/Reanudar; reanudación al abrir la app.
- **Centro de descargas** (menú lateral): secciones Activas/En cola/Pausadas/Completadas/Fallidas, tarjetas, controles globales, limpiar historial sin borrar archivos.
- **Ficha**: descargar capítulo/todo/selección (pulsación larga), estado por capítulo.
- **Sin conexión**: pestaña «Descargadas» en Biblioteca (sin cuenta ni internet), ficha reconstruida desde Room, lector que lee de la carpeta local, progreso leído sin red en cola y sincronizado al volver la conexión.

## Limitaciones conocidas
- Reanudación **por página**, no por bytes (el servidor ignora `Range`).
- Android puede detener tareas en segundo plano (ahorro de batería, límite de 6 h de `dataSync` en Android 15); la cola vive en Room y se retoma sola.
- Si el usuario borra archivos fuera de la app, el capítulo se marca como fallido al abrirlo.
- Pruebas: hay tests unitarios de nombres de archivo y velocidad/ETA; el motor y la interfaz no tienen pruebas (nada se pudo ejecutar).

## Pendiente (prioridades 4–9)
Lyria AI + botón flotante, mejoras del lector (botones anterior/siguiente), contraste de la introducción, rediseño del perfil, diálogos centrados + «Acerca de», revisión general.

## Tanda 3 (sin compilar: no hay Android SDK en el entorno; verificar con CI)

Hecho en código:
- Menú Información: diálogos centrados (`LyriaDialog`) y rediseñados; solo datos reales.
- Intro/onboarding: color de texto explícito según el tema.
- Descargas agrupadas por obra (`DownloadsScreen`) y detalle por obra (`WorkDownloadsScreen`, ruta `downloads/{id}`); borrar historial nunca borra archivos.
- Recuperación desde la carpeta (`obra.json`/`capitulo.json`): solo funciona con descargas hechas por esta versión en adelante.
- Perfil rediseñado (tarjetas, transiciones entre pestañas, botón de editar en Resumen).
- Detalle de obra: tarjeta de cabecera, etiquetas, sinopsis expandible, botones compactos.
- Explorar: panel de filtros con efecto real (tipo/estado/orden vía servidor) y etiquetas filtradas en el dispositivo sobre las obras cargadas (el servidor no filtra por género).
- Lyria AI (`ai/`, con las 13 ilustraciones de la web en `drawable-nodpi/ly_*.webp`, redimensionadas): ajustes (asistente, capacidades, proveedor/modelo/API key, privacidad, historial de acciones, memoria, familiaridad), chat con SSE, historial de conversaciones, imágenes, confirmaciones para biblioteca, respuestas habladas (TTS del sistema) y botón flotante movible.

No implementado (y no se muestra activo): conversación por voz en tiempo real (Gemini Live), mascota/animaciones del personaje de la web, «Calendario» (no existe en Android), pestaña interna de Favoritos/Historial al navegar desde la IA.

Tanda 3b: botones Anterior/Siguiente del lector grandes con icono; `LyriaAlert` (diálogo centrado) sustituye a todos los `AlertDialog`; tarjetas de Ajustes con `FxCard` y entrada animada; Inicio con entrada animada. Pendiente: efectos en Biblioteca y pasada de rendimiento/pruebas.
