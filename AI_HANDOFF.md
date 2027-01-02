# AI Handoff — Ado-Money

> Documento de traspaso para otra IA. Léelo entero antes de modificar el proyecto.

## 1. Misión

Construir una app personal para registrar gastos e ingresos y crear planificaciones quincenales manuales. El stack y las reglas de negocio ya fueron decididos por el usuario. Esta fase contiene únicamente el scaffold inicial; no se deben dar por implementadas las funcionalidades financieras.

## 2. Ubicaciones y fuente de verdad

- Repositorio: `/Users/adonay/Documents/Ado-Money`
- Bóveda: `/Users/adonay/Documents/Obsidian/Adonay`
- Nota de alcance: `02_Proyectos/Finanzas_Personales/Maquina/00_Alcance_Tecnico.md`
- Seguimiento: `02_Proyectos/Finanzas_Personales/Maquina/Seguimiento_Finanzas_Personales.md`

El código vive fuera de la bóveda. La app no debe leer ni escribir notas de Obsidian como base de datos financiera.

## 3. Decisiones cerradas

| Tema | Decisión |
| --- | --- |
| Stack | Spring Boot + React (Vite + TypeScript), Java 21 |
| Persistencia | SQLite local |
| Moneda principal | COP |
| Monedas adicionales | USD, EUR |
| Conversión | Tasa **COP por la moneda extranjera** capturada al registrar cada movimiento en USD o EUR |
| Totales | Expresados en COP usando el equivalente guardado del movimiento |
| Planificación | Periodos de 14 días; cada planificación se crea manualmente |
| Primer periodo | 2026-11-27 |
| Inicio de periodo | Normalmente viernes |
| Gastos fijos | Se configuran en la app, incluida su frecuencia |
| Vencimiento de gastos fijos | Confirmado: día fijo del mes, de 1 a 31, informativo. No genera gastos ni periodos. Si el mes no tiene ese día, la app muestra el último día de ese mes y el día guardado no cambia |
| Deudas | Confirmado el 2026-11-27: se guardan en SQLite desde una pantalla propia con descripción, importe y moneda; la tasa COP correspondiente se captura al registrar la deuda |
| Ingresos | Registro manual desde la app |
| Sincronización | Local-first y LAN-only, confirmada el 2026-12-23: SQLite del escritorio autoritativo, Flutter Android con SQLite/outbox, QR, mDNS y sin base en la nube |
| IDs y conflictos | UUID en todas las entidades, soft deletes con `deleted_at`, `version`, LWW con `updated_at` y desempate por `last_op_id` |
| Cliente Android v1 | Revisar réplicas locales y agregar gastos offline en COP/USD/EUR; sync al abrir y manual, sin sync en segundo plano |

No consultar tasas de cambio externas. No crear periodos futuros automáticamente.

## 4. Decisiones todavía abiertas

No inventes respuestas para estos puntos; pregúntalas o deja configuración/propuestas claramente marcadas.

1. ~~Precisión decimal de la tasa y redondeo del equivalente en COP.~~ **Resuelto el 2026-11-25:** `amountCop` se guarda con 2 decimales y redondeo `HALF_UP`. El importe original y la tasa capturada se conservan sin forzar escala a 2.
2. ~~Tasa que se usa cuando un gasto fijo en USD todavía no es un movimiento concreto.~~ **Implementado el 2026-11-27:** la plantilla del gasto fijo no guarda tasa; al asignarla a una quincena se pide la tasa COP y queda capturada en el movimiento resultante.
3. Si la v1 necesita ingresos recurrentes o solo manuales.
4. Si los gastos fijos necesitan frecuencia configurable y generación automática, o basta la asignación manual por arrastre.
5. Criterios verificables para considerar terminado el proyecto.

Valores temporales del scaffold que no son decisiones de negocio:

- Backend en `:8080` y frontend en `:5173`.
- `ddl-auto=update` para desarrollo; evaluar migraciones antes de robustecer la app.
- Sin autenticación para uso local.

## 5. Estado actual del scaffold

