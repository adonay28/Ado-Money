import 'package:ado_money/data/app_database.dart';
import 'package:ado_money/models/entities.dart';
import 'package:ado_money/models/sync_models.dart';
import 'package:sqflite_common_ffi/sqflite_ffi.dart';

Future<AppDatabase> openTestDatabase() => AppDatabase(
  factory: databaseFactoryFfi,
  databasePath: inMemoryDatabasePath,
).open();

OfflineExpense testExpense({
  String id = 'movement-1',
  String opId = 'op-1',
  String currency = 'USD',
}) => OfflineExpense(
  id: id,
  opId: opId,
  clientTs: '2026-12-23T12:00:00.000Z',
  description: 'Almuerzo',
  originalAmount: '25.50',
  currency: currency,
  exchangeRateCop: currency == 'COP' ? null : '3900',
  amountCop: currency == 'COP' ? '25.50' : '99450.00',
  periodId: 'period-1',
  date: '2026-12-23',
);

Map<String, dynamic> metadata(String id) => {
  'id': id,
  'createdAt': '2026-12-23T12:00:00.000Z',
  'updatedAt': '2026-12-23T12:00:00.000Z',
  'version': 1,
  'deletedAt': null,
  'lastOpId': 'host-op-$id',
};

SyncChange periodChange({
  int seq = 1,
  String id = 'period-1',
  String opType = 'UPSERT',
}) => SyncChange(
  seq: seq,
  entity: 'period',
  entityId: id,
  opType: opType,
  createdAt: '2026-12-23T12:00:00.000Z',
  payload: {
    ...metadata(id),
    'startDate': '2026-12-25',
    'endDate': '2027-01-07',
    if (opType == 'DELETE') 'deletedAt': '2026-12-23T13:00:00.000Z',
  },
);

SyncChange debtChange({int seq = 2, String id = 'debt-1'}) => SyncChange(
  seq: seq,
  entity: 'debt',
  entityId: id,
  opType: 'UPSERT',
  createdAt: '2026-12-23T12:00:00.000Z',
  payload: {
    ...metadata(id),
    'description': 'Préstamo',
    'originalAmount': '10.00',
    'currency': 'USD',
    'exchangeRateCop': '3900',
    'amountCop': '39000.00',
  },
);

const testCredentials = DeviceCredentials(
  host: '192.168.1.20',
  port: 8080,
  deviceId: 'device-1',
  deviceToken: 'secret',
  hostId: 'host-1',
);
