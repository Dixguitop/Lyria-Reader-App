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
