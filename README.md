# Cuentas Claras — App de Finanzas Personales (Android / Java)

Aplicación móvil Android desarrollada en **Java** con arquitectura **MVVM**, **ViewBinding**, persistencia local **SQLite**, servicios en la nube **Firebase (Authentication + Cloud Firestore)**, **sensor de luminosidad con histéresis**, **GPS + mapa OpenStreetMap (`osmdroid`)**, **foto de perfil circular** y **gráficos estadísticos (`MPAndroidChart`)**.

---

## 1. Versiones y Requisitos de Ejecución

| Componente | Versión / Especificación |
| :--- | :--- |
| **Lenguaje** | Java 17 (`sourceCompatibility` / `targetCompatibility` 17) |
| **Arquitectura** | MVVM (`ViewModel`, `LiveData`, `Repository`) + `ViewBinding` |
| **Android Gradle Plugin (AGP)** | `8.7.3` |
| **Gradle Wrapper** | `8.9` |
| **minSdk / targetSdk / compileSdk** | `24` (Android 7.0) / `34` / `35` |
| **UI** | Material Design 3 (`Theme.Material3.DayNight.NoActionBar`) Claro y Oscuro |
| **Base de datos local** | SQLite nativo (`SQLiteOpenHelper` con consultas parametrizadas) |
| **Servicios Firebase** | `firebase-bom:33.7.0`, `firebase-auth`, `firebase-firestore` |
| **GPS y Mapas** | `play-services-location:21.3.0` + `osmdroid-android:6.1.20` (sin API key) |
| **Gráficos** | `MPAndroidChart:v3.1.0` |

