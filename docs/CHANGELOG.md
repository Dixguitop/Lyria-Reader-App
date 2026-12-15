# CHANGELOG
## [Sin versión] — 2026-12-15
- **Botones flotantes (Lyria AI y comunidad) no se veían**: `SocialFab` y `AiFab` creaban `x`/`y` con `mutableFloatStateOf(NaN)` sin `remember`; cada recomposición los reiniciaba a NaN y nunca se dibujaban. Nuevo `DraggableFab` compartido (estado en `remember`, posición como fracción, sin NaN, respeta barras del sistema + barra superior/inferior de la app, toque y arrastre en un solo detector).
- Botón de Lyria con el aspecto de la web (anillo, halo, pétalos de sakura, punto de estado) y botón de comunidad con halo; ambos por defecto a la derecha (Lyria encima). El de Lyria respeta «Activar Lyria AI» y «Mostrar botón flotante».
- Panel de comunidad con tarjetas (Discord, TikTok, Ko-fi).
- Chat de Lyria AI rediseñado: cabecera y burbujas con tarjetas del tema, estado en vivo (pensando/trabajando), tarjetas de sugerencias, Markdown ligero, indicador de escritura, chips de herramientas, tarjetas de obras, confirmaciones y errores con tarjeta, entrada tipo píldora con contador y botón de detener, copiar respuesta, historial en tarjetas.

## [Sin versión] — 2026-12-13
- Fase 0: auditoría inicial de `Lyria-Server` y `LyriaWeb`; documentos de seguimiento creados. Sin código Android.

## [0.1.0 en desarrollo] — Fase 2
- Intro con imagen aleatoria por sesión (sin repetir la última), onboarding de 6 pasos, carpeta SAF con permiso persistente, géneros locales, consentimiento de Lyria AI, icono adaptativo.
- Sin compilar ni probar aún.

## [0.1.0 en desarrollo] — Fase 3
- Login por código, sesión, Home, búsqueda, ficha con capítulos, biblioteca, favoritos, perfil, ajustes, mantenimiento. Tests unitarios escritos (no ejecutados). Sin compilar.

## [0.1.0 en desarrollo] — Fase 4
- Lector nativo (vertical, páginas, novelas), ajustes, progreso/posición en Room, historial, Continuar leyendo, caché de imágenes acotada, cacheo con solicitud única de fichas y capítulos. Tests unitarios escritos (no ejecutados). Sin compilar.
