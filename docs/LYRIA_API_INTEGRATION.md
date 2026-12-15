# LYRIA_API_INTEGRATION — verificado leyendo código (no ejecutado)

Base: `https://komiverso-server.onrender.com/api` (valor por defecto de la web; confirmar). Auth: `Authorization: Bearer <JWT>`. Errores: JSON `{ error, detail?, code? }`. Modo mantenimiento: HTTP 503 con `{ "maintenance": true }`.

## Auth
| Método | Ruta | Cuerpo | Respuesta |
|---|---|---|---|
| POST | `/auth/solicitar-codigo` | `{correo}` | `{ok, mensaje, usuarioId}`; 502 si falla el correo |
| POST | `/auth/verificar-codigo` | `{correo, codigo}` | `{ok, token, usuario}`; código válido 10 min; JWT 30 d |
| GET | `/auth/me` | — | `{usuario}` |
| PATCH | `/auth/profile` | parcial (username, bio, avatar, prefs…; verificar campos en `auth.js`) | `{usuario}` |

`usuario`: `id, correo, username, bio, avatar, xp, level, titles[], activeTitle, logros[], prefs, creadoEn`.

## Catálogo (público)
| Ruta | Notas |
|---|---|
| `GET /manhwa` | Query: `title|q`, `origin|originalLanguage[]`, `type`, `status|status[]`, `demographic|publicationDemographic[]`, `includedTags[]`, `limit` (1–200, def. 30), `sort` (def. `latest`). Verificar paginación/offset en Fase 3 (no confirmada). |
| `GET /manhwa/:id` y `/manhwa/slug/:slug` | Ficha + capítulos (formato `toManga`). |
| `GET /manhwa/:id/chapter/:chapter` | Imágenes: `{full[], saver[], chapter, source}`. Novela: `{type:"novel", paragraphs[], full:[], saver:[]}`. 404/5xx si no hay fuente. |
| `GET /manhwa/image?url=` | Proxy de imagen, caché pública 24 h. |

## Usuario (JWT requerido)
`GET /listas/biblioteca` · `POST /listas/estado {mangaId,titulo,cover,estado}` · `POST /listas/favorito {…, favorito}` · `POST /listas/importar {biblioteca}` · `GET /progreso/:mangaId` (ids leídos) · `POST /progreso {mangaId,chapterId}` · `POST /progreso/lote {mangaId,chapterIds[≤2000],leido}` · `GET /perfil/resumen?tz&dias` · `POST /perfil/sincronizar` · `GET /perfil/definiciones` · comentarios: `GET /comentarios/:mangaId`, `POST /comentarios`, `DELETE /comentarios/:id` · `POST /feedback/report`, `POST /feedback/suggestion`.

## Versión de la app
`GET /app/version` → `{latestVersion, minVersion, downloadUrl, message}` (env `APP_LATEST_VERSION`, `APP_MIN_VERSION`, `APP_DOWNLOAD_URL`, `APP_UPDATE_MESSAGE`; valores por defecto `1.0.0`). Comparar versiones semánticamente en el cliente.

## Lyria AI (`/ai`, JWT + HTTPS obligatorio en producción)
- `GET /ai/state`, `PUT /ai/settings`
- Claves: `POST /ai/keys/validate`, `PUT|DELETE /ai/keys/:provider`, `PUT /ai/keys/:provider/mode`
- Proveedor: `GET /ai/provider/models`, `POST /ai/provider/preflight`, `POST /ai/provider/switch`
- Chat: `POST /ai/chat` → **SSE** con eventos `meta, delta, tool, cards, state, ui_action, done, error`. Cuerpo: `{text, conversationId, images[{mime,data base64}], clientContext{page,mangaTitle,chapterLabel}, retry}`. Límites por defecto: 4000 chars, 4 imágenes de ≤4 MB.
- Conversaciones: `GET/DELETE /ai/conversations`, `GET/PATCH/DELETE /ai/conversations/:id`
- Acciones: `GET/POST/DELETE /ai/actions` (tipos válidos: `confirmation_result, navigation, work_opened, chapter_opened`)
- Memoria: `GET/DELETE /ai/memory`, `POST /ai/familiarity/reset`
- Voz: WebSocket `/ai/live`; primer mensaje `{type:"auth", token, clientContext?}` en 5 s; una sesión por usuario; máx. 900 s; solo Gemini.
- Herramientas de servidor: `search_catalog, get_work_details, open_work, open_chapter, navigate_to_section, get_current_page, analyze_image, save_preference, set_favorite*, set_reading_status*` (*requieren confirmación). Interruptores: `text, vision, attach, navigation, search, openWork, openChapter, library, voice, spokenReplies`.

