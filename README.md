# Ado-Money

App personal para registrar gastos e ingresos y crear planificaciones quincenales manuales. El código vive fuera de la bóveda de Obsidian y utiliza su propia persistencia local.

## Estado actual

Scaffold inicial creado y verificado el 2026-11-25, ampliado el mismo día con el registro de movimientos:

- Backend Spring Boot configurado con SQLite.
- Frontend React con pantalla de estado del backend.
- Endpoint `GET /api/health`.
- Script de desarrollo y pruebas básicas.
- Registro de gastos e ingresos en COP, USD y EUR con tasa capturada por movimiento.
- Equivalente en COP guardado con 2 decimales y redondeo `HALF_UP`.
- Creación manual de quincenas de 14 días y selección de la vigente o la más cercana.
- Vista de planificación con ingresos, gastos y saldo en COP.
- Menú superior horizontal de quincenas y popups separados para agregar ingresos y gastos.
- Edición y eliminación de movimientos desde la tabla de la quincena.
- Traslado de movimientos entre quincenas desde el selector del popup de edición.
- Gastos fijos repetibles configurables desde un panel lateral, con día de vencimiento opcional del 1 al 31, icono elegido por el usuario y orden de la lista persistido.
- Asignación de un gasto fijo a la quincena visible arrastrándolo o pulsando «Agregar a planificación actual». El orden de la lista se cambia arrastrando una tarjeta sobre otra, con las flechas del teclado en el asa o con «Subir» y «Bajar».
- Tasa COP por la moneda extranjera capturada al asignar un gasto fijo en USD o EUR; no se guarda en la plantilla.
- Protección contra asignar dos veces el mismo gasto fijo en una quincena.
- Notificación breve de éxito al crear, editar o eliminar movimientos, crear quincenas y asignar gastos fijos.
- Tema oscuro verde y naranja, adaptado a escritorio y móvil, con menú de secciones para alternar entre la planificación, las deudas, las categorías y la sincronización.
- Variación de ingresos, gastos y saldo frente a la quincena anterior, calculada con los movimientos ya registrados.
- Filtro por tipo y paginación en la tabla de movimientos.
- Pantalla de deudas para recordar: alta, edición, eliminación y total en COP.
- IDs UUID, borrado lógico y changelog monotónico para sincronización incremental.
- Sincronización local-first por LAN con emparejamiento QR, tokens por dispositivo, `op_id` idempotente y descubrimiento mDNS.
- Sección «Sincronización» en escritorio con QR, direcciones LAN y estado de los Android conectados.
- Categorías con icono para movimientos y gastos fijos: lista inicial editable, pantalla propia para gestionarlas y columna en la tabla de movimientos.

La frecuencia automática de gastos fijos y la vista financiera completa con filtros y reportes todavía no están implementadas.

## Requisitos confirmados

| Tema | Decisión |
| --- | --- |
| Backend | Spring Boot 4.2 + Java 21 |
| Frontend | React 19 + Vite + TypeScript |
| Persistencia | SQLite local |
| Moneda principal | COP |
| Monedas adicionales | USD, EUR |
| Conversión | Tasa **COP por la moneda extranjera** (USD o EUR) ingresada al registrar cada movimiento en esa moneda, ya sea gasto o ingreso |
| Equivalente COP | Calculado con 2 decimales y redondeo `HALF_UP`; importe y tasa originales se conservan |
| Totales | Expresados en COP usando el equivalente guardado del movimiento |
| Planificación | Periodos de 14 días creados manualmente |
| Vista inicial | Muestra la quincena vigente o la más cercana; si no existe, permite crearla |
| Selector | Menú superior horizontal para consultar cualquier quincena creada |
| Primer periodo | 2026-11-27 |
| Inicio de periodo | Normalmente viernes |
| Gastos fijos | Configurables en la app, incluida su frecuencia. El vencimiento es un día fijo del mes, de 1 a 31, informativo: no genera gastos ni periodos |
| Día de vencimiento | Opcional. Si el mes no tiene ese día (29, 30 o 31), la app muestra el último día de ese mes y el día guardado no cambia |
| Deudas | Recordatorio persistido en SQLite con descripción, importe y moneda |
| Ingresos | Registro manual desde la app |
| Fecha del movimiento | Opcional; si se omite, el movimiento queda asociado a la quincena visible |
| Asociación a quincena | Se guarda en `periodId`; el plan filtra por quincena, no por fecha |

