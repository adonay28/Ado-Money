# AGENTS.md — Ado-Money

Instrucciones para agentes que trabajen en este repositorio.

## 1. Contexto del proyecto

Ado-Money es una app personal de planificación financiera por quincenas. El código vive en `/Users/adonay/Documents/Ado-Money`, fuera de la bóveda de Obsidian.

Stack:

- Backend: Spring Boot 4.2, Java 21 y SQLite.
- Frontend: React 19, Vite y TypeScript.
- Ejecución local.

Documentos de referencia:

- `README.md`: visión general, reglas, arquitectura y comandos.
- `AI_HANDOFF.md`: plan de implementación por hitos y criterios de aceptación.
- `02_Proyectos/Finanzas_Personales/Maquina/00_Alcance_Tecnico.md` en la bóveda: fuente de decisiones de producto.

## 2. Reglas de producto que no se deben romper

- Moneda principal: **COP**.
- Movimientos permitidos en **USD**.
- La tasa se expresa en **COP por USD** y se captura al registrar el movimiento.
- No consultar tipos de cambio externos.
- Conservar importe y moneda originales.
- Calcular y guardar el equivalente en COP.
- Cada periodo quincenal se crea **manualmente**.
- No crear periodos automáticamente.
- El primer periodo inicia el **2026-11-27**, dura 14 días y normalmente empieza en viernes.
- Los gastos fijos y su frecuencia se configuran en la app.
- Las deudas se guardan con descripción, importe y moneda; en USD su tasa COP por USD se captura al registrar la deuda (decisión confirmada el 2026-11-27).
- Los ingresos se registran manualmente.
- Las categorías son opcionales y las edita el usuario; la lista inicial se crea una sola vez. Eliminar una categoría nunca borra registros ni cambia importes (decisión confirmada el 2026-12-30).
- No leer ni escribir la bóveda de Obsidian desde la app.

Si una decisión no está definida, no la inventes. Déjala documentada como pendiente o pregunta al usuario.

## 3. Graphify es el mapa del código

Graphify debe usarse como **mapa estructural rápido** para evitar búsquedas ciegas y la lectura de múltiples archivos completos. No sustituye la lectura puntual cuando la ubicación ya es conocida.

### Cuándo consultar el grafo primero

- **Exploración inicial:** necesitas ubicar módulos, servicios, controladores, clases o notas relacionadas con un dominio o concepto.
- **Análisis de impacto y dependencias:** vas a modificar, renombrar o eliminar una función, interfaz, endpoint, evento o nota y necesitas saber quién lo invoca o referencia.
- **Trazabilidad de flujo:** quieres seguir una cadena de llamadas o relaciones entre componentes sin abrir cinco a diez archivos a ciegas.

### Cuándo no usar Graphify

- **Ruta y símbolo conocidos:** ya conoces el archivo exacto y el método, sección o línea que debes leer o editar.
- **Cambios locales o triviales:** ajustes puntuales, typos, configuración simple o ediciones dentro de un único archivo ya cargado en contexto.
- **Fallo o grafo desactualizado:** si el grafo no devuelve resultados claros o sospechas que está desfasado tras cambios recientes, pasa a búsqueda directa de archivos/texto y reindexa al terminar si aplica.

### Reglas de eficiencia al consultar

- Pide solo los nodos, relaciones o firmas necesarios para responder; evita pedir subgrafos amplios si bastan los vecinos directos.
- Una vez que el grafo identifique los uno a tres archivos relevantes, abre únicamente esos fragmentos o archivos en lugar de explorar ramas laterales no solicitadas.
- No repitas consultas idénticas a Graphify en el mismo turno si ya obtuviste los nodos y dependencias.

### Antes de responder una pregunta sobre el código (cuando aplique)

1. Comprueba si existe `graphify-out/graph.json`.
2. Si existe, consulta el grafo antes de reconstruirlo:

   ```bash
   graphify query "¿Cómo fluye un movimiento desde el controlador hasta SQLite?"
   graphify query "¿Qué componentes participan en la creación manual de periodos?"
   graphify path "MovementController" "MovementService"
   graphify explain "Movement"
   ```