### Backend

- `AdoMoneyApplication`.
- Configuración de SQLite y perfil de test con SQLite en memoria.
- `GET /api/health`.
- CORS para el frontend local en cualquier puerto de `localhost` o `127.0.0.1` (Vite elige otro puerto si 5173 está ocupado); los orígenes LAN no se permiten.
- Test de contexto y endpoint de salud.
- Entidad `Movement`, repositorio, DTOs, servicio de conversión y servicio de movimientos.
- `POST/GET /api/movements`, `PUT /api/movements/{id}` y `DELETE /api/movements/{id}`.
- Entidad `Period`, repositorio, DTOs y servicio de creación manual de quincenas de 14 días.
- `GET/POST /api/periods` y `GET /api/periods/initial`.
- `GET /api/plan?periodId=...` con ingresos, gastos y saldo en COP.
- Entidad `FixedExpense`, repositorio, DTOs y servicio de gastos fijos repetibles. `dueDay` es opcional, entero de 1 a 31 o vacío. `icon` lo elige el usuario, es independiente de la categoría y se guarda como texto validado con `FixedExpenseIcon`. Si se omite al crear, queda `REPEAT`. `sortOrder` persiste el orden de la lista. La migración añade `due_day`, `icon` y `sort_order` sin cambiar importes ni monedas; los gastos existentes conservan el orden que ya tenían por `created_at`.
- `GET/POST /api/fixed-expenses`, `PUT/DELETE /api/fixed-expenses/{id}`, `PUT /api/fixed-expenses/order` y `POST /api/fixed-expenses/{id}/apply`.
- La asignación crea un movimiento de gasto con `fixedExpenseId`; evita duplicados en la misma quincena y exige tasa cuando la plantilla es USD o EUR.
- Manejo de errores de validación con respuestas 400, quincena, gasto fijo o deuda inexistente con 404 y gasto fijo ya asignado con 409.
- Entidad `Debt`, repositorio, DTOs y servicio de deudas; conserva importe y moneda originales, captura la tasa para USD o EUR y calcula `amountCop` con 2 decimales mediante `HALF_UP`.
- `GET/POST /api/debts` y `PUT/DELETE /api/debts/{id}`.
- Todas las entidades usan UUID y metadatos `created_at`, `updated_at`, `version`, `deleted_at`, `last_op_id`; las referencias también se migraron a UUID.
- Migración pre-Hibernate de bases legacy con respaldo `.pre-sync-*.db`, preservación de referencias e importes, y `ddl-auto=validate` en ejecución normal.
- `sync_change_log` monotónico, baseline de datos existentes, tombstones y pulls paginados.
- `POST /api/sync/pairing-sessions`, `POST /api/sync/pair`, `POST /api/sync/push`, `GET /api/sync/changes`, `POST /api/sync/heartbeat`, `GET /api/sync/status` y `DELETE /api/sync/devices/{id}`.
- Idempotencia persistente por `opId`, LWW, hashes SHA-256 de tokens por dispositivo y filtros que impiden acceso remoto a CRUD/administración fuera de `/api/sync`.
- Anuncio `_ado-money._tcp.local.` mediante JmDNS, con fallback manual IP:puerto. Antes de iniciar JmDNS se comprueba la ruta de multidifusión por cada IPv4 LAN; si ninguna es alcanzable, el estado mDNS queda inactivo en lugar de anunciar un servicio inalcanzable.
- Entidad `Category` sincronizada como `category`, con UUID, borrado lógico y changelog. `DefaultCategories` crea la lista inicial una sola vez y lo marca en `sync_settings` (`categories.seeded`). Los IDs de la lista inicial son deterministas.
- `Movement.categoryId` y `FixedExpense.categoryId` son opcionales. `CategoryService.delete` los limpia y anota cada registro vivo en el changelog dentro de la misma transacción.
- `Category.icon` se guarda como texto validado con `CategoryIcon`, sin `@Enumerated`.

### Frontend

