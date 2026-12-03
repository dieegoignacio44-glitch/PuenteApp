# PuenteApp — Control del puente levadizo (Android + IoT)

Aplicación Android en **Java** para monitorear y controlar la **maqueta del puente levadizo** del proyecto IoT.
Se conecta al **Arduino UNO por cable USB (OTG)**: muestra en vivo si viene un barco, el estado del puente y del
semáforo, permite abrir, cerrar y activar una parada de emergencia, guarda un **historial offline (SQLite)** y
registra **incidencias en la nube (Cloud Firestore)**. Incluye un **modo simulación** para usarla sin la maqueta.

**Asignatura:** Programación Android · **Profesor:** Pedro Gatica
**Integrantes:** Marcial Soto · Gustavo Díaz · Diego Godoy
**Proyecto IoT (maqueta):** Gustavo Díaz y Marcial Soto

---

## Cómo se conecta con la maqueta

```
Arduino UNO (sensor HC-SR04, servo SG90, semáforo, botón)
      │  cable USB-B ↔ USB-C (OTG), 9600 baudios
      ▼
PuenteApp ──► SQLite (historial en el celular)
          └─► Cloud Firestore (incidencias y último estado del puente)
```

**Protocolo** (texto, un mensaje por línea):

| Dirección | Mensajes |
|---|---|
| Arduino → app | `PUENTE:ABIERTO` / `PUENTE:CERRADO`, `SEMAFORO:ROJO` / `SEMAFORO:VERDE`, `BARCO:1` / `BARCO:0`, `DIST:<cm>`, `EMERGENCIA:1` / `EMERGENCIA:0`, `BOTON:1` |
| App → Arduino | `ABRIR`, `CERRAR`, `AUTO`, `EMERGENCIA`, `NORMAL` |

El código del Arduino y el circuito para simular en Wokwi están en [`arduino/puente_levadizo`](arduino/puente_levadizo).

---

## Funcionalidades

| Pantalla | Qué hace | Tecnología |
|---|---|---|
| Login | Registro, inicio y cierre de sesión. Valida formato de correo y largo de contraseña. | Firebase Authentication, ConstraintLayout |
| Panel del puente | Estado en vivo, dibujo animado del puente y semáforo, abrir/cerrar/automático/emergencia. Agitar el celular = parada de emergencia. Alarma sonora al abrir. | USB serial (hilo de lectura), Thread de simulación, acelerómetro, ObjectAnimator, MediaPlayer, TableLayout |
| Historial | Cada apertura, cierre, barco y emergencia se guarda automáticamente. Se pueden agregar eventos manuales, editarlos, marcarlos como revisados y eliminarlos. Filtro por tipo. | SQLite + ExecutorService, RecyclerView + CardView, RadioButton, CheckBox, Spinner |
| Incidencias | Reportar fallas de la maqueta (componente, gravedad, resuelta), editar, enviar por correo, compartir y eliminar con confirmación. | Cloud Firestore, Spinner, RatingBar, CheckBox, ScrollView |
| Ubicación | Marcar con GPS dónde está la maqueta (ej. stand de la feria), verla en el mapa y calcular la distancia. | LocationManager, osmdroid (mapa de calles de Esri), TableLayout |

### ¿Qué se guarda en SQLite y qué en Firestore?

- **SQLite (celular):** el historial de eventos. Se genera muy seguido (cada barco) y debe funcionar aunque en la feria no haya internet.
- **Firestore (nube):** las incidencias (reportes que el equipo revisa desde cualquier celular) y el último estado del puente (para verlo a distancia). Protegidos por usuario con reglas de seguridad ([`firestore.rules`](firestore.rules)).

---

## Requisitos de ejecución

| Elemento | Versión |
|---|---|
| Android Studio | Panda 1 (2025.3.1) o superior |
| Android Gradle Plugin (AGP) | 9.0.1 |
| Gradle | 9.2.1 |
| Java | 11 |
| compileSdk / targetSdk | 36 (Android 16) |
| minSdk | 24 (Android 7.0) |
| Firebase BoM | 33.7.0 (Firestore + Auth) |
| USB serial | `com.github.mik3y:usb-serial-for-android:3.10.0` (JitPack) |
| Mapa | `org.osmdroid:osmdroid-android:6.1.20` |