3. No ejecutes detección ni una construcción completa si el grafo ya existe y la petición es una pregunta normal sobre el código.
4. Usa la información del grafo y cita `source_location` cuando apoyes una afirmación concreta en un archivo.
5. Si el grafo no contiene una relación, no la inventes. Verifica el código o indica que la relación no está representada.

### Si no existe el grafo

Ejecuta el flujo completo desde la raíz del repositorio:

```bash
/graphify .
```

Graphify genera:

- `graphify-out/graph.html`
- `graphify-out/GRAPH_REPORT.md`
- `graphify-out/graph.json`

Estos archivos son locales y están ignorados por Git.

### Actualización del grafo

No actualices Graphify automáticamente después de cada cambio. Hazlo **solo cuando el usuario lo pida explícitamente**.

Cuando el usuario solicite la actualización:

- Para cambios incrementales, usa `/graphify . --update`.
- Si el grafo quedó desfasado, podó nodos o hubo refactorizaciones grandes, eliminaciones masivas o cambios de carpetas, usa `/graphify .` para una construcción completa.

### Reglas de honestidad de Graphify

- Nunca inventes nodos, aristas o comunidades.
- Distingue relaciones extraídas de relaciones inferidas.
- Si una extracción queda parcial, informa qué archivos no se leyeron completos.
- No ocultes advertencias de integridad del grafo.
- No pidas claves de API para Graphify; el código se extrae estructuralmente sin LLM.

## 4. Estado actual del código

Implementado:

- Aplicación Spring Boot.
- Configuración de SQLite.
- `GET /api/health`.
- `POST/GET /api/movements`, `PUT /api/movements/{id}` y `DELETE /api/movements/{id}` con DTOs, validación y conversión.
- Equivalente en COP con 2 decimales y redondeo `HALF_UP`; importe y tasa originales conservados.
- `Movement.periodId` guarda la quincena; la fecha del movimiento es opcional y el plan filtra por quincena.
- Creación manual de periodos de 14 días y selección de la quincena vigente o más cercana.
- `GET/POST /api/periods`, `GET /api/periods/initial` y `GET /api/plan?periodId=...`.
- Frontend con menú horizontal de quincenas, vista de planificación, popups para ingresos y gastos, edición, eliminación y traslado de movimientos entre quincenas.
- Gastos fijos repetibles: alta, edición, eliminación, panel lateral y orden persistido de la lista. Cada gasto fijo guarda el icono que elige el usuario, independiente de la categoría.
- Día de vencimiento opcional en cada gasto fijo: entero de 1 a 31 o vacío, informativo. Si el mes no tiene ese día, la app muestra el último día de ese mes y el día guardado no cambia. No genera gastos ni periodos.
- Asignación de un gasto fijo a la quincena visible arrastrándolo o con «Agregar a planificación actual»; se crea un movimiento de gasto enlazado.
- Tasa COP por USD solicitada al asignar un gasto fijo en USD y bloqueo de duplicados por quincena.
- Menú de secciones para alternar entre planificación y deudas.
- Deudas persistidas en SQLite: `GET/POST /api/debts` y `PUT/DELETE /api/debts/{id}`, con alta, edición, eliminación y total en COP en el frontend.
- Tasa COP por USD capturada al registrar una deuda en USD; equivalente en COP con 2 decimales y `HALF_UP`.
- UUID y metadatos de sincronización, borrado lógico y migración pre-Hibernate con respaldo para bases legacy.
- Changelog monotónico, emparejamiento QR, tokens por dispositivo, push idempotente, pull incremental, LWW, heartbeat y mDNS con fallback IP:puerto.
- Sección «Sincronización» en React con estado de dispositivos Android.
- Cliente Flutter en `mobile/` con SQLite local, outbox atómico, gastos offline, sync al abrir/manual y réplicas de periodos, movimientos, gastos fijos, deudas y categorías.
- Categorías con icono: `GET/POST /api/categories` y `PUT/DELETE /api/categories/{id}`, pantalla de gestión, categoría opcional en movimientos y gastos fijos (el movimiento hereda la de su gasto fijo) y columna en la tabla.
- Lista inicial de categorías creada una sola vez, marcada en `sync_settings`, con UUID deterministas. La migración añade `categories` y `category_id` sin depender de `ddl-auto` ni de `PRAGMA user_version`.
- Tests de contexto, salud, conversión, validación, movimientos, periodos, planes, gastos fijos, deudas, categorías, migración y sincronización.