La app no consulta tipos de cambio externos ni crea periodos futuros automáticamente.

## Reglas de negocio

1. Cada movimiento conserva su importe y moneda originales: COP, USD o EUR.
2. Para USD o EUR, la tasa se captura al crear el movimiento.
3. El equivalente en COP se calcula como `monto_usd × tasa_cop_por_usd` y se guarda con 2 decimales mediante redondeo `HALF_UP`; para COP equivale al importe original con ese mismo escalado.
4. Los totales y las planificaciones se expresan en COP.
5. El primer periodo abarca 14 días desde el 2026-11-27.
6. Cada planificación posterior debe ser creada manualmente por el usuario y asociada a la siguiente quincena.
7. Los gastos fijos se configuran una vez en un panel lateral y se asignan manualmente a cada quincena arrastrándolos o con «Agregar a planificación actual». La frecuencia automática todavía no está implementada. El día de vencimiento es informativo y no crea movimientos.
8. La v1 se centra en ingresos manuales; no se asumen ingresos recurrentes hasta confirmarlos.
9. Las deudas conservan importe y moneda originales; en USD o EUR capturan la tasa COP correspondiente al registrarlas y guardan el equivalente en COP con 2 decimales y redondeo `HALF_UP`.

## Arquitectura

```text
Ado-Money/
├── backend/                         # Spring Boot
│   └── src/main/java/ado/adomoney/
│       ├── AdoMoneyApplication.java
│       ├── health/                  # estado del servicio
│       ├── web/                     # CORS y configuración web
│       ├── movement/                # gastos, ingresos y conversión
│       ├── period/                  # creación manual de quincenas
│       ├── fixedexpense/            # gastos fijos y frecuencia
│       ├── debt/                    # deudas para recordar
│       ├── category/                # categorías y lista inicial
│       ├── sync/                    # emparejamiento, outbox entrante y delta sync
│       └── persistence/             # metadatos comunes y configuración SQLite
├── frontend/                        # React + Vite + TypeScript
│   └── src/
│       ├── api.ts
│       ├── App.tsx
│       ├── movements/
│       ├── periods/
│       ├── fixedExpenses/
│       ├── debts/
│       ├── categories/
│       ├── sync/                    # QR y estado de dispositivos Android
│       ├── navigation/
│       └── ui/                      # popups, menús, iconos y campos compartidos
├── mobile/                          # Flutter Android local-first
│   ├── lib/data/                    # SQLite local y outbox_queue
│   ├── lib/services/                # HTTP LAN, mDNS y sincronización
│   └── lib/ui/                      # plan, gastos y emparejamiento
├── dev.sh                           # arranca backend y frontend
├── backup.sh                        # respalda y restaura la base de datos SQLite
├── README.md
├── AGENTS.md                        # reglas para agentes y Graphify
└── AI_HANDOFF.md                    # plan detallado de implementación
```

Las carpetas `movement`, `movements`, `period`, `periods`, `fixedexpense`, `fixedExpenses`, `debt`, `debts`, `category`, `categories`, `sync` y `navigation` ya están implementadas; la consulta de planes vive en `backend/src/main/java/ado/adomoney/plan`.

## Modelo de datos previsto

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
  categoryId       # opcional

FixedExpense
  id
  description
  originalAmount
  currency: COP | USD | EUR
  categoryId       # opcional
  dueDay           # opcional; entero de 1 a 31
  sortOrder        # orden de la lista; los gastos existentes conservan el orden por created_at
  icon             # elegido por el usuario; independiente de la categoría