- React + Vite + TypeScript.
- Proxy `/api` hacia `http://localhost:8080`.
- Cliente HTTP con salud, movimientos, periodos y planes.
- Cabecera con logo, menú de secciones (plegable en móvil) y estado del backend.
- Tema oscuro verde y naranja definido con variables en `frontend/src/index.css`; componentes compartidos en `frontend/src/ui/` (popup sobre `<dialog>`, menú de acciones, campos de dinero, estados vacío/carga/error).
- Tira horizontal de quincenas con flechas para pasar a la anterior o la siguiente y popup para crearlas manualmente; propone como inicio el día siguiente a la última.
- Variación frente a la quincena anterior y tendencia del saldo, calculadas en el frontend con `GET /api/movements`. Si la base es cero o negativa se muestra la diferencia en COP en vez de un porcentaje.
- Filtro por tipo y paginación de 8 movimientos, ambos en el frontend.
- En los campos de importe, un único punto seguido de 3 cifras son miles (`850.000` = 850000); `4000.55` y `0.125` siguen siendo decimales.
- Vista de la quincena vigente o más cercana con ingresos, gastos y saldo en COP.
- Botones separados para agregar ingresos y gastos; cada uno abre un popup con el formulario.
- Formulario con selector COP/USD/EUR y tasa condicional para moneda extranjera, reutilizado para crear y editar.
- Selector de quincena en el popup para trasladar un movimiento entre planificaciones.
- Lista de movimientos de la quincena con acciones de editar y eliminar; la eliminación pide confirmación en un popup con el estilo de la app.
- Confirmaciones de eliminación con un diálogo reutilizable, sin usar los `confirm` nativos del navegador.
- Panel lateral de gastos fijos repetibles con alta, edición, eliminación y reordenamiento. Cada tarjeta muestra el icono elegido en lugar de la inicial. El día de vencimiento se muestra en la tarjeta; en un mes corto se ve el último día de ese mes.
- El orden se cambia arrastrando una tarjeta sobre otra, con las flechas arriba y abajo cuando el asa tiene el foco, o con «Subir» y «Bajar». Arrastrar la tarjeta a la quincena sigue asignándola.
- Acciones de editar y eliminar con iconos y etiquetas accesibles.
- Asignación a la quincena visible arrastrando la tarjeta al panel de planificación o pulsando «Agregar a planificación actual».
- Botón «Agregar a planificación actual» deshabilitado cuando el gasto fijo ya está en la quincena visible.
- Diálogo de tasa COP al asignar un gasto fijo en USD o EUR.
- La pantalla initial se centra en la planificación; se retiraron las tarjetas informativas del pie.
- Notificación breve de éxito al crear o editar movimientos, eliminar movimientos, crear quincenas y asignar gastos fijos.
- Menú de secciones para alternar entre planificación, deudas, categorías y sincronización.
- Pantalla de categorías con alta, edición, eliminación y selector de icono. Antes de eliminar muestra cuántos registros quedarán «Sin categoría».
- Selector de categoría en los popups de movimiento y gasto fijo, columna Categoría con icono en la tabla y categoría en las tarjetas de gastos fijos.
- Selector de icono al crear y editar un gasto fijo. El movimiento asignado muestra ese icono mientras la plantilla exista.
- Pantalla de deudas con alta, edición, eliminación, tasa condicional para moneda extranjera y total en COP.
- IDs UUID como strings en TypeScript, incluidos drag-and-drop y referencias de gastos fijos.
- Sección «Sincronización» con QR, direcciones LAN, mDNS, dispositivos, última actividad/sincronización, outbox, cursor y revocación.
- Indicador global Android conectado/desconectado/sin emparejar; «conectado» significa heartbeat o sync en los últimos 90 segundos.

### Android Flutter

