import 'package:ado_money/data/app_database.dart';
import 'package:ado_money/models/sync_models.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:sqflite_common_ffi/sqflite_ffi.dart';

import 'helpers/fixtures.dart';

void main() {
  sqfliteFfiInit();

  late AppDatabase database;

  setUp(() async {
    database = await openTestDatabase();
  });

  tearDown(() => database.close());

  group('offline expense transaction', () {
    test(
      'inserts the movement and decimal-string outbox operation together',
      () async {
        await database.addExpenseOffline(testExpense());

        final movement = await database.movementById('movement-1');
        expect(movement, isNotNull);
        expect(movement!.amountCop, '99450.00');
        expect(movement.localSyncStatus, 'PENDING');
        final outbox = await database.outboxOperations();
        expect(outbox, hasLength(1));
        expect(outbox.single.opId, 'op-1');
        expect(outbox.single.status, 'PENDING');
        expect(outbox.single.payload['originalAmount'], '25.50');
        expect(outbox.single.payload['exchangeRateCop'], '3900');
        expect(outbox.single.payload.containsKey('amountCop'), isFalse);
      },
    );

    test('a duplicate opId rolls back the second movement', () async {
      await database.addExpenseOffline(testExpense());

      await expectLater(
        database.addExpenseOffline(testExpense(id: 'movement-2')),
        throwsA(isA<DatabaseException>()),
      );

      expect(await database.movementById('movement-2'), isNull);
      expect(await database.outboxOperations(), hasLength(1));
    });

    test(
      'a movement conflict rolls back the newly inserted outbox row',
      () async {
        await database.addExpenseOffline(testExpense());

        await expectLater(
          database.addExpenseOffline(testExpense(opId: 'op-2')),
          throwsA(isA<DatabaseException>()),
        );

        final outbox = await database.outboxOperations();
        expect(outbox, hasLength(1));
        expect(outbox.single.opId, 'op-1');
      },
    );
  });

  group('change pages and cursor', () {
    test('applying the same page twice is idempotent', () async {
      final page = ChangePage(
        changes: [periodChange()],
        nextSeq: 1,
        hasMore: false,
      );
      await database.applyChangePage(page);
      await database.applyChangePage(page);

      expect(await database.lastChangeSeq(), 1);
      expect(await database.periods(), hasLength(1));
    });

    test(
      'a malformed change rolls back earlier rows and does not advance',
      () async {
        await database.applyChangePage(
          ChangePage(changes: [periodChange()], nextSeq: 1, hasMore: false),
        );
        final invalid = SyncChange(
          seq: 3,
          entity: 'unknown',
          entityId: 'x',
          opType: 'UPSERT',
          payload: metadata('x'),
          createdAt: '2026-12-23T12:00:00.000Z',
        );

        await expectLater(
          database.applyChangePage(
            ChangePage(
              changes: [debtChange(seq: 2), invalid],
              nextSeq: 3,
              hasMore: false,
            ),
          ),
          throwsStateError,
        );

        expect(await database.lastChangeSeq(), 1);
        expect(await database.debts(), isEmpty);
      },
    );

    test('stores a fixed expense due day from a change page', () async {
      await database.applyChangePage(
        ChangePage(
          changes: [
            SyncChange(
              seq: 1,
              entity: 'fixedExpense',
              entityId: 'fixed-1',
              opType: 'UPSERT',
              createdAt: '2026-12-23T12:00:00.000Z',
              payload: {
                ...metadata('fixed-1'),
                'description': 'Arriendo',
                'originalAmount': '1450000',
                'currency': 'COP',
                'categoryId': null,
                'dueDay': 31,
                'icon': 'HOME',
                'sortOrder': 2,
              },
            ),
          ],
          nextSeq: 1,
          hasMore: false,
        ),
      );

      final expenses = await database.fixedExpenses();
      expect(expenses, hasLength(1));
      expect(expenses.single.dueDay, 31);
      expect(expenses.single.icon, 'HOME');
      expect(expenses.single.sortOrder, 2);
      expect(expenses.single.originalAmount, '1450000');
      expect(expenses.single.currency, 'COP');
    });

    test('an older fixed expense change keeps the default icon', () async {
      await database.applyChangePage(
        ChangePage(
          changes: [
            SyncChange(
              seq: 1,
              entity: 'fixedExpense',
              entityId: 'fixed-1',
              opType: 'UPSERT',
              createdAt: '2026-12-23T12:00:00.000Z',
              payload: {
                ...metadata('fixed-1'),
                'description': 'Internet',
                'originalAmount': '30',
                'currency': 'USD',
                'categoryId': null,
                'dueDay': null,
              },
            ),
          ],
          nextSeq: 1,
          hasMore: false,
        ),
      );

      final expenses = await database.fixedExpenses();
      expect(expenses.single.icon, 'REPEAT');
      expect(expenses.single.sortOrder, 0);
      expect(expenses.single.originalAmount, '30');
      expect(expenses.single.currency, 'USD');
    });

    test('lists fixed expenses in the saved order', () async {
      await database.applyChangePage(
        ChangePage(
          changes: [
            SyncChange(
              seq: 1,
              entity: 'fixedExpense',
              entityId: 'fixed-b',
              opType: 'UPSERT',
              createdAt: '2026-12-23T12:00:00.000Z',
              payload: {
                ...metadata('fixed-b'),
                'description': 'Spotify',
                'originalAmount': '5.99',
                'currency': 'USD',
                'sortOrder': 0,
              },
            ),
            SyncChange(
              seq: 2,
              entity: 'fixedExpense',
              entityId: 'fixed-a',
              opType: 'UPSERT',
              createdAt: '2026-12-23T12:00:01.000Z',
              payload: {
                ...metadata('fixed-a'),
                'description': 'Arriendo',
                'originalAmount': '1450000',
                'currency': 'COP',
                'sortOrder': 1,
              },
            ),
          ],
          nextSeq: 2,
          hasMore: false,
        ),
      );

      final expenses = await database.fixedExpenses();
      expect(expenses.map((expense) => expense.description), ['Spotify', 'Arriendo']);
    });

    test('stores a category change and keeps the cursor', () async {
      await database.applyChangePage(
        ChangePage(
          changes: [
            SyncChange(
              seq: 1,
              entity: 'category',
              entityId: 'category-1',
              opType: 'UPSERT',
              createdAt: '2026-12-23T12:00:00.000Z',
              payload: {
                ...metadata('category-1'),
                'name': 'Trabajo',
                'icon': 'WORK',
              },
            ),
          ],
          nextSeq: 1,
          hasMore: false,
        ),
      );

      expect(await database.lastChangeSeq(), 1);
    });

    test(
      'tombstones remain replicated but are hidden from UI queries',
      () async {
        await database.applyChangePage(
          ChangePage(changes: [periodChange()], nextSeq: 1, hasMore: false),
        );
        await database.applyChangePage(
          ChangePage(
            changes: [periodChange(seq: 2, opType: 'DELETE')],
            nextSeq: 2,
            hasMore: false,
          ),
        );

        expect(await database.periods(), isEmpty);
        expect(await database.lastChangeSeq(), 2);
      },
    );

    test(
      'push result handling is idempotent and updates visible state',
      () async {
        await database.addExpenseOffline(testExpense());
        const result = PushResult(
          opId: 'op-1',
          status: 'APPLIED',
          changeSeq: 1,
        );
        await database.applyPushResults([result]);
        await database.applyPushResults([result]);

        expect((await database.outboxOperations()).single.status, 'SYNCED');
        expect(
          (await database.movementById('movement-1'))!.localSyncStatus,
          'SYNCED',
        );
      },
    );
  });
}