Category
  id
  name
  icon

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

`Movement`, `FixedExpense`, `Category`, `Debt` y `Period` ya están implementados. Todos usan UUID como clave primaria y guardan `createdAt`, `updatedAt`, `version`, `deletedAt` y `lastOpId`; las referencias de `Movement` también usan UUID. `Movement` guarda `periodId` y su `date` es opcional. La precisión y el redondeo de `amountCop` están definidos: 2 decimales con `HALF_UP`. Al asignar un gasto fijo en moneda extranjera se pide la tasa del momento; la plantilla no almacena tasa. El día de vencimiento se guarda tal cual; en un mes corto la interfaz muestra el último día de ese mes. El icono del gasto fijo lo elige el usuario y no depende de la categoría; si no se indica, queda `REPEAT`, el icono de repetición que ya usaba la interfaz. La frecuencia automática de gastos fijos sigue pendiente.

El host registra cada mutación en `sync_change_log` con un `seq` monotónico. Los borrados son lógicos para propagar tombstones. `sync_operations` hace idempotente cada `opId` recibido y `sync_devices` conserva únicamente hashes de los tokens permanentes. Las bases antiguas con IDs numéricos se reconstruyen antes de Hibernate, conservan referencias e importes y generan un respaldo `.pre-sync-*.db` junto a la base original.

## API

### Implementada

- `GET /api/health` → estado del backend.
- `POST /api/movements` — registra un gasto o ingreso en COP, USD o EUR, guarda su equivalente en COP con 2 decimales y lo asocia al `periodId` indicado; la fecha es opcional.
- `GET /api/movements` → lista todos los movimientos registrados.
- `PUT /api/movements/{id}` — edita un movimiento y recalcula su equivalente en COP.
- `DELETE /api/movements/{id}` — marca un movimiento como eliminado y genera un tombstone; responde `204`.
- `GET /api/periods` → lista quincenas creadas manualmente.
- `GET /api/periods/initial` → quincena vigente o más cercana; `204` si no hay ninguna.
- `POST /api/periods` — crea manualmente una quincena de 14 días desde una fecha de inicio.
- `GET /api/plan?periodId=...` — devuelve ingresos, gastos, saldo y movimientos de esa quincena en COP.
- `GET /api/fixed-expenses` → lista los gastos fijos repetibles en el orden guardado.
- `POST /api/fixed-expenses` — crea un gasto fijo con descripción, importe y moneda. `dueDay` es opcional y debe ser un entero de 1 a 31 o vacío. `icon` es opcional; si se omite queda `REPEAT`.
- `PUT /api/fixed-expenses/{id}` — edita un gasto fijo, incluidos el día de vencimiento y el icono. Si se omite `icon`, se conserva el icono ya guardado. No cambia el orden.
- `PUT /api/fixed-expenses/order` — guarda el orden de la lista. El cuerpo es `{ "ids": [...] }` con cada gasto fijo activo una sola vez. No cambia importes, monedas, categorías, vencimiento ni iconos.
- `DELETE /api/fixed-expenses/{id}` — marca un gasto fijo como eliminado; responde `204`.
- `POST /api/fixed-expenses/{id}/apply` — asigna el gasto fijo a una quincena y crea un movimiento de gasto; exige tasa si la moneda no es COP y responde `409` si ya está asignado a esa quincena.
- `GET /api/debts` → lista las deudas registradas.
- `POST /api/debts` — crea una deuda con descripción, importe y moneda; exige tasa COP si la moneda es USD o EUR.
- `PUT /api/debts/{id}` — edita una deuda y recalcula su equivalente en COP.
- `DELETE /api/debts/{id}` — marca una deuda como eliminada; responde `204`.
- `GET /api/categories` → lista las categorías con el número de movimientos y gastos fijos que las usan.
- `POST /api/categories` — crea una categoría con nombre e icono; responde `409` si el nombre ya existe.
- `PUT /api/categories/{id}` — cambia el nombre o el icono.
- `DELETE /api/categories/{id}` — marca la categoría como eliminada y deja sin categoría los registros que la usaban; responde `204`.

