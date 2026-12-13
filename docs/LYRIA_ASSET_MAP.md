# LYRIA_ASSET_MAP — correspondencia recurso ↔ pantalla

| Recurso en app | Origen | Uso | Notas |
|---|---|---|---|
| `drawable-nodpi/intro_01.webp` | 219590.png | **Solo intro** | alfa, 986×1024 |
| `intro_02`–`intro_05`, `intro_09`–`intro_15` | 227081–83, 227085, 227089–95 (PNG) | **Solo intro** | alfa, 1024², WebP q82 |
| `intro_06`–`intro_08` | 227086–88 (JPG) | **Solo intro** | fondo blanco eliminado por relleno desde los bordes; **pueden quedar huecos blancos entre mechones de pelo**. Mejor si se aportan PNG con alfa |
| `ic_launcher_foreground.webp` + `mipmap-anydpi-v26/ic_launcher*.xml` | 219607.png | Icono del launcher (adaptativo, fondo `#0B0709`) | arte al 62 % del lienzo (zona segura) |
| `lyria_maintenance.webp` | 225898.webp | Pantalla de mantenimiento (`MaintenanceState`, usada ante 503 con `maintenance:true`) | |

Regla verificada por `IntroIsolationTest`: ninguna referencia a `intro_*` fuera de `ui/intro/` y ningún otro recurso lleva "intro" en el nombre.