- Proyecto `mobile/` con réplicas SQLite de periodos, movimientos, gastos fijos, deudas y categorías. La base local sube a la versión 5 para añadir `sort_order` en `fixed_expenses`. Un cambio anterior sin icono queda con `REPEAT`. La lista de gastos fijos sigue el `sortOrder` recibido.
- `outbox_queue(op_id, entity, op_type, payload, client_ts, status, last_error)` y `sync_state`.
- Alta de gasto y outbox en una sola transacción; UUID/opId estables, importes decimales como strings y cálculo offline con `Decimal`.
- Sync al abrir y manual: push primero, ACK/retry idempotente, pull paginado y cursor transaccional, heartbeat cada 30 segundos en foreground.
- Emparejamiento QR con `flutter_secure_storage`, descubrimiento mDNS best-effort IPv4 y fallback manual completo.
- UI en español para planificación, gastos offline, réplicas de gastos fijos/deudas y estados pendiente/sincronizado/error.
- 22 pruebas unitarias/widget, análisis estático limpio, integración real Dart ↔ Spring Boot y APK release `0.1.0` con icono propio compilada. Falta probar la interfaz en dispositivo/emulador.

## 6. Arquitectura objetivo

```text
backend/src/main/java/ado/adomoney/
├── AdoMoneyApplication.java
├── health/
├── web/
├── movement/       # gastos, ingresos y conversión
├── period/         # creación manual de quincenas
├── fixedexpense/   # gastos fijos repetibles
├── debt/           # deudas para recordar
├── category/       # categorías y lista inicial
├── sync/           # pairing, changelog, push/pull, heartbeat y mDNS
└── persistence/    # metadatos comunes y configuración SQLite

frontend/src/
├── api.ts
├── App.tsx
├── movements/
├── periods/
├── fixedExpenses/
├── debts/
├── categories/
├── sync/
└── navigation/

mobile/lib/
├── data/       # SQLite local, outbox y credenciales seguras
├── models/
├── services/   # HTTP LAN, mDNS y motor de sync
├── state/
└── ui/
```

Mantener controladores delgados. La lógica de conversión, fechas y asignación de gastos fijos debe vivir en servicios testeables.

## 7. Modelo de datos propuesto

No lo implementes como una decisión cerrada si requiere resolver alguna duda abierta.

```text
Movement
  id
  type: EXPENSE | INCOME
  date
  description
  originalAmount
  currency: COP | USD | EUR
  exchangeRateCop  # requerido para USD o EUR
  amountCop
  periodId
  fixedExpenseId         # opcional; enlaza el movimiento con su plantilla

FixedExpense
  id
  description
  originalAmount
  currency: COP | USD | EUR
  sortOrder

Debt
  id
  description
  originalAmount
  currency: COP | USD | EUR
  exchangeRateCop  # requerido para USD o EUR
  amountCop

Period
  id
  startDate
  endDate             # 14 días
```

Reglas importantes:

- Conservar importe y moneda originales.
- Para USD o EUR: `amountCop = originalAmount × exchangeRateCop`.
- No sobrescribir el importe original con la conversión.
- Un periodo solo existe después de que el usuario lo crea manualmente.

## 8. API sugerida

- `POST /api/movements`
- `GET /api/movements?periodId=...`
- `POST /api/periods`
- `GET /api/periods/{id}`
- `GET/POST /api/fixed-expenses`
- `PUT/DELETE /api/fixed-expenses/{id}`
- `PUT /api/fixed-expenses/order`
- `POST /api/fixed-expenses/{id}/apply`
- `GET/POST /api/debts`
- `PUT/DELETE /api/debts/{id}`
- `GET /api/plan?periodId=...`
- `POST /api/sync/pairing-sessions`
- `POST /api/sync/pair`
- `POST /api/sync/push`
- `GET /api/sync/changes?deviceId=...&since=...&limit=...`
- `POST /api/sync/heartbeat`
- `GET /api/sync/status`
- `DELETE /api/sync/devices/{id}`

Validaciones mínimas:

- Importe mayor que cero.
- Moneda en `COP`, `USD` o `EUR`.
- Tasa obligatoria y mayor que cero para USD o EUR.
- Fecha opcional; si se omite, el movimiento queda asociado a la quincena.
- No permitir crear un periodo duplicado para las mismas fechas.
- No crear periodos automáticamente al consultar la API.
- Descripción no vacía en gastos fijos.
- La asignación de un gasto fijo requiere una quincena existente y, para moneda extranjera, una tasa mayor que cero.
- No asignar dos veces el mismo gasto fijo a la misma quincena.
- Descripción no vacía en deudas, importe mayor que cero y tasa COP obligatoria para deudas en moneda extranjera.

## 9. Plan por hitos

### Hito 0 — Scaffold inicial

- [x] Repositorio externo creado.
- [x] Spring Boot + React + TypeScript.
- [x] SQLite configurado.
- [x] Endpoint de salud y test.
- [x] Frontend de estado y build.
- [x] Verificar tests y build después de instalar dependencias.

Verificación del 2026-11-25: `mvn test` con 2 tests en verde, `npm run build` y `npm run lint` correctos, y `GET /api/health` respondiendo `200` con SQLite local.

### Hito 1 — Movimientos y conversión — completado el 2026-11-25

- [x] Implementar `Movement`, enums de tipo y moneda, y repositorio.
- [x] Implementar DTOs de entrada/salida y validación; la tasa es obligatoria para USD o EUR tanto en gastos como en ingresos.
- [x] Implementar cálculo del equivalente en COP sin consultar servicios externos: `amountCop` con escala 2 y `HALF_UP`.
- [x] Exponer creación, consulta, edición y eliminación de movimientos en `POST/GET /api/movements`, `PUT /api/movements/{id}` y `DELETE /api/movements/{id}`.
- [x] Añadir pruebas para COP, USD, EUR, redondeo, tasa inválida, importe inválido y listado.
- [x] Conectar un formulario mínimo y una lista de movimientos en el frontend.

Criterio de aceptación: se pueden registrar gastos e ingresos en COP, USD y EUR, y el equivalente en COP queda guardado con 2 decimales.

Nota: `periodId` ya se guarda en cada movimiento y la fecha es opcional. El alta desde la vista de una quincena asocia el movimiento a esa quincena; el plan consulta por `periodId`, no por rango de fechas.

### Hito 2 — Periodos manuales — completado el 2026-11-25

- [x] Implementar `Period`, repositorio, DTOs y servicio que calcula 14 días inclusive desde la fecha de inicio.
- [x] Permitir crear manualmente quincenas desde el menú superior; si no existe ninguna, la pantalla invita a crear la primera.
- [x] Validar fecha de inicio duplicada.
- [x] Mostrar la quincena vigente o la más cercana al abrir la app.
- [x] Asociar movimientos a la quincena por rango de fechas al consultar `/api/plan`.
- [x] Añadir pruebas de creación, duplicados, selección inicial y plan por periodo.

Criterio de aceptación: no existe ningún job ni endpoint que cree periodos sin una acción explícita del usuario.

Notas de implementación: el alta pide solo `startDate` y calcula `endDate = startDate + 13 días`. La selección inicial elige la quincena vigente; si no hay una vigente, elige la más cercana por fecha y prioriza la futura en caso de empate. La asociación movimiento↔quincena se guarda en `Movement.periodId` y `GET /api/plan` filtra por ese campo.

### Hito 3 — Gastos fijos — asignación manual completada el 2026-11-27

- [x] Implementar `FixedExpense` con descripción, importe y moneda.
- [x] Día de vencimiento opcional, de 1 a 31, informativo. En meses cortos se muestra el último día del mes; el día guardado no cambia y no se generan gastos ni periodos.
- [x] Orden persistido de la lista de gastos fijos, con arrastre, alternativa de teclado y sin impedir arrastrar una tarjeta a la quincena.
- [x] Exponer listado, alta, edición y eliminación de gastos fijos.
- [x] Mostrar los gastos fijos en un panel lateral.
- [x] Asignar un gasto fijo a la quincena visible arrastrándolo o con el botón «Agregar a planificación actual»; se crea un movimiento de gasto enlazado.
- [x] Pedir la tasa COP al asignar un gasto fijo en moneda extranjera.
- [x] Evitar duplicados del mismo gasto fijo en una quincena deshabilitando «Agregar a planificación actual».
- [ ] Frecuencia configurable y generación automática de gastos fijos.
- [ ] Desactivación lógica (activo/inactivo) de gastos fijos.