Permisos: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` (en tiempo de ejecución) y permiso USB (lo pide Android al conectar el Arduino).

**Hardware:** celular con USB OTG y un cable **USB-C a USB-B** (o adaptador OTG + cable del Arduino).

### Cómo compilar

1. Clonar el repositorio y abrirlo en Android Studio.
2. Poner el archivo `google-services.json` del proyecto Firebase en la carpeta `app/` (Authentication con correo/contraseña y Cloud Firestore habilitados).
3. **Sync** y **Run ▶**.
4. APK: **Build → Generate App Bundles or APKs → Generate APKs** → `app/build/outputs/apk/debug/app-debug.apk`.

---

## Activities

| Activity | Pantalla |
|---|---|
| `LoginActivity` | Inicio de sesión y registro (inicio de la app) |
| `PanelActivity` | Panel en vivo del puente |
| `HistorialActivity` | Historial offline (SQLite) |
| `IncidenciasActivity` | Lista de incidencias (Firestore) |
| `IncidenciaFormActivity` | Crear, editar, compartir y eliminar una incidencia |
| `UbicacionActivity` | GPS y mapa de la maqueta |

## Listado de Intents

**Explícitos (6)**

| Desde → Hacia | Para qué |
|---|---|
| `LoginActivity` → `PanelActivity` | Entrar después de iniciar sesión |
| `PanelActivity` → `HistorialActivity` | Ver el historial |
| `PanelActivity` → `IncidenciasActivity` | Ver las incidencias |
| `PanelActivity` → `UbicacionActivity` | Ver la ubicación de la maqueta |
| `IncidenciasActivity` → `IncidenciaFormActivity` (con `putExtra`) | Nueva incidencia, o editar enviando id, título, descripción, componente, gravedad, resuelta y fecha |
| `PanelActivity` → `LoginActivity` | Volver al login al cerrar sesión |

**Implícitos (6)**

| Acción | Dónde | Qué abre |
|---|---|---|
| `ACTION_SEND` | Panel → Compartir estado | WhatsApp, correo, etc. |
| `ACTION_SENDTO` (`mailto:`) | Incidencia → Enviar por correo | App de correo con el reporte |
| `ACTION_SEND` | Incidencia → Compartir | WhatsApp, correo, etc. |
| `ACTION_VIEW` (`geo:`) | Ubicación → Abrir en Maps | App de mapas |
| `ACTION_DIAL` (`tel:`) | Ubicación → Llamar encargado | Marcador telefónico |
| `ACTION_VIEW` (`https:`) | Ubicación → Abrir simulador Wokwi | Navegador |

---

## Pasos de prueba

1. **Login:** correo sin "@" → error de formato. Registrar un correo nuevo → entra al panel.
2. **Panel en modo simulación:** marcar "Modo simulación" → cada ~20 s se acerca un barco: se ve el barco, el semáforo pasa a rojo, el puente se levanta con animación y suena la alarma; luego se cierra y vuelve el verde.
3. **Órdenes:** Abrir / Cerrar (si hay barco pide confirmación) / Automático. Agitar el celular → parada de emergencia (banner rojo); "Desactivar emergencia" vuelve a normal.
4. **Maqueta real:** conectar el Arduino con el cable OTG → "Conectar Arduino (USB)" → aceptar el permiso → el panel muestra lo que detecta el sensor; los botones mueven el servo.
5. **Historial (SQLite):** en modo avión, ver los eventos registrados, agregar uno manual, editarlo, marcarlo como revisado y eliminarlo. Cerrar y abrir la app → siguen ahí.
6. **Incidencias (Firestore):** crear una (componente, gravedad), intentar otra con el mismo título → aviso de duplicado, editarla, enviarla por correo, compartirla y eliminarla (pide confirmación).
7. **Ubicación:** "Obtener mi ubicación" (pide permiso) → "Marcar aquí la maqueta" → distancia y marcadores en el mapa. Probar Maps, Llamar y Wokwi.
8. **Seguridad:** iniciar sesión con otra cuenta → no se ven las incidencias de la primera. Cerrar sesión → vuelve al login.

---

## Capturas

| Login | Panel | Historial | Incidencias |
|---|---|---|---|
| ![Login](docs/capturas/login.png) | ![Panel](docs/capturas/panel.png) | ![Historial](docs/capturas/historial.png) | ![Incidencias](docs/capturas/incidencias.png) |
