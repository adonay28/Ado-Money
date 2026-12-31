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
| Deudas | Confirmado el 2026-11-27: se guardan en SQLite desde una pantalla propia con descripción, importe y moneda; la tasa COP correspondiente se captura al registrar la deuda |
| Categorías | Confirmado el 2026-12-30: la app trae una lista inicial que el usuario puede editar; son opcionales |
| Ingresos | Registro manual desde la app |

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
- CORS para el frontend local, incluidos los puertos 5173 y 5174.
- Test de contexto y endpoint de salud.
- Entidad `Movement`, repositorio, DTOs, servicio de conversión y servicio de movimientos.
- `POST/GET /api/movements`, `PUT /api/movements/{id}` y `DELETE /api/movements/{id}`.
- Entidad `Period`, repositorio, DTOs y servicio de creación manual de quincenas de 14 días.
- `GET/POST /api/periods` y `GET /api/periods/initial`.
- `GET /api/plan?periodId=...` con ingresos, gastos y saldo en COP.
- Entidad `FixedExpense`, repositorio, DTOs y servicio de gastos fijos repetibles.
- `GET/POST /api/fixed-expenses`, `PUT/DELETE /api/fixed-expenses/{id}` y `POST /api/fixed-expenses/{id}/apply`.
- La asignación crea un movimiento de gasto con `fixedExpenseId`; evita duplicados en la misma quincena y exige tasa cuando la plantilla es USD o EUR.
- Manejo de errores de validación con respuestas 400, quincena, gasto fijo o deuda inexistente con 404 y gasto fijo ya asignado con 409.
- Entidad `Debt`, repositorio, DTOs y servicio de deudas; conserva importe y moneda originales, captura la tasa para USD o EUR y calcula `amountCop` con 2 decimales mediante `HALF_UP`.
- `GET/POST /api/debts` y `PUT/DELETE /api/debts/{id}`.
- Entidad `Category`, repositorio, DTOs y servicio; `GET/POST /api/categories` y `PUT/DELETE /api/categories/{id}`. El listado incluye cuántos movimientos y gastos fijos usan cada una.
- `DefaultCategories` crea la lista inicial una sola vez por base de datos y lo marca con `PRAGMA user_version = 1`. Si se necesitan más pasos de este tipo, usa el siguiente número y no reutilices el 1.
- `Movement.categoryId` y `FixedExpense.categoryId` son opcionales y no tienen clave foránea, igual que `periodId` y `fixedExpenseId`; `CategoryService.delete` los limpia en la misma transacción.
- `Category.icon` se guarda como texto validado con `CategoryIcon`, sin `@Enumerated`, para que Hibernate no genere un `CHECK` que SQLite no permite ampliar.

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
- Panel lateral de gastos fijos repetibles con alta, edición y eliminación.
- Acciones de editar y eliminar con iconos y etiquetas accesibles.
- Asignación a la quincena visible arrastrando la tarjeta al panel de planificación o pulsando «Agregar a planificación actual».
- Botón «Agregar a planificación actual» deshabilitado cuando el gasto fijo ya está en la quincena visible.
- Diálogo de tasa COP al asignar un gasto fijo en USD o EUR.
- La pantalla initial se centra en la planificación; se retiraron las tarjetas informativas del pie.
- Notificación breve de éxito al crear o editar movimientos, eliminar movimientos, crear quincenas y asignar gastos fijos.
- Menú de secciones para alternar entre planificación y deudas.
- Pantalla de deudas con alta, edición, eliminación, tasa condicional para moneda extranjera y total en COP.
- Pantalla de categorías en `frontend/src/categories/` con alta, edición, eliminación y selector de icono. Antes de eliminar muestra cuántos registros quedarán «Sin categoría».
- Selector de categoría en los popups de movimiento y gasto fijo, columna Categoría con icono en la tabla y categoría en las tarjetas de gastos fijos.
- Un icono nuevo se añade en `CategoryIcon` (backend), `CategoryIconName` (`api.ts`) y `categoryIcons.tsx`.
- La vista de tarjetas para móvil empieza en 860 px y el panel de gastos fijos baja debajo de la tabla en 1100 px, para que quepa la columna Categoría.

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
└── persistence/    # configuración SQLite

frontend/src/
├── api.ts
├── App.tsx
├── movements/
├── periods/
├── fixedExpenses/
├── debts/
├── categories/
└── navigation/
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
  categoryId             # opcional

