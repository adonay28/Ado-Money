import 'dart:convert';

import 'package:path/path.dart' as p;
import 'package:sqflite/sqflite.dart';

import '../models/entities.dart';
import '../models/sync_models.dart';

final class AppDatabase {
  AppDatabase({this.factory, this.databasePath});

  final DatabaseFactory? factory;
  final String? databasePath;
  Database? _database;

  Future<AppDatabase> open() async {
    if (_database != null) return this;
    final path =
        databasePath ??
        p.join(await databaseFactory.getDatabasesPath(), 'ado_money_mobile.db');
    _database = await (factory ?? databaseFactory).openDatabase(
      path,
      options: OpenDatabaseOptions(
        version: 5,
        onCreate: (db, version) async {
          await db.execute('''
            CREATE TABLE periods (
              id TEXT PRIMARY KEY,
              start_date TEXT NOT NULL,
              end_date TEXT NOT NULL,
              created_at TEXT,
              updated_at TEXT,
              version INTEGER NOT NULL DEFAULT 0,
              deleted_at TEXT,
              last_op_id TEXT
            )
          ''');
          await db.execute('''
            CREATE TABLE movements (
              id TEXT PRIMARY KEY,
              type TEXT NOT NULL,
              date TEXT,
              description TEXT NOT NULL,
              original_amount TEXT NOT NULL,
              currency TEXT NOT NULL,
              exchange_rate_cop TEXT,
              amount_cop TEXT NOT NULL,
              period_id TEXT,
              fixed_expense_id TEXT,
              category_id TEXT,
              created_at TEXT,
              updated_at TEXT,
              version INTEGER NOT NULL DEFAULT 0,
              deleted_at TEXT,
              last_op_id TEXT,
              local_sync_status TEXT NOT NULL DEFAULT 'SYNCED',
              local_sync_error TEXT,
              outbox_op_id TEXT
            )
          ''');
          await db.execute('''
            CREATE TABLE fixed_expenses (
              id TEXT PRIMARY KEY,
              description TEXT NOT NULL,
              original_amount TEXT NOT NULL,
              currency TEXT NOT NULL,
              category_id TEXT,
              due_day INTEGER,
              icon TEXT NOT NULL DEFAULT 'REPEAT',
              sort_order INTEGER NOT NULL DEFAULT 0,
              created_at TEXT,
              updated_at TEXT,
              version INTEGER NOT NULL DEFAULT 0,
              deleted_at TEXT,
              last_op_id TEXT
            )
          ''');
          await db.execute('''
            CREATE TABLE categories (
              id TEXT PRIMARY KEY,
              name TEXT NOT NULL,
              icon TEXT NOT NULL,
              created_at TEXT,
              updated_at TEXT,
              version INTEGER NOT NULL DEFAULT 0,
              deleted_at TEXT,
              last_op_id TEXT
            )
          ''');
          await db.execute('''
            CREATE TABLE debts (
              id TEXT PRIMARY KEY,
              description TEXT NOT NULL,
              original_amount TEXT NOT NULL,
              currency TEXT NOT NULL,
              exchange_rate_cop TEXT,
              amount_cop TEXT NOT NULL,
              created_at TEXT,
              updated_at TEXT,
              version INTEGER NOT NULL DEFAULT 0,
              deleted_at TEXT,
              last_op_id TEXT
            )
          ''');
          await db.execute('''
            CREATE TABLE outbox_queue (
              op_id TEXT PRIMARY KEY,
              entity TEXT NOT NULL,
              op_type TEXT NOT NULL,
              payload TEXT NOT NULL,
              client_ts TEXT NOT NULL,
              status TEXT NOT NULL,
              last_error TEXT
            )
          ''');
          await db.execute('''
            CREATE TABLE sync_state (
              key TEXT PRIMARY KEY,
              value TEXT NOT NULL
            )
          ''');
          await db.execute(
            'CREATE INDEX movements_period_idx ON movements(period_id)',
          );
          await db.execute(
            'CREATE INDEX outbox_status_idx ON outbox_queue(status, client_ts)',
          );
        },
        onUpgrade: (db, oldVersion, newVersion) async {
          if (oldVersion < 2) {
            await db.execute('ALTER TABLE movements ADD COLUMN category_id TEXT');
            await db.execute(
              'ALTER TABLE fixed_expenses ADD COLUMN category_id TEXT',
            );
            await db.execute('''
              CREATE TABLE categories (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                icon TEXT NOT NULL,
                created_at TEXT,
                updated_at TEXT,
                version INTEGER NOT NULL DEFAULT 0,
                deleted_at TEXT,
                last_op_id TEXT
              )
            ''');
          }
          if (oldVersion < 3) {
            await db.execute(
              'ALTER TABLE fixed_expenses ADD COLUMN due_day INTEGER',
            );
          }
          if (oldVersion < 4) {
            await db.execute(
              "ALTER TABLE fixed_expenses ADD COLUMN icon TEXT NOT NULL DEFAULT 'REPEAT'",
            );
          }
          if (oldVersion < 5) {
            await db.execute(
              'ALTER TABLE fixed_expenses ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0',
            );
          }
        },
      ),
    );
    return this;
  }

