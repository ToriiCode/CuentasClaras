# Informe de la Solución — "Cuentas Claras"

---

## 1. Portada (Plantilla editable para entrega)

- **Institución**: Instituto Profesional / CFT Santo Tomás
- **Asignatura**: Programación Android
- **Evaluación**: Evaluación Sumativa Integradora (Unidades I, II y III)
- **Proyecto**: Cuentas Claras — Aplicación móvil de finanzas personales en Java
- **Integrantes**: *[Completar nombres del grupo]*
- **Docente**: *[Completar nombre del docente]*
- **Sede / Fecha**: *[Completar sede y fecha de entrega]*
- **Repositorio GitHub**: *[Pegar enlace al repositorio]*

---

## 2. Problemática y Objetivo de la Aplicación

### Problemática
Muchas personas y estudiantes registran sus gastos diarios de forma dispersa o solo cuando recuerdan revisarlos, lo que impide conocer su saldo real al día, identificar en qué categorías concentran el gasto y verificar si están respetando su presupuesto mensual, especialmente cuando no cuentan con conexión estable a Internet al momento de comprar.

### Objetivo
Desarrollar **Cuentas Claras**, una aplicación móvil nativa para Android en **Java** (arquitectura **MVVM**, `ViewBinding`, `minSdk 24`) que permita registrar ingresos y gastos de forma rápida y **offline** mediante **SQLite**, planificar presupuestos mensuales y metas de ahorro sincronizados por usuario en **Cloud Firestore**, proteger el acceso con **Firebase Authentication**, y enriquecer la experiencia con **sensor de luminosidad**, **geolocalización GPS + mapa OpenStreetMap (`osmdroid`)**, **foto de perfil circular**, **gráficos estadísticos (`MPAndroidChart`)** y **exportación CSV en segundo plano (`ExecutorService`)**.

---

## 3. Descripción de Funcionalidades, Interfaces y Mapa de Navegación

### Módulos Funcionales
1. **Splash y Autenticación (`SplashActivity`, `LoginActivity`)**: registro, inicio de sesión, mantención de sesión y cierre de sesión con Firebase Auth.
2. **Panel Principal (`DashboardActivity`)**: muestra la foto de perfil circular, saludo personalizado, saldo neto, ingresos, gastos, barra `ProgressBar` del presupuesto mensual, gráficos interactivos de torta/barras (`MPAndroidChart`), tabla resumen por categoría (`TableLayout`), cálculo del resumen mensual y exportación CSV en segundo plano (`ExecutorService`) y botón para compartir resumen.
3. **Gestión de Movimientos (`TransactionsActivity`)**: formulario con `RadioButton` (Gasto/Ingreso), `EditText` (monto y descripción), `Spinner` (categoría), `CheckBox` (recurrente), `RatingBar` ("¿Valió la pena?"), captura de coordenadas GPS en tiempo real y listado CRUD completo en `RecyclerView`.
4. **Presupuestos y Metas (`BudgetsGoalsActivity`)**: pestañas para CRUD remoto en Cloud Firestore de presupuestos mensuales y metas de ahorro por usuario, con validaciones, prevención de duplicados y confirmación mediante `AlertDialog` antes de eliminar.
5. **Mapa de Gastos (`ExpenseMapActivity`)**: mapa interactivo con `osmdroid` (sin API key) que grafica cada movimiento geolocalizado, permite centrar en la ubicación GPS actual (`FusedLocationProviderClient`) y abrir la ubicación en Maps externo.
6. **Perfil y Ajustes (`ProfileSettingsActivity`)**: captura de foto de perfil con cámara (`FileProvider` + permiso `CAMERA`) o galería (Photo Picker / `ACTION_PICK`), recorte circular y almacenamiento interno, Switch para tema automático por sensor de luminosidad (`Sensor.TYPE_LIGHT` con histéresis `<20 lx` / `>45 lx` y manejo de dispositivos sin sensor), modo oscuro manual, envío de reporte por correo (`mailto:`) y cierre de sesión.

### Cobertura de Layouts y Widgets Obligatorios
- **Layouts**: `ConstraintLayout`, `LinearLayout`, `TableLayout` (tabla de gastos por categoría en Dashboard).
- **Widgets**: `TextView`, `EditText`, `Button`, `CheckBox`, `RadioButton`, `ProgressBar`, `RatingBar`, `ImageView`, `Spinner`, `RecyclerView`, `ScrollView` / `NestedScrollView`, `CardView`.

### Mapa de Navegación (Mermaid)

```mermaid
flowchart TD
    Splash["SplashActivity (Verifica sesión y aplica tema)"]
    Login["LoginActivity (Inicio de sesión / Registro Firebase Auth)"]
    Dashboard["DashboardActivity (Saldo, Foto, ProgressBar, Gráficos, TableLayout)"]
    Transactions["TransactionsActivity (CRUD SQLite + GPS)"]
    Budgets["BudgetsGoalsActivity (CRUD Presupuestos y Metas Firestore)"]
    Map["ExpenseMapActivity (Mapa osmdroid + GPS)"]
    Profile["ProfileSettingsActivity (Foto, Sensor Luz, Correo, Logout)"]

    Splash -->|"Sin sesión"| Login
    Splash -->|"Sesión activa"| Dashboard
    Login -->|"putExtra: EXTRA_IS_NEW_USER"| Dashboard
    Dashboard -->|"putExtra: filtro y formulario"| Transactions
    Dashboard -->|"putExtra: mes y gasto acumulado"| Budgets
    Dashboard -->|"putExtra: título mapa"| Map
    Dashboard -->|"putExtra: email y saldo"| Profile
    Transactions -->|"putExtra: lat, lng y título"| Map
    Profile -->|"Cerrar sesión"| Login
```

