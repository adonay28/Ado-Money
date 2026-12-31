import 'dart:convert';

import 'package:ado_money/models/entities.dart';
import 'package:ado_money/services/sync_api.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

import 'helpers/fixtures.dart';

void main() {
  test(
    'HTTP API uses the LAN contract, bearer token and decimal strings',
    () async {
      final requests = <http.Request>[];
      final client = MockClient((request) async {
        requests.add(request);
        switch (request.url.path) {
          case '/api/sync/pair':
            expect(jsonDecode(request.body), {
              'pairingToken': 'pair-token',
              'deviceName': 'Teléfono',
              'appVersion': '1.0.0+1',
            });
            return http.Response(
              jsonEncode({
                'deviceId': 'device-1',
                'deviceToken': 'secret',
                'hostId': 'host-1',
                'apiPath': '/api/sync',
              }),
              200,
            );
          case '/api/sync/push':
            expect(request.headers['Authorization'], 'Bearer secret');
            final body = jsonDecode(request.body) as Map<String, dynamic>;
            expect(body['deviceId'], 'device-1');
            final operation = body['operations'].single;
            expect(operation['opId'], 'op-1');
            expect(operation['clientTs'], '2026-12-23T12:00:00.000Z');
            expect(operation['payload']['originalAmount'], '25.50');
            expect(operation['payload']['originalAmount'], isA<String>());
            expect(operation['payload']['exchangeRateCop'], '3900');
            expect(operation['payload'].containsKey('amountCop'), isFalse);
            return http.Response(
              jsonEncode({
                'results': [
                  {'opId': 'op-1', 'status': 'APPLIED', 'changeSeq': 8},
                ],
              }),
              200,
            );
          case '/api/sync/changes':
            expect(request.headers['Authorization'], 'Bearer secret');
            expect(request.url.queryParameters, {
              'since': '0',
              'limit': '200',
              'deviceId': 'device-1',
            });
            return http.Response(
              jsonEncode({
                'changes': [
                  {
                    'seq': 1,
                    'entity': 'period',
                    'entityId': 'period-1',
                    'opType': 'UPSERT',
                    'payload': {
                      ...metadata('period-1'),
                      'startDate': '2026-12-25',
                      'endDate': '2027-01-07',
                    },
                    'createdAt': '2026-12-23T12:00:00.000Z',
                  },
                ],
                'nextSeq': 1,
                'hasMore': false,
              }),
              200,
            );
          case '/api/sync/heartbeat':
            expect(request.headers['Authorization'], 'Bearer secret');
            expect(jsonDecode(request.body), {
              'deviceId': 'device-1',
              'lastPulledSeq': 1,
              'pendingOutbox': 2,
              'appVersion': '1.0.0+1',
            });
            return http.Response('', 204);
          default:
            return http.Response('not found', 404);
        }
      });
      final api = HttpSyncApi(client: client);
      final base = Uri.parse('http://192.168.1.20:8080');

      final paired = await api.pair(
        baseUri: base,
        pairingToken: 'pair-token',
        deviceName: 'Teléfono',
        appVersion: '1.0.0+1',
      );
      expect(paired.deviceToken, 'secret');

      const operation = OutboxOperation(
        opId: 'op-1',
        entity: 'movement',
        opType: 'create',
        payload: {
          'id': 'movement-1',
          'type': 'EXPENSE',
          'description': 'Almuerzo',
          'originalAmount': '25.50',
          'currency': 'USD',
          'exchangeRateCop': '3900',
          'periodId': 'period-1',
        },
        clientTs: '2026-12-23T12:00:00.000Z',
        status: 'PENDING',
      );
      final pushed = await api.push(
        credentials: testCredentials,
        operations: const [operation],
      );
      expect(pushed.single.changeSeq, 8);

      final page = await api.changes(
        credentials: testCredentials,
        since: 0,
        limit: 200,
      );
      expect(page.nextSeq, 1);
      expect(page.changes.single.payload['startDate'], '2026-12-25');

      await api.heartbeat(
        credentials: testCredentials,
        lastPulledSeq: 1,
        pendingOutbox: 2,
        appVersion: '1.0.0+1',
      );
      expect(requests, hasLength(4));
      expect(requests.every((request) => request.url.scheme == 'http'), isTrue);
    },
  );
}