  Database get _db {
    final database = _database;
    if (database == null) throw StateError('La base de datos no está abierta.');
    return database;
  }

  Future<void> close() async {
    await _database?.close();
    _database = null;
  }

  Future<Movement> addExpenseOffline(OfflineExpense expense) {
    return _db.transaction((txn) async {
      final payload = <String, dynamic>{
        'id': expense.id,
        'type': 'EXPENSE',
        if (expense.date != null) 'date': expense.date,
        'description': expense.description,
        'originalAmount': expense.originalAmount,
        'currency': expense.currency,
        if (expense.exchangeRateCop != null)
          'exchangeRateCop': expense.exchangeRateCop,
        'periodId': expense.periodId,
      };
      await txn.insert('outbox_queue', {
        'op_id': expense.opId,
        'entity': 'movement',
        'op_type': 'create',
        'payload': jsonEncode(payload),
        'client_ts': expense.clientTs,
        'status': 'PENDING',
        'last_error': null,
      });
      await txn.insert('movements', {
        'id': expense.id,
        'type': 'EXPENSE',
        'date': expense.date,
        'description': expense.description,
        'original_amount': expense.originalAmount,
        'currency': expense.currency,
        'exchange_rate_cop': expense.exchangeRateCop,
        'amount_cop': expense.amountCop,
          'period_id': expense.periodId,
          'fixed_expense_id': null,
          'category_id': null,
        'created_at': expense.clientTs,
        'updated_at': expense.clientTs,
        'version': 0,
        'deleted_at': null,
        'last_op_id': expense.opId,
        'local_sync_status': 'PENDING',
        'local_sync_error': null,
        'outbox_op_id': expense.opId,
      });
      return (await movementById(expense.id, executor: txn))!;
    });
  }

  Future<List<Period>> periods({DatabaseExecutor? executor}) async {
    final rows = await (executor ?? _db).query(
      'periods',
      where: 'deleted_at IS NULL',
      orderBy: 'start_date ASC, id ASC',
    );
    return rows.map(Period.fromMap).toList(growable: false);
  }

  Future<List<Movement>> movementsForPeriod(
    String periodId, {
    DatabaseExecutor? executor,
  }) async {
    final rows = await (executor ?? _db).query(
      'movements',
      where: 'period_id = ? AND deleted_at IS NULL',
      whereArgs: [periodId],
      orderBy: 'date IS NULL ASC, date DESC, created_at DESC, id DESC',
    );
    return rows.map(Movement.fromMap).toList(growable: false);
  }

  Future<Movement?> movementById(
    String id, {
    DatabaseExecutor? executor,
  }) async {
    final rows = await (executor ?? _db).query(
      'movements',
      where: 'id = ?',
      whereArgs: [id],
      limit: 1,
    );
    return rows.isEmpty ? null : Movement.fromMap(rows.first);
  }

  Future<List<FixedExpense>> fixedExpenses() async {
    final rows = await _db.query(
      'fixed_expenses',
      where: 'deleted_at IS NULL',
      orderBy: 'sort_order ASC, created_at ASC, id ASC',
    );
    return rows.map(FixedExpense.fromMap).toList(growable: false);
  }

