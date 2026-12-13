# ANDROID_SIGNING_SETUP
Procedimiento general. **No verificado contra el repo ni ejecutado.** Nunca subas el `.jks`, su Base64 ni contraseñas al repositorio.

1. **Crear keystore** (una vez, en tu equipo): `keytool -genkeypair -v -keystore lyria-release.jks -alias lyria -keyalg RSA -keysize 4096 -validity 10000`
2. **Respaldar** el `.jks` y las contraseñas en dos lugares privados. Si lo pierdes no podrás actualizar instalaciones existentes.
3. **Ver alias**: `keytool -list -keystore lyria-release.jks`
4. **Base64** (Linux/Termux): `base64 -w0 lyria-release.jks > lyria-keystore-base64.txt` (archivo ignorado por Git).
5. **GitHub → Settings → Secrets and variables → Actions**: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
6. **Workflow**: decodificar el secreto a un archivo temporal en `$RUNNER_TEMP`, pasar rutas/contraseñas a Gradle por variables de entorno, borrar el temporal al final (`if: always()`), fallar con mensaje claro si falta un secreto. No usar `echo` de secretos.
7. **Verificar firma**: `apksigner verify --print-certs app-release.apk`; guardar la huella SHA-256 y comprobar que no cambia entre versiones.
8. **Actualizaciones**: mismo `applicationId`, misma firma y `versionCode` mayor.
9. **Errores comunes**: Base64 con saltos de línea, alias distinto, contraseña de clave ≠ contraseña de keystore.

`.gitignore` mínimo: `*.jks`, `*.keystore`, `*.p12`, `*.pfx`, `.env`, `.env.*`, `local.properties`, `lyria-keystore-base64.txt`.
