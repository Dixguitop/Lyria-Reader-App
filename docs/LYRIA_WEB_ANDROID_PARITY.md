# LYRIA WEB ↔ ANDROID PARITY MATRIX

Actualizado tras sesión de corrección (2026-12-13).

## Navegación

| Elemento | Web | Android (antes) | Android (ahora) |
|----------|-----|-----------------|-----------------|
| Bottom tabs | Home, Search, Calendar, Library, Profile | Home, Search, Library, **Downloads**, Profile | Home, Search, Library, Profile |
| Drawer | Explorar, Personalización, Config, Lyria AI, Info | No | Sí (SideDrawer animado) |
| Descargas | No en bottom | En bottom | Solo en drawer → ruta placeholder Fase 5 |
| Menú hamburguesa | Sí | No | Sí (TopAppBar) |

## Intro / Onboarding

| Elemento | Estado |
|----------|--------|
| Imagen aleatoria por sesión | Implementado (IntroSession) |
| Animación de entrada | Implementada (scale + alpha secuencial) |
| Contraste texto onboarding | Mejorado (onSurface forzado) |
| Carpeta SAF + géneros + IA consent | Implementado |

## Perfil

| Campo | Web | Android |
|-------|-----|---------|
| Avatar | Editable | Solo visual |
| Username | Editable | Solo visual |
| Bio | Editable | Solo visual |
| activeTitle / rank | Sí | Visual |
| XP / level | Sí | Sí |
| Stats / logros / tabs | Sí | Parcial / pendiente |

## Lector

| Opción | Android |
|--------|---------|
| Modo vertical / página | Sí |
| Dirección LTR/RTL | Sí |
| Zoom | Sí |
| Calidad alta/ahorro | Sí |
| Tema claro/oscuro/sepia | Sí |
| Auto-scroll + velocidad | Sí |
| Fullscreen / immersive | Parcial |
| Preferencias persistentes | Sí (DataStore) |

## Capítulos

| Función | Estado |
|---------|--------|
| Abrir con tap | Sí |
| Long-press multi-select | Implementado (UI + estado) |
| Acciones sobre selección | Marcar leído/descargar: pendiente (Fase 5 / progress API) |

## Lyria AI

| Función | Estado |
|---------|--------|
| Consentimiento | Sí |
| Chat / proveedores / voz | Fase 6 |