  Future<List<Debt>> debts() async {
    final rows = await _db.query(
      'debts',
      where: 'deleted_at IS NULL',
      orderBy: 'description COLLATE NOCASE ASC, id ASC',
    );
    return rows.map(Debt.fromMap).toList(growable: false);
  }

  Future<List<OutboxOperation>> pendingOperations({int limit = 100}) async {
    final rows = await _db.query(
      'outbox_queue',
      where: 'status = ?',
      whereArgs: ['PENDING'],
      orderBy: 'client_ts ASC, op_id ASC',
      limit: limit,
    );
    return rows.map(OutboxOperation.fromMap).toList(growable: false);
  }

  Future<List<OutboxOperation>> outboxOperations() async {
    final rows = await _db.query(
      'outbox_queue',
      orderBy: 'client_ts ASC, op_id ASC',
    );
    return rows.map(OutboxOperation.fromMap).toList(growable: false);
  }

  Future<int> outboxCount(String status) async {
    final result = await _db.rawQuery(
      'SELECT COUNT(*) AS count FROM outbox_queue WHERE status = ?',
      [status],
    );
    return integerValue(result.first['count']);
  }

  Future<void> applyPushResults(List<PushResult> results) {
    return _db.transaction((txn) async {
      for (final result in results) {
        final synced = const {
          'APPLIED',
          'DUPLICATE',
          'STALE',
        }.contains(result.status);
        if (!synced && result.status != 'REJECTED') {
          throw StateError(
            'Estado de sincronización desconocido: ${result.status}',
          );
        }
        final status = synced ? 'SYNCED' : 'FAILED';
        final rows = await txn.query(
          'outbox_queue',
          columns: ['entity'],
          where: 'op_id = ?',
          whereArgs: [result.opId],
          limit: 1,
        );
        if (rows.isEmpty) continue;
        await txn.update(
          'outbox_queue',
          {'status': status, 'last_error': result.message},
          where: 'op_id = ?',
          whereArgs: [result.opId],
        );
        if (rows.first['entity'] == 'movement') {
          await txn.update(
            'movements',
            {'local_sync_status': status, 'local_sync_error': result.message},
            where: 'outbox_op_id = ?',
            whereArgs: [result.opId],
          );
        }
      }
    });
  }

  Future<int> lastChangeSeq({DatabaseExecutor? executor}) async {
    final value = await syncState('last_change_seq', executor: executor);
    return int.tryParse(value ?? '') ?? 0;
  }

  Future<String?> syncState(String key, {DatabaseExecutor? executor}) async {
    final rows = await (executor ?? _db).query(
      'sync_state',
      columns: ['value'],
      where: 'key = ?',
      whereArgs: [key],
      limit: 1,
    );
    return rows.isEmpty ? null : rows.first['value']! as String;
  }

  Future<void> setSyncState(
    String key,
    String value, {
    DatabaseExecutor? executor,
  }) async {
    await (executor ?? _db).insert('sync_state', {
      'key': key,
      'value': value,
    }, conflictAlgorithm: ConflictAlgorithm.replace);
  }

  /// Applies one host page and its cursor in the same transaction. Any malformed
  /// change aborts the whole page, including the cursor update.
  Future<void> applyChangePage(ChangePage page) {
    return _db.transaction((txn) async {
      final current = await lastChangeSeq(executor: txn);
      if (page.nextSeq < current) {
        throw StateError(
          'El cursor recibido retrocede de $current a ${page.nextSeq}.',
        );
      }
      for (final change in page.changes) {
        await _applyChange(txn, change);
      }
      await setSyncState(
        'last_change_seq',
        page.nextSeq.toString(),
        executor: txn,
      );
    });
  }

