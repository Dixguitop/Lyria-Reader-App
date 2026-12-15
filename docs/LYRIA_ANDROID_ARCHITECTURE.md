# LYRIA_ANDROID_ARCHITECTURE — PROPUESTA (no validada contra el repo Android)
No se fijan `applicationId`, `minSdk`, `targetSdk`, `compileSdk`, Kotlin/Gradle/JDK hasta leer el repo; se respetarán los existentes.

- Kotlin, Compose + Material 3, Navigation Compose, MVVM, capas presentación/dominio/datos.
- Red: OkHttp + Retrofit (+ kotlinx.serialization o Moshi), interceptor de `Authorization`, timeouts largos por cold start, manejo de 401/429/503-mantenimiento.
- SSE del chat: lector propio sobre OkHttp (`text/event-stream`); voz: WebSocket OkHttp.
- Room: capítulos descargados, cola de descargas, posición de lectura, historial local, automatizaciones y su historial. DataStore: preferencias. Sesión/JWT: EncryptedSharedPreferences/Keystore.
- Descargas: WorkManager (+ foreground service `dataSync` si hace falta), archivos en la carpeta SAF elegida (`DocumentFile`), estructura `obra/capítulo/NNN.ext`, manifiesto por capítulo para verificar integridad.
- Coil para imágenes; lector con `LazyColumn` y prefetch acotado.
- Widgets: Glance leyendo solo Room/DataStore (sin red).
- IA: cliente SSE → eventos `ui_action` → `NavigationController`/casos de uso locales; confirmaciones en UI antes de acciones `confirm`.
- Hilt solo si el repo ya lo usa o aporta valor claro.
- Módulos: se decidirá tras auditar el repo; no se crean módulos vacíos.