## Pendiente de verificar
Paginación real del catálogo; forma exacta de `toManga` y de `capitulos[]` (campos de fecha, `link`); campos aceptados por `PATCH /auth/profile`; esquema de `prefs`; comportamiento con 429; si hay endpoint de home/recomendados (la web usa `useHomeShelves`, revisar qué consulta).


## Hallazgos de la Fase 3 (verificados leyendo código; no ejecutados)
- **Filtro por género roto en el servidor.** `manhwa.js` lee `req.query["includedTags[]"]`, pero Express (qs) entrega `includedTags` y la web envía `genres`: ninguna de las dos llega. Android **no incluye** filtro de género hasta corregirlo. Arreglo mínimo (servidor): `const genres = req.query.genres || req.query.includedTags || req.query["includedTags[]"]`.
- **Sin paginación:** `GET /manhwa` acepta `limit` (1–200) y no tiene `offset`. Respuesta `{data, total}`. Android muestra "N de total".
- **Parámetros planos que sí lee el servidor:** `title`, `origin` (ko/ja/zh), `status` (ongoing/completed/hiatus/cancelled), `demographic`, `sort` (followedCount, latest, rating, createdAt, title), `limit`.
- **Imágenes relativas:** `cover` llega como `/api/manhwa/image?url=...`; se resuelve contra la base de la API (igual que `resolveAssetUrl` de la web).
- **Ficha:** `GET /manhwa/:id` devuelve `capitulos[{id,chapter,title,lang,pages,publishAt,readableAt,group,link}]`; `chapter` puede ser texto o número; `id` puede venir roto y se reconstruye como `<obra>-<número>`.
- **Biblioteca:** `GET /listas/biblioteca` → `{favoritos, leyendo, pendientes, planeados, completados, pausados, abandonados}` con items `{id,title,cover,updatedAt(ms)}`. `POST /listas/favorito {mangaId,titulo,cover,favorito}`.
- **Login:** el código es de 6 dígitos y caduca en 10 min. Un 401 en `verificar-codigo` significa código incorrecto, no sesión expirada.
- `titles` y `logros` del usuario son JSON libre: no se asume su forma.

## Hallazgos de la Fase 4 (verificados leyendo código; no ejecutados)
- `GET /manhwa/:id/chapter/:chapter` (el segundo parámetro es el **número** de capítulo, no el id): imágenes `{full[], saver[], chapter, source}`; novela `{type:"novel", paragraphs[], full:[], saver:[]}`. Las URLs pueden ser relativas (`/api/manhwa/image?...`).
- `POST /progreso {mangaId, chapterId}` marca un capítulo como leído (requiere sesión); `GET /progreso/:mangaId` devuelve un array de `chapterId`. Umbral de la web: 95 %.
- **XP/nivel/títulos:** la web los calcula en el cliente (`useHistory.js`, `utils/gamification.js`) y los guarda con `PATCH /auth/profile`. El servidor no los otorga al marcar un capítulo. Sin replicar esa lógica, leer en Android no suma XP.
- El historial de lectura de la web es local (clave `history:<correo>`); en Android también es local (Room), no hay endpoint de historial.


## Descargas: limitación del proxy de imágenes

`GET /api/manhwa/image?url=` descarga la imagen completa en memoria y **ignora la cabecera `Range`**. Por eso la app no puede reanudar a mitad de una imagen: pausar/reanudar conserva las páginas ya completadas (verificadas en disco) y repite solo las que estaban a medias. No se simula reanudación por bytes. La lista de páginas se pide por **número** de capítulo (`/manhwa/:id/chapter/:chapterNumber`).