`categoryId` es opcional al crear o editar movimientos y gastos fijos; responde `404` si la categoría no existe. Omitirlo en un `PUT` deja el registro sin categoría.
- `POST /api/sync/pairing-sessions` — genera un QR/token de emparejamiento de un solo uso; solo loopback.
- `POST /api/sync/pair` — empareja un Android y entrega credenciales propias del dispositivo.
- `POST /api/sync/push` — aplica operaciones del outbox con idempotencia por `opId` y LWW.
- `GET /api/sync/changes?deviceId=...&since=...&limit=...` — descarga deltas paginados desde `change_seq`.
- `POST /api/sync/heartbeat` — reporte de actividad, cursor y outbox del Android.
- `GET /api/sync/status` — estado LAN y dispositivos para escritorio; solo loopback.
- `DELETE /api/sync/devices/{deviceId}` — revoca un dispositivo; solo loopback.

Los endpoints de Android exigen `Authorization: Bearer <deviceToken>` y validan que el dispositivo del cuerpo/query coincida con el token. Desde una IP remota no se exponen los CRUD financieros normales ni los endpoints de administración del emparejamiento.

### Prevista

- `GET /api/periods/{id}` — consulta una quincena por id.
- `GET /api/movements?periodId=...` — filtra movimientos por quincena.

## Desarrollo local

Requisitos: JDK 21+, Maven y Node.js.

```bash
cd ~/Documents/Ado-Money
./dev.sh
```

- Frontend: http://localhost:5173
- Backend: http://localhost:8080
- Salud: http://localhost:8080/api/health

`dev.sh` crea `backend/data/`, recompila el backend, instala dependencias del frontend si faltan y arranca ambos procesos. Se detiene con `Ctrl+C`.

Variables opcionales:

- `ADO_MONEY_PORT`: puerto del backend.
- `ADO_MONEY_DB`: ruta del archivo SQLite.
- `ADO_MONEY_BIND`: dirección de escucha; por defecto `0.0.0.0` para permitir LAN. Usa `127.0.0.1` para desactivar el acceso remoto.
- `ADO_MONEY_MDNS`: `true` por defecto; `false` desactiva el anuncio mDNS.
- `ADO_MONEY_BACKEND_PORT`: usado por Vite para apuntar el proxy al backend; `dev.sh` lo configura automáticamente.
- `JAVA_HOME`: ruta del JDK.

## Actualización de una base existente

Antes de actualizar la app, crea un respaldo con `./backup.sh backup` y anota el nombre del archivo. `backup.sh verify` y `restore` sin argumento usan el respaldo más antiguo, no el último.

Hibernate usa `ddl-auto=validate`. La migración previa añade la tabla `categories` y la columna opcional `category_id` en `movements` y `fixed_expenses`, tanto si la base todavía tiene IDs numéricos como si ya pasó por la migración de sincronización. Si la base ya estaba migrada, el arranque guarda antes un respaldo `.pre-categories-<fecha UTC>.db` junto al archivo. Los registros conservan importe, moneda, tasa y equivalente en COP, y quedan «Sin categoría».

La misma migración añade `due_day` en `fixed_expenses`. Los gastos fijos existentes quedan sin día de vencimiento y conservan importe y moneda. Si la base ya tenía el esquema de categorías, el arranque guarda antes un respaldo `.pre-due-day-<fecha UTC>.db`. Si el changelog ya tenía historial, se reemiten los gastos fijos para que los Android emparejados reciban `dueDay`.

La migración también añade `sort_order` en `fixed_expenses`. Los gastos existentes reciben un orden estable según `created_at` y el identificador, sin cambiar importes, monedas, categorías, vencimiento ni iconos. Si la base ya tenía iconos, el arranque guarda antes un respaldo `.pre-fixed-expense-order-<fecha UTC>.db`. Si el changelog ya tenía historial, se reemiten los gastos fijos para que los Android emparejados reciban `sortOrder`. Un gasto nuevo queda al final de la lista.

