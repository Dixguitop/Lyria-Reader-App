# LYRIA ANDROID — GAP AUDIT (Etapa A)

Fecha: 2026-12-13  
Proyectos: Lyria-Reader-App · LyriaWeb · Lyria-Server

## Resumen

| Métrica | Valor |
|--------|------|
| Funciones web inventariadas (alto nivel) | ~45 |
| Implementadas y verificables en Android | ~18 |
| Incompletas / visual-only | ~12 |
| Ausentes (MISSING) | ~15 |
| Bloqueadas por API/fase | ~5 |

## Hallazgos prioritarios

1. **Descargas en bottom bar** → CORREGIDO en esta sesión (movido al drawer).
2. **Sin menú lateral** → CORREGIDO (SideDrawer nativo animado).
3. **Bottom tabs no coinciden con web** → Parcial (Home/Search/Library/Profile; falta Calendar).
4. **Intro estática** → CORREGIDO (secuencia scale/alpha animada).
5. **Onboarding contraste** → Mejorado (Body fuerza onSurface).
6. **Perfil incompleto** → Mejorado visualmente; edición username/bio/avatar aún requiere API client.
7. **Selección múltiple capítulos** → PENDIENTE (preparada strings; falta wiring en DetailScreen).
8. **Personalización profunda** → Placeholder por sección en drawer.
9. **Lyria AI completa** → Solo consentimiento; resto Fase 6.
10. **Lector** → Buena base de ajustes; revisar paridad fina vs panel web.

## Matriz (extracto)

| Área | Función web | Estado Android | Diferencia | Corrección | Estado |
|------|-------------|----------------|------------|------------|--------|
| Nav | Bottom tabs sin Downloads | Antes: Downloads en bar | Regla violada | Quitar de TopLevel | FIXED |
| Nav | Drawer Explorar/Pers/Config/AI/Info | MISSING | Sin panel | SideDrawer + rutas | FIXED |
| Intro | Animación entrada | VISUAL_ONLY | Estático | Animatable sequence | FIXED |
| Onboarding | Texto legible | BROKEN (capturas) | Bajo contraste | onSurface explícito | FIXED |
| Perfil | Stats/logros/tabs | INCOMPLETE | Solo básicos | UI mejorada | PARTIAL |
| Perfil | Editar username/bio/avatar | MISSING | Sin client API | Documentado | PENDING |
| Capítulos | Long-press multi-select | MISSING | — | Strings + diseño | PENDING |
| Ajustes | Apariencia/fuente/wallpaper… | MISSING | Solo IA+versión | Sección placeholder | PARTIAL |
| Lector | Panel completo | INCOMPLETE | Revisar web | Auditar fino | PENDING |
| AI | Proveedores/voz/historial | MISSING | Fase 6 | — | BLOCKED |
| Descargas | Centro de control | MISSING | Fase 5 | Ruta en drawer lista | PREP |

## Riesgos

- Icons: material-icons-core solo; algunos iconos sustituidos.
- Profile update: backend soporta; Android no tiene método aún.
- Calendar tab web: no implementado nativo.

