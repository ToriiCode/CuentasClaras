# Tabla e Informe de Pruebas — "Cuentas Claras"

## 1. Matriz Oficial de Pruebas (5 Categorías Obligatorias)

| Prueba | Resultado esperado | Resultado obtenido | Hallazgo / acción |
| :--- | :--- | :--- | :--- |
| **1. Navegación** | `SplashActivity` redirige a `LoginActivity` sin sesión o a `DashboardActivity` con sesión activa. Los 5 Intents explícitos transfieren extras (`putExtra`) correctamente entre Dashboard, Movimientos, Presupuestos/Metas, Mapa y Perfil, y los 5 Intents implícitos (Cámara, Galería, Compartir, Correo, Maps) abren apps externas sin cierres inesperados. | Navegación completa y trazable entre las 7 Activities (`Splash` + 6 funcionales). Al rotar pantallas (`LoginActivity`, `TransactionsActivity`), `onSaveInstanceState` conserva el estado del formulario/edición. | Se añadió manejo `try/catch` en todos los Intents implícitos (`mailto:`, `geo:`, `ACTION_SEND`, cámara) para mostrar un `Snackbar` claro si el dispositivo/emulador no tiene una app compatible instalada. |
| **2. Validaciones** | Los formularios rechazan campos vacíos, correos inválidos, contraseñas menores a 6 caracteres, montos `<= 0` o no numéricos, meses fuera de `AAAA-MM` y registros duplicados (presupuestos por mes+categoría, metas con mismo nombre y gastos repetidos en <60 s). | `InputValidator` validado mediante pruebas unitarias JUnit (`InputValidatorTest`: 6/6 aprobadas) y validaciones activas en `AuthViewModel`, `TransactionsViewModel`, `BudgetsGoalsViewModel` y `ProfileViewModel`. | Se incorporó normalización de texto (espacios y mayúsculas) y aceptación de coma/punto decimal (`15990,5`) para evitar rechazos innecesarios por teclado regional en español. |
| **3. CRUD SQLite** | Crear, listar, actualizar y eliminar gastos/ingresos y perfil local (incluyendo ruta interna de foto de perfil circular) persistiendo los datos al cerrar y reabrir la aplicación sin conexión a Internet. | Operaciones CRUD completas implementadas con `SQLiteOpenHelper` (`DatabaseHelper`, `TransactionLocalDao`, `UserProfileLocalDao`) ejecutadas en `AppExecutors.diskIO()` sin bloquear la UI. | Se reemplazó cualquier concatenación SQL por `ContentValues` y consultas parametrizadas (`?` + `selectionArgs`), verificando además `user_id` en `UPDATE`/`DELETE` para aislar cuentas locales. |
| **4. CRUD Firestore** | Crear, consultar, editar y eliminar presupuestos mensuales (`users/{uid}/budgets`) y metas de ahorro (`users/{uid}/savingsGoals`), actualizando automáticamente los listados, refrescando el `ProgressBar` del Dashboard y pidiendo confirmación (`AlertDialog`) antes de eliminar. | `FirestoreDataSource` y `BudgetsGoalsViewModel` envían mapas cerrados exactos compatibles con `firestore.rules`, refrescan la vista tras cada operación y muestran `AlertDialog` previo a cada eliminación. | Se tradujeron los códigos `PERMISSION_DENIED` y `UNAVAILABLE` de `FirebaseFirestoreException` a mensajes comprensibles en `Snackbar`, manteniendo operativo el modo offline local. |
| **5. Seguridad y permisos** | Denegar permisos `CAMERA` o `ACCESS_FINE_LOCATION` no cierra la app y ofrece alternativas. Las reglas `firestore.rules` impiden lecturas/escrituras anónimas o cruzadas entre UIDs y validan esquema/rangos. `google-services.json` permanece fuera de Git. | Permisos gestionados con `ActivityResultContracts` y fallback funcional (galería sin cámara; guardar gasto sin GPS). `firestore.rules` aplica `request.auth.uid == userId`, `hasOnly`/`hasAll` y denegación por defecto. `.gitignore` excluye `google-services.json` y keystores. | **Pruebas de seguridad controladas**: (a) intento de SQL Injection en descripción (`' OR 1=1 --`) tratado como texto literal gracias a `selectionArgs`; (b) validación de esquema cerrado evita inyección de campos arbitrarios en Firestore; (c) verificado con `git status` que no existen credenciales ni API keys versionadas. |

---

## 2. Pruebas Unitarias Automatizadas (JUnit 4)

Ejecutables mediante `.\gradlew.bat testDebugUnitTest`:

- **`InputValidatorTest`**: valida formato de correo, contraseñas, montos positivos/negativos/cero/overflow, formato `AAAA-MM` y normalización de duplicados.
- **`MonthlySummaryCalculatorTest`**: valida cálculo fuera del hilo UI de ingresos, gastos, saldo neto, recurrentes, promedio de valoración `RatingBar`, categoría principal y texto compartible.
- **`LightSensorHysteresisTest`**: valida la banda de histéresis (`< 20 lx` oscuro, `> 45 lx` claro, `[20..45] lx` sin cambios para evitar parpadeos) e ignora valores inválidos (`NaN`, negativos).

---

## 3. Propuestas de Optimización y Mejora Continua

1. **Pruebas instrumentadas Espresso**: añadir pruebas UI automatizadas sobre flujos de SQLite offline en emulador.
2. **Sincronización opcional híbrida**: incorporar `WorkManager` si en el futuro se requiere respaldar también los gastos diarios de SQLite en la nube.
3. **Autenticación biométrica**: integrar `BiometricPrompt` para proteger la apertura de la app en dispositivos compartidos.