  Future<void> _applyChange(Transaction txn, SyncChange change) async {
    if (change.opType != 'UPSERT' && change.opType != 'DELETE') {
      throw StateError('Tipo de cambio desconocido: ${change.opType}');
    }
    final payload = change.payload;
    final id = payload['id']?.toString() ?? change.entityId;
    if (id != change.entityId) {
      throw StateError('El ID del cambio no coincide con su contenido.');
    }
    final deletedAt = change.opType == 'DELETE'
        ? nullableText(payload['deletedAt']) ?? change.createdAt
        : nullableText(payload['deletedAt']);
    final metadata = <String, Object?>{
      'id': id,
      'created_at': nullableText(payload['createdAt']) ?? change.createdAt,
      'updated_at': nullableText(payload['updatedAt']) ?? change.createdAt,
      'version': integerValue(payload['version'], 1),
      'deleted_at': deletedAt,
      'last_op_id': nullableText(payload['lastOpId']),
    };

    switch (change.entity) {
      case 'period':
        await txn.insert('periods', {
          ...metadata,
          'start_date': _requiredText(payload, 'startDate'),
          'end_date': _requiredText(payload, 'endDate'),
        }, conflictAlgorithm: ConflictAlgorithm.replace);
        break;
      case 'movement':
        final existing = await txn.query(
          'movements',
          where: 'id = ?',
          whereArgs: [id],
          limit: 1,
        );
        final old = existing.isEmpty ? null : existing.first;
        final oldOpId = nullableText(old?['outbox_op_id']);
        var localStatus = 'SYNCED';
        String? localError;
        if (oldOpId != null) {
          final operation = await txn.query(
            'outbox_queue',
            columns: ['status', 'last_error'],
            where: 'op_id = ?',
            whereArgs: [oldOpId],
            limit: 1,
          );
          if (operation.isNotEmpty && operation.first['status'] == 'PENDING') {
            localStatus = 'PENDING';
            localError = nullableText(operation.first['last_error']);
          } else if (operation.isNotEmpty &&
              operation.first['status'] == 'FAILED') {
            localStatus = 'FAILED';
            localError = nullableText(operation.first['last_error']);
          }
        }
        await txn.insert('movements', {
          ...metadata,
          'type': _requiredText(payload, 'type'),
          'date': nullableText(payload['date']),
          'description': _requiredText(payload, 'description'),
          'original_amount': _requiredText(payload, 'originalAmount'),
          'currency': _requiredText(payload, 'currency'),
          'exchange_rate_cop': nullableText(payload['exchangeRateCop']),
          'amount_cop': _requiredText(payload, 'amountCop'),
          'period_id': nullableText(payload['periodId']),
          'fixed_expense_id': nullableText(payload['fixedExpenseId']),
          'category_id': nullableText(payload['categoryId']),
          'local_sync_status': localStatus,
          'local_sync_error': localError,
          'outbox_op_id': oldOpId,
        }, conflictAlgorithm: ConflictAlgorithm.replace);
        break;
      case 'fixedExpense':
        await txn.insert('fixed_expenses', {
          ...metadata,
          'description': _requiredText(payload, 'description'),
          'original_amount': _requiredText(payload, 'originalAmount'),
          'currency': _requiredText(payload, 'currency'),
          'category_id': nullableText(payload['categoryId']),
          'due_day': nullableInt(payload['dueDay']),
          'icon': nullableText(payload['icon']) ?? 'REPEAT',
          'sort_order': nullableInt(payload['sortOrder']) ?? 0,
        }, conflictAlgorithm: ConflictAlgorithm.replace);
        break;
      case 'category':
        await txn.insert('categories', {
          ...metadata,
          'name': _requiredText(payload, 'name'),
          'icon': _requiredText(payload, 'icon'),
        }, conflictAlgorithm: ConflictAlgorithm.replace);
        break;
      case 'debt':
        await txn.insert('debts', {
          ...metadata,
          'description': _requiredText(payload, 'description'),
          'original_amount': _requiredText(payload, 'originalAmount'),
          'currency': _requiredText(payload, 'currency'),
          'exchange_rate_cop': nullableText(payload['exchangeRateCop']),
          'amount_cop': _requiredText(payload, 'amountCop'),
        }, conflictAlgorithm: ConflictAlgorithm.replace);
        break;
      default:
        throw StateError(
          'Entidad de sincronización desconocida: ${change.entity}',
        );
    }
  }

  String _requiredText(Map<String, dynamic> payload, String key) {
    final value = payload[key];
    if (value == null || value.toString().isEmpty) {
      throw StateError('Falta el campo $key en un cambio recibido.');
    }
    return value.toString();
  }
}