Criterio de aceptación implementado: el usuario agrega gastos repetibles, los ve en un panel lateral y los asigna manualmente a la quincena visible.

### Hito 4 — Frontend financiero

1. Formulario de movimiento con selector COP/USD/EUR y tasa condicional.
2. Vista de la quincena con ingresos, gastos y saldo en COP.
3. Acción explícita para crear la siguiente planificación.
4. Formulario de gastos fijos.
5. Estados de carga, errores y validación.

### Hito 5 — Robustecimiento

1. Confirmar precisión y redondeo.
2. Añadir respaldo de SQLite y estrategia de migraciones. Respaldo implementado en `backup.sh` (copia en caliente, verificación de integridad y restauración con copia de emergencia); la estrategia de migraciones sigue pendiente.
3. Probar flujos completos.
4. Documentar instalación y recuperación de datos.
5. Confirmar criterio de finalización con el usuario.

### Hito 6 — Deudas para recordar — completado el 2026-11-27

- [x] Definir con el usuario la persistencia y los campos: backend SQLite; descripción, importe y moneda con tasa capturada para moneda extranjera.
- [x] Implementar `Debt`, repositorio, DTOs, servicio y CRUD en `/api/debts`.
- [x] Calcular y guardar el equivalente en COP con 2 decimales y `HALF_UP`, conservando importe y tasa originales.
- [x] Agregar un menú de secciones para alternar entre planificación y deudas.
- [x] Agregar la pantalla de deudas con alta, edición, eliminación, confirmación y total en COP.
- [x] Añadir pruebas de creación, listado, validación, conversión COP/USD/EUR, edición, eliminación e ids inexistentes.

Criterio de aceptación: el usuario cambia a la sección «Deudas», registra deudas en COP, USD o EUR, ve su equivalente en COP y puede editarlas o eliminarlas.

### Hito 7 — Local-first y sincronización LAN — completado el 2026-12-23

- [x] Migrar IDs y referencias a UUID sin perder datos, añadiendo respaldo previo y validación del esquema.
- [x] Añadir metadatos de sync, soft deletes y changelog transaccional con baseline para datos existentes.
- [x] Implementar push idempotente por `opId`, LWW, pull paginado por `seq` y conversión COP autoritativa en el host.
- [x] Emparejar por QR de un solo uso y tokens por dispositivo, almacenando solo hashes en el host.
- [x] Anunciar el host por mDNS y ofrecer fallback manual IP:puerto.
- [x] Mostrar QR, red y estado de Android en escritorio; heartbeat en foreground en lugar de WebSocket.
- [x] Crear Flutter Android con SQLite local, outbox atómico, gastos offline, sync al abrir/manual y réplicas de las cuatro entidades.
- [x] Verificar backend, frontend, Flutter, integración real Dart ↔ Spring Boot y compilación de APK release `0.1.0` con icono propio.

Criterio de aceptación: un Android emparejado puede revisar su réplica y registrar un gasto sin conexión; al recuperar LAN, la misma operación se confirma una sola vez, el teléfono recibe el estado canónico y el escritorio muestra su actividad. La interfaz Android todavía requiere validación manual en dispositivo/emulador.

### Hito 8 — Categorías — completado el 2026-12-31

- [x] Lista inicial con icono: Trabajo, Vivienda, Alimentación, Transporte, Entretenimiento y Otros. Las que se eliminan no reaparecen al reiniciar.
- [x] Pantalla para agregar, editar y eliminar categorías.
- [x] Categoría opcional en movimientos y gastos fijos; el movimiento creado desde un gasto fijo hereda la suya.
- [x] Columna Categoría con icono en la tabla, también en móvil.
- [x] Eliminar una categoría en uso deja sus registros «Sin categoría», con aviso previo de cuántos son.
- [x] La categoría es una entidad sincronizada: UUID, metadatos, borrado lógico y changelog en la misma transacción.
- [x] Migración explícita sobre una base anterior a la sincronización y sobre otra ya migrada, sin perder registros ni cambiar importes, monedas o tasas.

