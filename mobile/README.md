# Ado-Money para Android

Cliente Flutter **local-first** para revisar la planificación de Ado-Money y registrar gastos desde un teléfono Android. Funciona con la caché local aunque el servidor no esté disponible y sincroniza únicamente con un servidor Ado-Money en la red local.

## Alcance

- Consulta las quincenas y sus movimientos guardados en el teléfono.
- Muestra ingresos, gastos y saldo de la quincena seleccionada.
- Agrega gastos sin conexión en **COP, USD o EUR**.
- Solicita manualmente la tasa **COP por USD** o **COP por EUR** cuando corresponde.
- Replica y muestra gastos fijos, deudas y categorías, incluido el total de deudas en COP, el día de vencimiento, el icono y el orden de cada gasto fijo. La base local es la versión 5: añade `due_day`, `icon` y `sort_order` en `fixed_expenses`. Si el mes no tiene ese día, se muestra el último día del mes. Un gasto sin icono se muestra con el icono de repetición. La lista sigue el orden guardado en el escritorio.
- Señala cada movimiento como **Pendiente**, **Sincronizado** o **Error**.
- Sincroniza al abrir la app, con el botón **Sincronizar ahora** o al deslizar para actualizar.
- Envía un heartbeat después de sincronizar y cada 30 segundos mientras la app está activa.

El cliente no crea quincenas automáticamente, no consulta tasas externas y no usa servicios en la nube.

## Requisitos

- Flutter estable con Dart 3.14 o compatible. En este entorno el binario es `/Users/adonay/Development/flutter/bin/flutter`.
- Android SDK. En este entorno está en `/Users/adonay/Library/Android/sdk`.
- JDK 17 o compatible para compilar la variante Android. La compilación se verificó con el JDK 27 disponible en `/Users/adonay/Documents/oracleJdk-27.jdk/Contents/Home`.
- Android 6.0 (API 23) o posterior.
- Servidor Ado-Money con los endpoints `/api/sync` accesible desde la misma red local.

Desde `mobile/`:

```bash
export ANDROID_HOME=/Users/adonay/Library/Android/sdk
export ANDROID_SDK_ROOT="$ANDROID_HOME"
FLUTTER=/Users/adonay/Development/flutter/bin/flutter

"$FLUTTER" pub get
"$FLUTTER" analyze
"$FLUTTER" test
```

Con un dispositivo o emulador configurado:

```bash
"$FLUTTER" devices
"$FLUTTER" run --debug
```

Para generar la APK release universal cuando el JDK y el SDK estén configurados:

```bash
"$FLUTTER" build apk --release
```

El resultado queda en `build/app/outputs/flutter-apk/app-release.apk`. La versión actual es `0.1.0+1` (`versionName` `0.1.0`) y el icono de lanzador se genera a partir de `assets/icon/app_icon.png`, con capas legacy y adaptive para Android 8 o posterior.

## Vinculación

El teléfono y el servidor deben poder comunicarse por la red local. El servidor no debe escuchar únicamente en `localhost`: desde el teléfono, `localhost` identifica al propio teléfono.

### QR

1. Genera el QR de vinculación en Ado-Money.
2. En Android, pulsa **Escanear QR de vinculación** y autoriza la cámara.
3. La app valida el JSON, el servicio `_ado-money._tcp.local.` y la fecha de vencimiento.
4. Intenta descubrir el servidor mediante mDNS y completa la vinculación con el token del QR.

El QR esperado contiene:

```json
{
  "v": 1,
  "service": "_ado-money._tcp.local.",
  "port": 8080,
  "pairingToken": "...",
  "expiresAt": "2026-12-23T13:00:00Z",
  "hostId": "opcional"
}
```

### IP y puerto manual

La configuración manual está siempre disponible y no depende de QR ni de mDNS. Introduce:

- **IP o nombre del servidor**, por ejemplo `192.168.1.20`, sin `http://` ni rutas.
- **Puerto**, normalmente `8080`.
- **Token de vinculación**.
- **Nombre de este dispositivo**.

Después de escanear un QR, si el descubrimiento falla, el token y el puerto quedan cargados para completar manualmente solo la IP. El descubrimiento mDNS es de mejor esfuerzo e IPv4; algunas redes bloquean multicast.

La respuesta de vinculación entrega `deviceId` y `deviceToken`. Las credenciales y los datos de conexión se guardan con `flutter_secure_storage`. El token de vinculación del formulario no se usa como credencial permanente.

**Desvincular dispositivo** borra las credenciales seguras, pero conserva la caché SQLite y los gastos pendientes.

## Comportamiento sin conexión y sincronización

### Escritura local atómica

Al guardar un gasto se genera una sola vez el UUID del movimiento y el `opId` de la operación. En **una única transacción SQLite** se insertan:

