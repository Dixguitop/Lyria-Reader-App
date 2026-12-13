# LYRIA_WEB_AUDIT — Fase 0

Fecha: 2026-12-13 · Alcance: `Lyria-Server.zip` y `LyriaWeb.zip` leídos con herramientas de lectura. **No se ejecutó nada** (sin red: no se pudo `npm install`, ni `npm test`, ni compilar).
**No auditado (no entregado):** repositorio `Lyria-Reader-Android` y la web pública de descarga.

## 1. Stack verificado
| Parte | Tecnología |
|---|---|
| Backend | Node ≥22 (ESM), Express 4, Prisma 7 + PostgreSQL (Neon según comentarios), `ws`, `node-cron`, `nodemailer`, Supabase (avatares), JWT. Despliegue previsto: Render (se duerme en plan gratis). |
| Web | React 18 + Vite 5 + Tailwind 3, sin router externo (History API propia), Vercel (`api/page.js` SSR de metadatos, `api/cron-sync.js`). |
| Fuentes del catálogo | ManhwaWeb (`api.manhwaweb.com`) y Olympus, vía scrapers propios; ~6026 obras en tabla `Manhwa`. |

## 2. Pantallas/rutas web (verificado en `RUTAS_Y_SYNC.md` y `src/pages`)
Inicio, Búsqueda/catálogo con filtros, Biblioteca (favoritos, estados, historial), Calendario, Perfil (resumen, estadísticas, logros, títulos, edición, preferencias), Obra (`/<slug>`), Lector (`/<slug>/capitulo-<n>`), Admin (`/admin`), 404, mantenimiento, Ajustes (apariencia, tema, acento, AMOLED, fuente, densidad, idioma es/en/fr/ja/pt, lector, notificaciones, orden de pestañas) y Lyria AI (chat, voz, ajustes).

## 3. Estado de las funciones (según código, sin ejecutar)
| Función | Estado observado |
|---|---|
| Login por código al correo (JWT 30 d) | Implementado (`src/routes/auth.js`) |
| Catálogo, filtros, detalle, capítulos | Implementado (`manhwa.js`) |
| Lector de imágenes y novelas (texto) | Implementado; novela devuelve `paragraphs` |
| Biblioteca/favoritos/estados | Implementado (`/api/listas/*`) |
| Progreso | Solo **capítulos leídos** (ids). No hay posición de scroll en servidor |
| Perfil, XP, logros, títulos | Implementado (`/api/perfil/*`, `/api/auth/profile`) |
| Comentarios, reportes, sugerencias | Implementado |
| Lyria AI texto (Gemini/OpenAI), cambio de proveedor | Implementado, **tests contra servidores simulados; no verificado con proveedores reales** (lo dice `LYRIA_AI.md`) |
| Lyria AI voz | Solo Gemini Live (WebSocket); OpenAI `voice:false`. Requiere `GEMINI_LIVE_MODEL` o descubrimiento por API: no verificado |
| Actualización de app | `GET /api/app/version` existe |
| Descargas offline, widgets, automatizaciones | **No existen** en web/backend (son nuevas en Android) |

## 4. Hallazgos y riesgos
1. **Falta el repo Android.** Sin él no se puede fijar `applicationId`, `minSdk`, `versionCode`, firma ni CI. Bloquea Fase 1.
2. **Nombres heredados:** URL por defecto `https://komiverso-server.onrender.com/api` y descarga por defecto `https://komiverso.app/descargas`. Confirmar URLs definitivas antes de fijarlas en Android (`BuildConfig`).
3. **Rutas muertas:** `prisma-auth-routes.js` (login con contraseña, `/library/:email`) **no está montado** en `server.js`. No consumir.
4. **Sesión:** JWT de 30 días, **sin endpoint de refresh**. Al recibir 401 hay que volver a pedir código.
5. **Cold start de Render:** la primera petición puede tardar mucho. Android necesita timeouts largos + reintentos + estado “despertando servidor”.
6. **Imágenes:** los capítulos devuelven URLs que pasan por `GET /api/manhwa/image?url=` (proxy con `Referer` de ManhwaWeb). Descargar offline debe usar el mismo proxy o las URLs devueltas tal cual; no hay hotlink directo verificado.
7. **Proxy de imágenes:** solo bloquea `localhost/127.0.0.1/::1/.local`; no bloquea IPs privadas ni restringe hosts. Riesgo SSRF del servidor; recomendable restringir a hosts conocidos (cambio mínimo, fuera de Android).
8. **Limitador de peticiones en memoria** (una instancia), solo en rutas puntuales. Android debe respetar `429` y `Retry-After`.
9. **Datos con origen externo:** el contenido proviene de scrapers de terceros (ManhwaWeb/Olympus). La descarga masiva offline desde la app aumenta la exposición a reclamaciones de derechos o bloqueos de la fuente, y hace inviable Google Play. Distribución prevista: APK propio. Decisión del propietario; se documenta, no se bloquea.
10. **IA — brecha frente al maestro:** las herramientas del servidor solo cubren buscar, abrir obra/capítulo, navegar, favorito y estado de lectura. **No existen** herramientas para descargas, tema, idioma, perfil ni automatizaciones. Opciones: (a) ampliar `TOOL_DEFS` con herramientas cuyo resultado sea un `ui_action` que ejecute Android; (b) capa local sin servidor. Requiere decisión.
11. **Preferencias del perfil:** `Usuario.prefs` (JSON) existe; se debe auditar su esquema real antes de mapear tema/idioma/lector de Android.
12. `ListaManga.capituloActual` es entero: no sirve para posición dentro de un capítulo → posición de lectura irá en Room.

## 5. Variables de entorno relevantes (solo nombres)
Backend: `JWT_SECRET`, `DATABASE_URL`, `AI_KEY_ENCRYPTION_SECRET`, `GEMINI_API_KEY`, `OPENAI_API_KEY`, `GEMINI_TEXT_MODEL`, `GEMINI_LIVE_MODEL`, `AI_LIVE_ENABLED`, `AI_DEFAULT_DAILY_LIMIT`, `AI_RATE_PER_MINUTE`, `APP_LATEST_VERSION`, `APP_MIN_VERSION`, `APP_DOWNLOAD_URL`, `APP_UPDATE_MESSAGE` (**verificadas** en `appVersion.js`), `ADMIN_EMAILS`, `CRON_SECRET`, `SCRAPER_ENABLED`, `SYNC_*`, `MANHWAWEB_API`. Web: `VITE_API_URL`, `VITE_MAINTENANCE`.

## 6. Recursos gráficos recibidos (17)
| Archivo | Tamaño | Alfa | Contenido | Uso propuesto (pendiente de confirmar) |
|---|---|---|---|---|
| 219590.png | 1230×1278 | sí | chibi brazos abiertos | por definir |
| 219607.png | 1254×1254 | **no** (RGB) | retrato con marco redondeado y peluche | candidato icono/splash; revisar esquinas |
| 225898.webp | 820×656 | sí | cartel “En mantenimiento” | pantalla de mantenimiento (idéntico en tamaño al de la web) |
| 227081, 227082, 227083, 227085, 227089–227095 | 1024² | sí | 11 poses chibi | **¿intro?** pendiente |
| 227086, 227087, 227088 (.jpg) | 1024² | **no** (fondo blanco) | brazos cruzados, beso, señalando | si van a intro sobre tema negro/rojo: requieren recorte de fondo |

**Regla del maestro:** las imágenes “exclusivas de intro” no pueden usarse en ningún otro sitio. El usuario aún no indicó cuáles son.