### Requisitos previos
- Android Studio Ladybug o superior (con JBR / JDK 17 o 21).
- Emulador Android (API 24+) o dispositivo físico con Google Play Services.
- Proyecto en [Firebase Console](https://console.firebase.google.com) con **Authentication (Correo/Contraseña)** y **Cloud Firestore** habilitados.

---

## 2. Configuración de Firebase (Seguridad)

Por seguridad, `app/google-services.json` está excluido en `.gitignore` y **no se incluye en el repositorio**.

1. Crea un proyecto en Firebase Console llamado `Cuentas Claras`.
2. Registra una app Android con el paquete exacto **`com.cuentasclaras.app`**.
3. Descarga `google-services.json` y cópialo en `app/google-services.json` (puedes revisar el formato en `app/google-services.json.example`).
4. Activa **Authentication -> Sign-in method -> Correo electrónico/contraseña**.
5. Crea **Firestore Database** en modo producción y pega el contenido del archivo [`firestore.rules`](./firestore.rules) en la pestaña **Reglas** -> **Publicar**.

---

## 3. Justificación de Almacenamiento: SQLite vs. Cloud Firestore

- **SQLite local (`data/DatabaseHelper.java`)**:
  - Almacena **gastos/ingresos diarios**, **bóveda de ahorros** y **datos de perfil local (incluyendo la ruta interna de la foto de perfil)**.
  - **Justificación**: los movimientos cotidianos se registran y consultan con alta frecuencia, deben operar **100% offline** sin latencia de red y la foto de perfil referencia un archivo privado almacenado en el almacenamiento interno del dispositivo (`filesDir/profile/`).
- **Cloud Firestore (`data/FirebaseManager.java`)**:
  - Almacena **presupuestos mensuales** (`users/{uid}/budgets`) y **metas de ahorro** (`users/{uid}/savingsGoals`).
  - **Justificación**: son datos de planificación financiera de menor frecuencia de escritura que se benefician de respaldo en la nube por cuenta autenticada, protegidos con aislamiento estricto por `request.auth.uid` mediante `firestore.rules`.

### Estructura MVVM (5 Carpetas Planas)
- `model/` — Modelos de datos (`Transaction`, `UserProfile`, `SavingsEntry`, `Budget`, `SavingsGoal`).
- `view/` — Pantallas (`Activities`) y adaptadores de `RecyclerView`.
- `viewmodel/` — `ViewModels` con `LiveData` y `ResourceState`.
- `data/` — `DatabaseHelper` (SQLite), `FirebaseManager` (Auth + Firestore), `AppPreferences`, `AppExecutors` y `BankNotificationListenerService`.
- `util/` — `InputValidator`, `FinanceUtils`, `ImageUtils`, `LightSensorThemeManager`, `LocationHelper` y `BankNotificationHelper`.

---

## 4. Listado de Intents Implementados

### Intents Explícitos (5 — con transferencia de datos `putExtra`)
1. `LoginActivity` -> `DashboardActivity`: envía `EXTRA_IS_NEW_USER` (boolean) para mostrar mensaje de bienvenida en registros nuevos.
2. `DashboardActivity` -> `TransactionsActivity`: envía `EXTRA_FILTER_TYPE` y `EXTRA_OPEN_FORM`.
3. `DashboardActivity` -> `BudgetsGoalsActivity`: envía `EXTRA_CURRENT_MONTH` (`AAAA-MM`) y `EXTRA_MONTH_EXPENSE_TOTAL` (double).
4. `TransactionsActivity` / `DashboardActivity` -> `ExpenseMapActivity`: envía `EXTRA_FOCUS_LAT`, `EXTRA_FOCUS_LNG` y `EXTRA_FOCUS_TITLE` para centrar el mapa en un gasto específico.
5. `DashboardActivity` -> `ProfileSettingsActivity`: envía `EXTRA_USER_EMAIL` y `EXTRA_CURRENT_BALANCE`.

### Intents Implícitos (5 — todos funcionales)
1. **Tomar foto con cámara**: `ActivityResultContracts.TakePicture` (`MediaStore.ACTION_IMAGE_CAPTURE`) usando `FileProvider` y permiso `CAMERA` en tiempo de ejecución.
2. **Elegir imagen de galería**: Photo Picker (`PickVisualMedia` en Android 13+) con respaldo `Intent.ACTION_PICK` en API 24–32.
3. **Compartir resumen / CSV**: `Intent.ACTION_SEND` con `Intent.createChooser` (texto de resumen mensual y archivo CSV vía `FileProvider`).
4. **Enviar correo electrónico**: `Intent.ACTION_SENDTO` con `Uri.parse("mailto:...")` para enviar el reporte financiero por correo.
5. **Abrir app de mapas externa**: `Intent.ACTION_VIEW` con `Uri.parse("geo:lat,lng?q=lat,lng(etiqueta)")` desde el mapa de gastos.

---

## 5. Mapa de Navegación (Mermaid)

```mermaid
flowchart TD
    Splash["SplashActivity (Verifica sesión y aplica tema)"]
    Login["LoginActivity (Inicio de sesión / Registro Firebase Auth)"]
    Dashboard["DashboardActivity (Foto, Saldo, ProgressBar, Gráficos, TableLayout)"]
    Transactions["TransactionsActivity (CRUD SQLite + GPS)"]
    Budgets["BudgetsGoalsActivity (CRUD Presupuestos y Metas Firestore)"]
    Map["ExpenseMapActivity (Mapa osmdroid + GPS)"]
    Profile["ProfileSettingsActivity (Foto, Sensor Luz, Correo, Logout)"]

    Splash -->|"Sin sesión"| Login
    Splash -->|"Sesión activa"| Dashboard
    Login -->|"Acceso OK (putExtra)"| Dashboard
    Dashboard -->|"Gastos e Ingresos (putExtra)"| Transactions
    Dashboard -->|"Presupuestos y Metas (putExtra)"| Budgets
    Dashboard -->|"Mapa de Gastos (putExtra)"| Map
    Dashboard -->|"Perfil y Ajustes (putExtra)"| Profile
    Transactions -->|"Ubicar gasto (putExtra)"| Map
    Profile -->|"Cerrar sesión"| Login
```

---

## 6. Pasos de Prueba Rápidos

1. **Registro e inicio de sesión**: crea un usuario en `LoginActivity`, cierra la app y vuelve a abrirla para confirmar que `SplashActivity` mantiene la sesión.
2. **SQLite offline**: activa modo avión, registra 2 gastos (uno con `CheckBox` recurrente y `RatingBar`) y 1 ingreso en `TransactionsActivity`; edita uno, elimina otro y reinicia la app para validar persistencia.
3. **Foto de perfil**: en `ProfileSettingsActivity`, captura una foto con **Cámara** (acepta/deniega permiso para probar ambos caminos) o elige de **Galería**; comprueba el recorte circular en Perfil y Dashboard, y prueba eliminarla.
4. **Firestore**: con Internet activo, abre `BudgetsGoalsActivity`, crea un presupuesto para el mes actual y una meta de ahorro, valida rechazo de duplicados, edita y elimina confirmando en el `AlertDialog`.
5. **Sensor de luminosidad**: activa el Switch en Ajustes y varía el sensor *Light* en los controles extendidos del emulador (`< 20 lx` -> modo oscuro; `> 45 lx` -> modo claro; entre `20` y `45 lx` -> sin parpadeo).
6. **GPS y Mapa**: captura ubicación GPS en un gasto y ábrelo en `ExpenseMapActivity` (`osmdroid`); pulsa **Mi ubicación** y **Abrir en Maps**.
7. **Gráficos y Threads**: en `DashboardActivity`, alterna entre **Torta** y **Barras**, pulsa **Calcular resumen (2.º plano)** y **Exportar CSV** comprobando el `ProgressBar` sin congelar la UI.

Ver informe formal completo y tabla oficial de pruebas en [`docs/Informe_Solucion_Cuentas_Claras.pdf`](./docs/Informe_Solucion_Cuentas_Claras.pdf).

---

## 7. Instrucciones para Generar el APK

### Opción A — Desde Android Studio
1. Abre la carpeta del proyecto en Android Studio y espera a que finalice la sincronización Gradle.
2. Asegúrate de tener tu `app/google-services.json` en `app/`.
3. En el menú superior selecciona **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.
4. El APK quedará generado en `app/build/outputs/apk/debug/app-debug.apk`.

### Opción B — Desde Terminal (Windows PowerShell)
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat testDebugUnitTest assembleDebug
```
El archivo instalable quedará en:
`app/build/outputs/apk/debug/app-debug.apk`

Para compilar versión **Release** firmada:
`Build -> Generate Signed App Bundle / APK -> APK` en Android Studio (creando o seleccionando tu keystore `.jks`, que está ignorado por `.gitignore`).

---

## 8. Capturas de Pantalla (Espacio para 4 evidencias)

Guarda tus capturas en `docs/capturas/` con los siguientes nombres para que se muestren automáticamente en GitHub:

| 1. Login / Registro y Dashboard (Tema Claro) | 2. Dashboard (Tema Oscuro, Gráficos y TableLayout) |
| :---: | :---: |
| ![Captura 1 - Dashboard Claro](docs/capturas/01_dashboard_claro.png) | ![Captura 2 - Dashboard Oscuro](docs/capturas/02_dashboard_oscuro.png) |

| 3. Movimientos SQLite y Presupuestos Firestore | 4. Mapa de Gastos (osmdroid) y Perfil con Foto |
| :---: | :---: |
| ![Captura 3 - CRUD SQLite y Firestore](docs/capturas/03_movimientos_firestore.png) | ![Captura 4 - Mapa y Perfil](docs/capturas/04_mapa_perfil.png) |