1. El movimiento optimista en `movements`, con estado local `PENDING` y su equivalente COP calculado para poder mostrar el plan sin conexión.
2. La operación `movement/create` en `outbox_queue`.

Si cualquiera de las dos escrituras falla, se revierten ambas. El payload contiene los importes como strings decimales y no envía `amountCop`: el servidor vuelve a calcularlo y sigue siendo la fuente canónica.

Las tablas locales son:

- `periods`
- `movements`
- `fixed_expenses`
- `debts`
- `outbox_queue(op_id, entity, op_type, payload, client_ts, status, last_error)`
- `sync_state(key, value)`

Los importes se almacenan como `TEXT`. Los cálculos usan `Decimal` y redondeo `HALF_UP` a dos decimales, nunca `double`.

### Orden de sync

Cada sincronización ejecuta **push antes que pull**:

1. Envía las operaciones `PENDING` a `POST /api/sync/push` con Bearer token.
2. Marca `APPLIED`, `DUPLICATE` y `STALE` como sincronizadas. Marca `REJECTED` como `FAILED` y conserva el mensaje del servidor.
3. Si se pierde la respuesta de red, las operaciones quedan pendientes. El siguiente intento reutiliza exactamente el mismo `opId`, por lo que una respuesta `DUPLICATE` no crea otro gasto.
4. Descarga `GET /api/sync/changes` en páginas de 200 desde `last_change_seq`. La primera sincronización comienza en `since=0`.
5. Cada página y el nuevo cursor se aplican en una transacción. Si una página falla, sus filas y su cursor se revierten; páginas anteriores ya confirmadas conservan su cursor.
6. Los cambios `DELETE` se guardan como tombstones. Las consultas de la interfaz ocultan cualquier fila con `deletedAt`.
7. Envía el heartbeat con el cursor real y el número de operaciones pendientes.

Una operación rechazada permanece visible con su error y no se reenvía automáticamente. Un fallo de red no borra la caché ni impide seguir agregando gastos.

## Red y permisos Android

El manifiesto declara:

- `INTERNET` y `ACCESS_NETWORK_STATE` para HTTP LAN.
- `CAMERA` para leer el QR.
- `CHANGE_WIFI_MULTICAST_STATE` para el descubrimiento mDNS de mejor esfuerzo.

La comunicación se construye siempre con `http://` y `usesCleartextTraffic` está habilitado intencionalmente para admitir IP locales dinámicas. Por ese motivo, la app debe usarse únicamente en una red local de confianza; no implementa TLS ni sincronización por Internet.

No se ha añadido ningún servicio de sincronización en segundo plano.

## Pruebas

La suite incluye:

- Inserción atómica de gasto y outbox, incluidos conflictos en ambas direcciones y rollback completo.
- Reintento tras pérdida de ack con el mismo `opId`.
- Resultados `APPLIED`, `DUPLICATE` y `REJECTED`, y estado visible del movimiento.
- Pull paginado, heartbeat, cursores atómicos, páginas inválidas y tombstones.
- Aplicación idempotente de páginas y resultados.
- Contrato HTTP: rutas, Bearer token, query de cambios y strings decimales.
- Validación y vencimiento del QR.
- Conversión COP/USD/EUR, redondeo `HALF_UP` y precisión mayor que la de IEEE-754.
- Widgets del formulario de gasto y validación de tasa manual.

Verificación automatizada ejecutada en este entorno:

```bash
"$FLUTTER" analyze
"$FLUTTER" test
"$FLUTTER" build apk --release
```

Resultado: 22 pruebas unitarias/widget en verde, análisis estático sin incidencias y APK release `0.1.0` generada correctamente en `build/app/outputs/flutter-apk/app-release.apk`. No se ha verificado todavía la interfaz en un dispositivo físico o emulador Android.

Con un host de prueba escuchando en `localhost:18080`, también se ejecutó correctamente la integración real entre el motor Dart y Spring Boot (emparejamiento, pull inicial, gasto offline, push/pull, conversión canónica y heartbeat):

```bash
"$FLUTTER" test test/host_integration_test.dart \
  --dart-define=ADO_MONEY_HOST_INTEGRATION=true \
  --dart-define=ADO_MONEY_TEST_HOST=http://localhost:18080
```

Esta prueba usa una base SQLite temporal del host y no se ejecuta por defecto en la suite normal.

## Limitaciones actuales

- Solo permite crear gastos; no edita ni elimina movimientos y no registra ingresos, gastos fijos o deudas.
- No aplica plantillas de gastos fijos a una quincena desde Android.
- No ofrece todavía un flujo correctivo para una operación `REJECTED`; conserva el gasto y el mensaje para no perder datos.
- No hay sincronización en segundo plano ni programada cuando Android detiene la app.
- La base SQLite de datos financieros no está cifrada; las credenciales sí usan almacenamiento seguro del sistema.
- El descubrimiento mDNS no sustituye la configuración manual en redes que bloquean multicast.