No implementado todavía:

- Frecuencia configurable y generación automática de gastos fijos.
- Desactivación lógica (activo/inactivo) de gastos fijos.
- Vistas financieras completas con reportes y filtros adicionales.

El siguiente hito es validar la APK en un dispositivo Android real (QR, offline, reconexión y mDNS) y después decidir con el usuario si la frecuencia automática de gastos fijos es necesaria, siguiendo `AI_HANDOFF.md`.

## 5. Estructura y estilo

- Mantén los controladores delgados.
- Coloca reglas de negocio en servicios testeables.
- Usa DTOs para entrada y salida de la API.
- Valida importes, monedas, fechas y tasas.
- Conserva `BigDecimal` para dinero; no uses `double`.
- No sobrescribas importes originales con conversiones.
- Mantén la configuración de CORS limitada al frontend local.
- No almacenes secretos en el repositorio.
- Para gastos fijos en USD, captura la tasa al asignarlos; no consultes tasas externas.

## 6. Pruebas obligatorias

Después de modificar backend:

```bash
cd backend
mvn test
```

Después de modificar frontend:

```bash
cd frontend
npm run build
npm run lint
```

Reglas:

- Los tests de persistencia usan SQLite en memoria; los de migración, un archivo temporal.
- No uses `backend/data/ado-money.db` en los tests.
- Añade pruebas para conversión, validación y periodos cuando esos módulos existan.
- Verifica el arranque real y `/api/health` después de cambios de configuración.

## 7. Flujo de trabajo recomendado

1. Lee `README.md` y la sección relevante de `AI_HANDOFF.md`.
2. Consulta Graphify para localizar componentes afectados.
3. Implementa un hito pequeño y verificable.
4. Añade o actualiza pruebas.
5. Ejecuta tests, build y lint.
6. Actualiza `AI_HANDOFF.md` si cambian decisiones o el plan.
7. Actualiza Graphify solo si el usuario lo pide explícitamente.
8. Haz un commit después de cada cambio funcional verificado. No hagas push ni cambies remotes sin petición.
9. **Al terminar la tarea, deja la app ejecutándose localmente** para que puedas probar el resultado y pedir cambios sin tener que arrancarla tú. Arranca `./dev.sh` en segundo plano (por ejemplo `nohup ./dev.sh > dev-run.log 2>&1 &`, o una shell en background) y no lo detengas al finalizar. Si `8080` o `5173` están ocupados, **elige otros puertos libres** sin detener los procesos existentes: usa `ADO_MONEY_PORT` para el backend, arranca Vite con `npm run dev -- --port <puerto libre> --strictPort` y apunta el proxy de `/api` en `frontend/vite.config.ts` a ese mismo puerto del backend. Verifica `curl -fsS http://localhost:<puerto backend>/api/health` y reporta las URLs reales del frontend y del backend.
10. **No hagas merge a `main` ni cierres el worktree sin petición explícita.** Tú decides si el feature se integra después de probar la versión local; hasta entonces conserva la rama, los cambios y los procesos en ejecución.
11. **Después de hacer merge a `main`, detén la app de pruebas.** Termina los procesos de backend y frontend que arrancaste para esta tarea y libera sus puertos; no dejes servidores de prueba corriendo tras el merge.
12. **La frase «merge done» es una petición explícita.** Cuando el usuario escriba «merge done», significa que terminó de probar y quiere que (a) integres la rama en `main` y (b) detengas las apps de prueba y liberes sus puertos. Ejecuta ambas cosas sin pedir confirmación adicional y reporta el commit de merge y los puertos liberados.

## 8. Decisiones pendientes

No deben darse por resueltas:

- Necesidad de frecuencia automática para gastos fijos.
- Necesidad de ingresos recurrentes.
- Criterios verificables de finalización.

La tasa de gastos fijos en USD ya se captura al asignarlos a una quincena; la plantilla no guarda tasa.
