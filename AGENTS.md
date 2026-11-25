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
- Los ingresos se registran manualmente.
- No leer ni escribir la bóveda de Obsidian desde la app.

Si una decisión no está definida, no la inventes. Déjala documentada como pendiente o pregunta al usuario.

## 3. Graphify es el mapa del código

Graphify debe usarse para preguntas sobre arquitectura, dependencias, flujo de datos o relaciones entre componentes.

### Antes de responder una pregunta sobre el código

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

### Después de cambiar código

Si los cambios afectan estructura, dependencias o flujos, actualiza el grafo incrementalmente:

```bash
/graphify . --update
```

Usa una construcción completa solo después de refactorizaciones grandes, eliminaciones masivas o cambios en la estructura de carpetas.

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
- Creación manual de periodos de 14 días y selección de la quincena vigente o más cercana.
- `GET/POST /api/periods`, `GET /api/periods/initial` y `GET /api/plan?periodId=...`.
- Frontend con menú horizontal de quincenas, vista de planificación, popups para ingresos y gastos, y acciones de editar y eliminar movimientos.
- Tests de contexto, salud, conversión, validación, movimientos, periodos y planes.

No implementado todavía:

- Gastos fijos.
- Vistas financieras completas con reportes y filtros adicionales.
- Almacenamiento de `periodId` en `Movement`; por ahora la asociación es por rango de fechas.

El siguiente hito es la configuración de gastos fijos, siguiendo `AI_HANDOFF.md`.

## 5. Estructura y estilo

- Mantén los controladores delgados.
- Coloca reglas de negocio en servicios testeables.
- Usa DTOs para entrada y salida de la API.
- Valida importes, monedas, fechas y tasas.
- Conserva `BigDecimal` para dinero; no uses `double`.
- No sobrescribas importes originales con conversiones.
- Mantén la configuración de CORS limitada al frontend local.
- No almacenes secretos en el repositorio.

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

- Los tests de persistencia usan SQLite en memoria.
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
7. Actualiza Graphify si cambió la estructura del código.
8. No hagas commits ni cambies Git salvo que el usuario lo pida.

## 8. Decisiones pendientes

No deben darse por resueltas:

- Tasa de gastos fijos en USD.
- Necesidad de ingresos recurrentes.
- Criterios verificables de finalización.
