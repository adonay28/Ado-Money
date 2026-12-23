import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:sqflite_common_ffi/sqflite_ffi.dart';

import 'package:ado_money/data/app_database.dart';
import 'package:ado_money/data/local_repository.dart';
import 'package:ado_money/models/sync_models.dart';
import 'package:ado_money/services/sync_api.dart';
import 'package:ado_money/services/sync_service.dart';

const _runHostIntegration = bool.fromEnvironment('ADO_MONEY_HOST_INTEGRATION');
const _host = String.fromEnvironment(
  'ADO_MONEY_TEST_HOST',
  defaultValue: 'http://localhost:18080',
);

void main() {
  test(
    'Dart sync engine works against the real Spring Boot host',
    () async {
      sqfliteFfiInit();
      final baseUri = Uri.parse(_host);
      final client = http.Client();
      final api = HttpSyncApi(client: client);
      final database = await AppDatabase(
        factory: databaseFactoryFfi,
        databasePath: inMemoryDatabasePath,
      ).open();

      try {
        final session = await _postJson(
          client,
          baseUri,
          '/api/sync/pairing-sessions',
          const {},
        );
        final pairing = await api.pair(
          baseUri: baseUri,
          pairingToken: session['pairingToken']! as String,
          deviceName: 'Dart host integration',
          appVersion: '1.0.0+1',
        );
        final credentials = DeviceCredentials(
          host: baseUri.host,
          port: baseUri.port,
          deviceId: pairing.deviceId,
          deviceToken: pairing.deviceToken,
          hostId: pairing.hostId,
          apiPath: pairing.apiPath,
        );
        final uniqueDays =
            10000 + DateTime.now().millisecondsSinceEpoch.remainder(10000);
        final startDate = DateTime.now().toUtc().add(
          Duration(days: uniqueDays),
        );
        final period = await _postJson(client, baseUri, '/api/periods', {
          'startDate': startDate.toIso8601String().substring(0, 10),
        });
        final periodId = period['id']! as String;
        final sync = SyncService(database: database, api: api);

        final initial = await sync.synchronize(credentials);
        expect(initial.receivedChanges, greaterThanOrEqualTo(1));
        expect(
          (await database.periods()).map((period) => period.id),
          contains(periodId),
        );

        final repository = LocalRepository(database: database);
        final local = await repository.addExpense(
          description: 'Gasto Dart contra host real',
          amount: '25.50',
          currency: 'USD',
          exchangeRate: '3900',
          periodId: periodId,
        );
        expect(local.localSyncStatus, 'PENDING');
        expect(local.amountCop, '99450.00');

        final uploaded = await sync.synchronize(credentials);
        expect(uploaded.appliedOperations, 1);
        expect(uploaded.rejectedOperations, 0);
        expect(
          (await database.movementById(local.id))!.localSyncStatus,
          'SYNCED',
        );

        final hostMovements =
            await _getJson(client, baseUri, '/api/movements') as List<dynamic>;
        final matches = hostMovements.whereType<Map<String, dynamic>>().where(
          (movement) => movement['id'] == local.id,
        );
        expect(matches, hasLength(1));
        expect(matches.single['amountCop'], 99450.0);

        final status = await _getJson(
          client,
          baseUri,
          '/api/sync/status',
        ) as Map<String, dynamic>;
        final devices = status['devices']! as List<dynamic>;
        final device = devices.whereType<Map<String, dynamic>>().singleWhere(
          (item) => item['deviceId'] == credentials.deviceId,
        );
        expect(device['connected'], isTrue);
        expect(device['lastPulledSeq'], uploaded.lastChangeSeq);
      } finally {
        await database.close();
        client.close();
      }
    },
    skip: !_runHostIntegration,
    timeout: const Timeout(Duration(minutes: 2)),
  );
}

Future<Map<String, dynamic>> _postJson(
  http.Client client,
  Uri baseUri,
  String path,
  Map<String, dynamic> body,
) async {
  final response = await client.post(
    baseUri.replace(path: path),
    headers: const {'Content-Type': 'application/json'},
    body: jsonEncode(body),
  );
  expect(response.statusCode, lessThan(300), reason: response.body);
  return Map<String, dynamic>.from(jsonDecode(response.body) as Map);
}

Future<Object?> _getJson(http.Client client, Uri baseUri, String path) async {
  final response = await client.get(baseUri.replace(path: path));
  expect(response.statusCode, 200, reason: response.body);
  return jsonDecode(response.body);
}