La migración también añade `icon` en `fixed_expenses`. Los gastos fijos existentes quedan con `REPEAT` y conservan importe, moneda, categoría y día de vencimiento. Si la base ya tenía el día de vencimiento, el arranque guarda antes un respaldo `.pre-fixed-expense-icon-<fecha UTC>.db`. Si el changelog ya tenía historial, se reemiten los gastos fijos para que los Android emparejados reciban `icon`.

La lista inicial se crea una sola vez. La marca vive en `sync_settings` (`categories.seeded`), no en `PRAGMA user_version`. Los identificadores de esas seis categorías son deterministas, así que dos bases que aún no se han sincronizado no las duplican. Si el changelog ya tenía historial, la migración anota las categorías y vuelve a emitir los movimientos y gastos fijos para que los Android emparejados reciban `categoryId`.

## Sincronización Android por LAN

1. Arranca `./dev.sh` en el equipo que conserva la base autoritativa y permite el puerto backend en el firewall local.
2. Abre la sección **Sincronización** del frontend y pulsa **Emparejar Android**.
3. Escanea el QR desde la app Flutter. El servicio se anuncia como `_ado-money._tcp.local.` si la red tiene ruta de multidifusión; cuando no la hay, el escritorio muestra mDNS como inactivo y conviene introducir manualmente una de las direcciones `IP:puerto` mostradas en escritorio.
4. El teléfono guarda los datos primero en su SQLite y en `outbox_queue`. Al abrir la app o pulsar **Sincronizar ahora**, envía las operaciones pendientes y después descarga los deltas desde su último `change_seq`.

«Conectado» significa que el Android envió un heartbeat o sincronizó durante los últimos 90 segundos; no implica un WebSocket permanente. Los tokens de emparejamiento caducan a los 5 minutos y son de un solo uso. La comunicación es HTTP LAN sin TLS, por lo que debe usarse solo en una Wi-Fi privada de confianza.

La app Android permite revisar quincenas, gastos fijos y deudas, y registrar gastos offline en COP/USD/EUR. No crea quincenas automáticamente ni consulta tasas externas. Su configuración, pruebas y APK se documentan en [`mobile/README.md`](mobile/README.md).

## Respaldos y restauración

`backup.sh` usa el mecanismo de copia en caliente de SQLite (`.backup`), así que funciona incluso con la app corriendo. Cada respaldo se verifica con `PRAGMA integrity_check` antes de guardarse.

```bash
./backup.sh backup                  # crea backups/ado-money-YYYYmmdd-HHMMSS.db
./backup.sh list                    # lista los respaldos disponibles
./backup.sh verify                  # verifica el respaldo más reciente
./backup.sh verify <archivo>        # verifica un respaldo concreto
./backup.sh restore                 # restaura el respaldo más reciente
./backup.sh restore <archivo>       # restaura un respaldo concreto
```

Antes de restaurar, el script guarda una copia de emergencia de la BD actual (`ado-money-pre-restore-*.db`) y rechaza el respaldo si no pasa la comprobación de integridad. Si la app tiene la base de datos abierta, pide detener `./dev.sh` con `Ctrl+C`; solo si no hay otra opción, `./backup.sh restore --force` fuerza el reemplazo (reinicia la app justo después).

Variables opcionales:

- `ADO_MONEY_DB`: ruta de la BD; por defecto `backend/data/ado-money.db`. Las rutas relativas se resuelven desde `backend/`.
- `ADO_MONEY_BACKUP_DIR`: directorio de respaldos; por defecto `backups/` en la raíz.
- `ADO_MONEY_BACKUP_KEEP`: cuántos respaldos conservar; por defecto `30` (`0` conserva todos).

Los respaldos están ignorados por Git porque contienen datos personales. Para respaldos automáticos diarios puedes usar `cron`, por ejemplo `0 3 * * * cd ~/Documents/Ado-Money && ./backup.sh backup`.