FixedExpense
  id
  description
  originalAmount
  currency: COP | USD | EUR
  categoryId             # opcional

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
- `POST /api/fixed-expenses/{id}/apply`
- `GET/POST /api/debts`
- `PUT/DELETE /api/debts/{id}`
- `GET/POST /api/categories`
- `PUT/DELETE /api/categories/{id}`
- `GET /api/plan?periodId=...`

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
- Nombre de categoría no vacío, de hasta 40 caracteres y sin repetir (no distingue mayúsculas); icono de la lista. La categoría de un movimiento o gasto fijo debe existir.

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
2. Añadir respaldo de SQLite y estrategia de migraciones. Respaldo implementado en `backup.sh` (copia en caliente, verificación de integridad y restauración con copia de emergencia); las migraciones actuales se hacen al arrancar (`ddl-auto=update`, `SqliteSchemaMigration` y `DefaultCategories`); queda por decidir si hace falta una herramienta dedicada.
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

### Hito 7 — Categorías — completado el 2026-12-30

- [x] Lista inicial con icono: Trabajo, Vivienda, Alimentación, Transporte, Entretenimiento y Otros. Las que se eliminan no reaparecen al reiniciar.
- [x] Pantalla para agregar, editar y eliminar categorías.
- [x] Categoría opcional en movimientos y gastos fijos; el movimiento creado desde un gasto fijo hereda la suya.
- [x] Columna Categoría con icono en la tabla, también en móvil.
- [x] Eliminar una categoría en uso deja sus registros «Sin categoría», con aviso previo de cuántos son.
- [x] Migración probada con bases de la versión anterior, sin perder registros ni cambiar importes, monedas o tasas.

Criterio de aceptación: el usuario clasifica sus movimientos y gastos fijos con categorías que puede cambiar, y sus datos anteriores se conservan intactos.

## 10. Estrategia de pruebas

Backend:

- Tests unitarios de conversión COP/USD/EUR, escala 2, `HALF_UP` y tasas inválidas; los tests de cálculo de periodos se añadirán en el Hito 2.
- Tests de validación, edición y eliminación de movimientos, incluidos importe inválido, tasa obligatoria para moneda extranjera e ids inexistentes.
- Tests de creación manual de periodos, duplicados, selección inicial y plan por rango de fechas.
- Tests de gastos fijos: alta, validación, edición, eliminación, asignación COP/USD/EUR, tasa obligatoria, duplicados por quincena y quincenas o gastos inexistentes.
- Tests de deudas: alta, listado, validación, conversión COP/USD/EUR con redondeo, edición, eliminación e ids inexistentes.
- Tests de categorías: alta, validación, nombres repetidos, edición, eliminación en uso sin alterar importes, herencia desde gastos fijos e ids inexistentes.
- `CategoryMigrationTest` arranca la app sobre un archivo temporal con el esquema anterior, comprueba que los registros no cambian y que la lista inicial se crea una sola vez.
- Test de contexto con SQLite en memoria.
- No usar la base de datos real del usuario en los tests.

Frontend:

- Build de TypeScript y Vite en cada cambio.
- Probar manualmente los formularios y los errores de API.
- Añadir pruebas de componentes cuando exista lógica financiera relevante.

Comandos:

```bash
cd backend
mvn test

cd ../frontend
npm install
npm run build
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

Los hitos 1 y 2 quedaron completados y verificados el 2026-11-25. El 2026-11-27 se agregó la asignación manual de gastos fijos y, a continuación, el menú de secciones con la pantalla de deudas: 50 pruebas de backend en verde, `npm run build` y `npm run lint` correctos, y verificación real de `/api/health`, `/api/debts`, la conversión COP/USD/EUR de deudas y el rechazo de deudas en moneda extranjera sin tasa (400), usando una base SQLite temporal.

También el 2026-11-27 se corrigió el error al guardar deudas en EUR sobre bases SQLite creadas antes del soporte de EUR: Hibernate no modifica los `CHECK` existentes, así que al arrancar se reconstruyen `movements`, `debts` y `fixed_expenses` para admitir EUR, conservando filas y secuencias. Quedaron 61 pruebas de backend en verde.

El 2026-12-30 se añadieron las categorías (hito 7): 73 pruebas de backend en verde, `npm run build` y `npm run lint` correctos, y recorrido real en escritorio y móvil sobre una base creada por la versión anterior.

Siguiente hito sugerido: definir con el usuario si los gastos fijos necesitan frecuencia y generación automática, además de desactivación lógica. Después, actualizar `Seguimiento_Finanzas_Personales.md` y `98_Logs_IA/log_actividad.md` en la bóveda desde fuera de la app.
