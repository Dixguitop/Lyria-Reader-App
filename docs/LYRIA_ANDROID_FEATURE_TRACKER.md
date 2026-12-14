# LYRIA_ANDROID_FEATURE_TRACKER
Estados: PENDING · IN_PROGRESS · BLOCKED · DONE. Nada está DONE: no hay código Android aún.

| Fase | Función | Estado | Nota |
|---|---|---|---|
| 0 | Auditoría web/backend | IN_PROGRESS | Falta repo Android y web de descarga |
| 1 | Base Gradle/arquitectura/CI | IN_PROGRESS | Código escrito, **sin compilar** (sin red/SDK en el entorno de desarrollo). Pendiente: primera ejecución de CI |
| 2 | Intro con imagen aleatoria por sesión | IN_PROGRESS | Escrito, sin compilar ni probar en dispositivo. Tests unitarios escritos, no ejecutados |
| 2 | Idioma y tema en onboarding | BLOCKED | No se ofrecen controles falsos: la app solo tiene español y tema oscuro. Se añadirá con traducciones y temas |
| 2 | Revocar consentimiento IA / repetir onboarding desde Ajustes | PENDING | Requiere pantalla de Ajustes (Fase 3). El flag `aiConsent` solo se aplica de verdad en Fase 6 |
| 2 | Onboarding + carpeta SAF + géneros | IN_PROGRESS | Géneros solo locales (el servidor no guarda este dato). Sin compilar |
| 3 | Login por código + sesión (JWT cifrado) | IN_PROGRESS | Escrito, sin compilar ni probar contra el servidor real |
| 3 | Home (5 estanterías), búsqueda con filtros (origen/estado/orden), ficha con capítulos | IN_PROGRESS | Sin compilar |
| 3 | Biblioteca (lectura) + favoritos desde la ficha | IN_PROGRESS | Cambio de estado de lectura (leyendo, etc.) aún no implementado |
| 3 | Perfil (datos de cuenta) y Ajustes (IA, repetir intro, versión/actualización) | IN_PROGRESS | Estadísticas/logros del perfil, edición de perfil y avatar: PENDING (esquema de `prefs` y `/perfil/resumen` sin auditar) |
| 3 | Filtro por género | BLOCKED | Roto en el servidor (ver LYRIA_API_INTEGRATION.md) |
| 3 | Paginación infinita del catálogo | BLOCKED | El servidor no tiene offset |
| 3 | Pantalla de mantenimiento | IN_PROGRESS | Usa lyria_maintenance.webp ante 503 con `maintenance:true` |
| 4 | Lector nativo (imágenes + novela) | PENDING | |
| 5 | Descargas locales, cola, centro de control, selección múltiple, offline | IN_PROGRESS | Escrito sin compilar ni probar en dispositivo. Reanudación por página (el proxy de imágenes ignora Range). Ver informe, Tanda 2 |
| 6 | Lyria AI chat/SSE | PENDING | |
| 6 | Voz (Gemini Live) | BLOCKED | No verificado con proveedor real |
| 6 | Herramientas nativas de IA (descargas, tema, perfil) | BLOCKED | Requiere decisión sobre ampliar `TOOL_DEFS` |
| 7 | Automatizaciones, widgets Glance | PENDING | |
| 8 | Firma, GitHub Actions, actualización | PENDING | `applicationId` definido: com.lyria.reader. Faltan keystore/Secrets |
| 9 | Estabilización | PENDING | |