---

## 4. Almacenamiento SQLite, Firebase y Servicios Implementados

### Estrategia Híbrida y Justificación
- **SQLite (`DatabaseHelper` — `SQLiteOpenHelper`)**:
  - Tablas: `transactions` (gastos e ingresos diarios, con campos `is_recurring`, `worth_it_rating`, `latitude`, `longitude`, `has_location`) y `user_profile` (nombre local, correo, `photo_path` apuntando al almacenamiento interno privado `filesDir/profile/`).
  - **Por qué SQLite**: el registro diario de compras debe funcionar sin depender de conectividad móvil, ofrecer respuesta instantánea en consultas/agregaciones locales y mantener referencias a archivos locales de imagen.
- **Cloud Firestore (`data/FirebaseManager.java`)**:
  - Colecciones aisladas por usuario: `users/{uid}/budgets` (presupuestos mensuales) y `users/{uid}/savingsGoals` (metas de ahorro).
  - **Por qué Firestore**: son registros de planificación de mediano/largo plazo que requieren respaldo en la nube asociado al usuario autenticado y reglas de acceso por cuenta (`firestore.rules`).
- **Firebase Authentication (`data/FirebaseManager.java`)**:
  - Registro, inicio de sesión, mantención de sesión y cierre de sesión mediante correo y contraseña.

---

## 5. Informe de Pruebas y Seguridad

El detalle completo de la tabla de 5 pruebas (Navegación, Validaciones, CRUD SQLite, CRUD Firestore, Seguridad y permisos), hallazgos, acciones correctivas, pruebas unitarias JUnit y pruebas de seguridad controladas se documenta en [`PRUEBAS.md`](./PRUEBAS.md).

Resumen de medidas de seguridad aplicadas:
- **Aislamiento por usuario en Cloud Firestore (`firestore.rules`)**: solo el dueño autenticado (`request.auth.uid == userId`) puede leer/escribir sus presupuestos y metas; cualquier otra ruta queda denegada por defecto y los documentos son validados con `hasOnly`/`hasAll`, tipos estrictos y rangos numéricos positivos.
- **Prevención de SQL Injection**: todas las operaciones en `data/DatabaseHelper.java` emplean `ContentValues` y consultas parametrizadas (`?` + `selectionArgs`).
- **Protección de credenciales**: `app/google-services.json` y keystores están excluidos en `.gitignore`; el repositorio solo incluye `app/google-services.json.example`.
- **Permisos en tiempo de ejecución y FileProvider**: `CAMERA`, `ACCESS_FINE_LOCATION` y `ACCESS_COARSE_LOCATION` se solicitan en runtime con manejo gracioso de denegación, y el intercambio de archivos de cámara/CSV se realiza exclusivamente mediante `androidx.core.content.FileProvider`.

---

## 6. Guía Rápida para la Defensa Presencial (5 minutos)

1. **Inicio y Auth**: mostrar `SplashActivity` -> registro/login en `LoginActivity` -> reinicio de app comprobando mantención de sesión.
2. **SQLite offline + GPS**: activar modo avión, crear un gasto con `RadioButton`, `Spinner`, `CheckBox`, `RatingBar` y captura GPS; editar y eliminar un registro.
3. **Foto de perfil + Sensor de luz**: en `ProfileSettingsActivity`, tomar/seleccionar foto circular (ver reflejo en Dashboard) y activar el Switch de sensor de luz cambiando lux en el emulador (`<20 lx` vs `>45 lx`).
4. **Firestore + Seguridad**: crear/editar/eliminar presupuesto y meta (mostrando `AlertDialog` y el avance del `ProgressBar` en Dashboard) y mostrar `firestore.rules`.
5. **Mapa, Gráficos y Threads**: abrir `ExpenseMapActivity` (`osmdroid` + botón Maps externo), alternar `PieChart`/`BarChart` en Dashboard, ejecutar resumen/CSV en segundo plano (`ExecutorService` + `ProgressBar`) y compartir resumen.

---

## 7. Conclusión y Oportunidades de Mejora

**Cuentas Claras** integra de manera coherente y funcional todos los contenidos evaluados en las tres unidades del curso: diseño de interfaces Material 3 claro/oscuro, arquitectura MVVM en Java, navegación con Intents explícitos e implícitos, concurrencia con `ExecutorService`, sensores con histéresis, geolocalización con mapa libre (`osmdroid`), multimedia (foto circular y gráficos) y persistencia dual SQLite + Firebase con medidas concretas de validación y seguridad.

**Oportunidades de mejora futuras**:
- Incorporar recordatorios locales (`WorkManager` + notificaciones) para gastos recurrentes próximos a vencer.
- Exportación de reportes en formato PDF además de CSV.
- Filtros avanzados por rango de fechas y búsqueda textual en el historial local.