Criterio de aceptación: el usuario clasifica sus movimientos y gastos fijos con categorías que puede cambiar, sus datos anteriores se conservan y un Android emparejado recibe las categorías sin duplicar la lista inicial.

## 10. Estrategia de pruebas

Backend:

- Tests unitarios de conversión COP/USD/EUR, escala 2, `HALF_UP` y tasas inválidas; los tests de cálculo de periodos se añadirán en el Hito 2.
- Tests de validación, edición y eliminación de movimientos, incluidos importe inválido, tasa obligatoria para moneda extranjera e ids inexistentes.
- Tests de creación manual de periodos, duplicados, selección inicial y plan por rango de fechas.
- Tests de gastos fijos: alta, validación, edición, eliminación, asignación COP/USD/EUR, tasa obligatoria, duplicados por quincena y quincenas o gastos inexistentes.
- Tests de deudas: alta, listado, validación, conversión COP/USD/EUR con redondeo, edición, eliminación e ids inexistentes.
- Test de contexto con SQLite en memoria.
- Migración legacy con IDs/referencias preservadas, respaldo y ejecución idempotente.
- Pairing de un solo uso, Bearer tokens, límites LAN, revocación y heartbeat.
- Reintento duplicado sin nueva entidad ni changelog, LWW stale, tombstones y conversión decimal en payloads.
- No usar la base de datos real del usuario en los tests.

Frontend:

- Build de TypeScript y Vite en cada cambio.
- Probar manualmente los formularios y los errores de API.
- Añadir pruebas de componentes cuando exista lógica financiera relevante.

Android:

- `flutter analyze` y `flutter test` después de cada cambio.
- Probar atomicidad gasto/outbox, reintentos con el mismo `opId`, cursores, páginas, tombstones y decimales.
- La prueba opt-in `host_integration_test.dart` debe usar un host con SQLite temporal, nunca la base personal.
- Compilar APK y validar manualmente QR, mDNS/fallback y modo offline en dispositivo antes de cerrar el hito de experiencia móvil.

Comandos:

```bash
cd backend
mvn test

cd ../frontend
npm install
npm run build
npm run lint

cd ../mobile
flutter analyze
flutter test
flutter build apk --release
```

## 11. Guardrails

- No leer ni escribir la bóveda desde la app.
- No consultar tipos de cambio automáticamente.
- No crear periodos futuros sin acción manual.
- Para gastos fijos en USD o EUR, capturar la tasa al asignarlos a una quincena; no consultar tasas externas.
- No asumir ingresos recurrentes.
- No almacenar secretos en el repositorio.
- No marcar tareas de la bóveda como completadas si la funcionalidad todavía no existe.

## 12. Próxima acción recomendada

El 2026-12-23 quedó implementada la arquitectura local-first LAN completa: 66 pruebas de backend, build/lint de frontend, 22 pruebas Flutter, integración real Dart ↔ Spring Boot y APK release `0.1.0` con icono propio en verde. Se verificó el arranque con SQLite real y `ddl-auto=validate`, el flujo HTTP idempotente y el estado conectado en escritorio. Las bases temporales de integración no contienen datos personales.

El 2026-12-31 se añadieron las categorías sobre esa base: 79 pruebas de backend en verde, `npm run build` y `npm run lint` correctos, `flutter analyze` sin avisos, 23 pruebas Flutter en verde y la integración Dart ↔ Spring Boot contra un host temporal.

Siguiente acción recomendada: probar la APK y el QR en un Android real con el host de desarrollo, incluyendo alta offline, recuperación de LAN, pérdida de ACK y cambio de IP/mDNS. Después se puede retomar la decisión pendiente sobre frecuencia automática de gastos fijos. No actualizar Graphify salvo petición explícita del usuario.