## Verificación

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

Resultado verificado el 2027-01-01, sobre el orden de los gastos fijos:

- 98 tests de backend en verde, incluidos el endpoint de orden y la migración de `sort_order` sobre una base anterior y otra ya migrada.
- Build y lint del frontend correctos.
- 29 pruebas de Flutter en verde y análisis estático sin incidencias. La prueba de integración contra el host quedó omitida, como en las ejecuciones anteriores sin host.

Resultado verificado el 2026-12-31:

- 79 tests de backend en verde, incluidos migración UUID, conversión, validación, periodos, soft deletes, emparejamiento, push idempotente, deltas, seguridad LAN, categorías y migración de una base anterior a la sincronización y de otra ya migrada.
- Build y lint del frontend correctos.
- 23 pruebas de Flutter en verde, incluido el cambio de una categoría en la réplica local, y análisis estático sin incidencias.
- Integración real Dart ↔ Spring Boot en verde contra un host temporal: emparejamiento, pull inicial, gasto offline, push/pull, conversión canónica y heartbeat.
- APK Android release `0.1.0` con icono propio e instalable; la interfaz todavía debe probarse en un dispositivo físico o emulador.
- Arranque real con SQLite y `ddl-auto=validate`, `GET /api/health` y flujo HTTP de sincronización verificados.

Los tests usan SQLite en memoria o archivos temporales y no deben tocar la base de datos real del usuario.

Comprobación de los iconos de gastos fijos: 94 tests de backend en verde, `npm run build` y `npm run lint` correctos, `flutter analyze` sin avisos y 28 pruebas de Flutter en verde.

## Hoja de ruta

1. **Movimientos y conversión — completado:** altas de gastos e ingresos, validación, tasa capturada por movimiento y cálculo COP/USD/EUR con 2 decimales.
2. **Periodos manuales — completado:** creación explícita de quincenas de 14 días, control de duplicados y selección de la vigente o más cercana.
3. **Gastos fijos:** alta, edición, frecuencia y aplicación a planificaciones.
4. **Frontend financiero — parcial:** menú horizontal de quincenas, vista quincenal en COP y popups para ingresos y gastos; faltan reportes y filtros adicionales.
5. **Deudas — completado:** menú de secciones y pantalla de deudas persistidas en SQLite con equivalente en COP.
6. **Robustecimiento:** precisión, redondeo, respaldos (disponibles en `backup.sh`), migraciones y criterios de finalización.
7. **Local-first LAN — completado:** UUID, tombstones, changelog, emparejamiento QR, mDNS, sync idempotente, estado Android en escritorio y cliente Flutter offline con outbox.
8. **Categorías — completado:** lista inicial editable, categoría opcional en movimientos y gastos fijos, pantalla de gestión y réplica del tipo `category`.

El detalle por hitos y criterios de aceptación está en [AI_HANDOFF.md](AI_HANDOFF.md).

## Documentación para agentes

- [AGENTS.md](AGENTS.md): reglas del proyecto y flujo de trabajo con Graphify.
- [AI_HANDOFF.md](AI_HANDOFF.md): contexto, decisiones, arquitectura, API, pruebas y plan de implementación.
- Graphify debe usarse como mapa del código antes de responder preguntas de arquitectura o relaciones entre componentes.
- `graphify-out/` se genera localmente y está ignorado por Git.

Comandos principales:

```bash
/graphify .                 # construcción completa
/graphify . --update        # actualización incremental
graphify query "¿Cómo se registra un movimiento?"
```

## Pendiente de confirmar

- Tasa aplicable a gastos fijos en USD o EUR.
- Si la v1 necesita ingresos recurrentes.
- Criterios verificables para dar el proyecto por terminado.

## Fuente de decisiones en la bóveda

`/Users/adonay/Documents/Obsidian/Adonay/02_Proyectos/Finanzas_Personales/Maquina/00_Alcance_Tecnico.md`

La app no debe leer ni escribir notas de Obsidian como base de datos financiera.
