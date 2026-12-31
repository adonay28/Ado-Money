import 'package:ado_money/data/app_database.dart';
import 'package:ado_money/models/sync_models.dart';
import 'package:ado_money/services/sync_api.dart';
import 'package:ado_money/services/sync_service.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:sqflite_common_ffi/sqflite_ffi.dart';

import 'helpers/fakes.dart';
import 'helpers/fixtures.dart';

void main() {
  sqfliteFfiInit();

  late AppDatabase database;
  late FakeSyncApi api;
  late SyncService service;

  setUp(() async {
    database = await openTestDatabase();
    api = FakeSyncApi();
    service = SyncService(database: database, api: api, appVersion: 'test-1');
  });

  tearDown(() => database.close());

  test(
    'push then paginated pull commits cursors and sends heartbeat',
    () async {
      await database.addExpenseOffline(testExpense());
      api.pages.addAll([
        ChangePage(changes: [periodChange()], nextSeq: 1, hasMore: true),
        ChangePage(changes: [debtChange(seq: 2)], nextSeq: 2, hasMore: false),
      ]);

      final summary = await service.synchronize(testCredentials);

      expect(summary.appliedOperations, 1);
      expect(summary.receivedChanges, 2);
      expect(summary.lastChangeSeq, 2);
      expect(api.pushedOperationIds, [
        ['op-1'],
      ]);
      expect(api.changeRequests, [0, 1]);
      expect(await database.lastChangeSeq(), 2);
      expect(await database.periods(), hasLength(1));
      expect(await database.debts(), hasLength(1));
      expect((await database.outboxOperations()).single.status, 'SYNCED');
      expect(api.heartbeats.single.lastPulledSeq, 2);
      expect(api.heartbeats.single.pendingOutbox, 0);
      expect(api.heartbeats.single.appVersion, 'test-1');
    },
  );

  test(
    'an acknowledgement loss retries the exact same opId without duplication',
    () async {
      await database.addExpenseOffline(testExpense());
      api.onPush = (_) => throw const SyncApiException('Conexión perdida');

      await expectLater(
        service.synchronize(testCredentials),
        throwsA(isA<SyncApiException>()),
      );
      expect((await database.outboxOperations()).single.status, 'PENDING');
      expect(await database.lastChangeSeq(), 0);

      api.onPush = (operations) async => [
        PushResult(opId: operations.single.opId, status: 'DUPLICATE'),
      ];
      await service.synchronize(testCredentials);

      expect(api.pushedOperationIds, [
        ['op-1'],
        ['op-1'],
      ]);
      expect(await database.movementsForPeriod('period-1'), hasLength(1));
      expect((await database.outboxOperations()).single.status, 'SYNCED');
    },
  );

  test(
    'a rejected operation remains visible as failed with the host message',
    () async {
      await database.addExpenseOffline(testExpense());
      api.onPush = (_) async => [
        const PushResult(
          opId: 'op-1',
          status: 'REJECTED',
          message: 'La quincena no existe',
        ),
      ];

      final summary = await service.synchronize(testCredentials);

      expect(summary.rejectedOperations, 1);
      final operation = (await database.outboxOperations()).single;
      expect(operation.status, 'FAILED');
      expect(operation.lastError, 'La quincena no existe');
      final movement = await database.movementById('movement-1');
      expect(movement!.localSyncStatus, 'FAILED');
      expect(movement.localSyncError, 'La quincena no existe');
    },
  );

  test('a pull failure never advances the cursor of the failed page', () async {
    api.changeError = const SyncApiException('Servidor no disponible');

    await expectLater(
      service.synchronize(testCredentials),
      throwsA(isA<SyncApiException>()),
    );

    expect(await database.lastChangeSeq(), 0);
    expect(api.heartbeats, isEmpty);
  });

  test('a non-advancing page is rejected instead of looping forever', () async {
    api.pages.add(const ChangePage(changes: [], nextSeq: 0, hasMore: true));

    await expectLater(
      service.synchronize(testCredentials),
      throwsA(isA<SyncApiException>()),
    );
    expect(await database.lastChangeSeq(), 0);
  });
}
