import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:http/http.dart' as http;

import '../models/entities.dart';
import '../models/sync_models.dart';

abstract interface class SyncApi {
  Future<PairingResult> pair({
    required Uri baseUri,
    required String pairingToken,
    required String deviceName,
    required String appVersion,
  });

  Future<List<PushResult>> push({
    required DeviceCredentials credentials,
    required List<OutboxOperation> operations,
  });

  Future<ChangePage> changes({
    required DeviceCredentials credentials,
    required int since,
    required int limit,
  });

  Future<void> heartbeat({
    required DeviceCredentials credentials,
    required int lastPulledSeq,
    required int pendingOutbox,
    required String appVersion,
  });
}

final class SyncApiException implements Exception {
  const SyncApiException(this.message, [this.statusCode]);

  final String message;
  final int? statusCode;

  @override
  String toString() => message;
}

final class HttpSyncApi implements SyncApi {
  HttpSyncApi({http.Client? client, this.timeout = const Duration(seconds: 15)})
    : _client = client ?? http.Client();

  final http.Client _client;
  final Duration timeout;

  @override
  Future<PairingResult> pair({
    required Uri baseUri,
    required String pairingToken,
    required String deviceName,
    required String appVersion,
  }) async {
    final json = await _requestJson(
      () => _client.post(
        _uri(baseUri, '/api/sync', '/pair'),
        headers: const {'Content-Type': 'application/json'},
        body: jsonEncode({
          'pairingToken': pairingToken,
          'deviceName': deviceName,
          'appVersion': appVersion,
        }),
      ),
    );
    return PairingResult(
      deviceId: _requiredString(json, 'deviceId'),
      deviceToken: _requiredString(json, 'deviceToken'),
      hostId: _requiredString(json, 'hostId'),
      apiPath: json['apiPath']?.toString() ?? '/api/sync',
    );
  }

  @override
  Future<List<PushResult>> push({
    required DeviceCredentials credentials,
    required List<OutboxOperation> operations,
  }) async {
    final json = await _requestJson(
      () => _client.post(
        _uri(credentials.baseUri, credentials.apiPath, '/push'),
        headers: _authorizedHeaders(credentials),
        body: jsonEncode({
          'deviceId': credentials.deviceId,
          'operations': operations.map((op) => op.toSyncJson()).toList(),
        }),
      ),
    );
    final results = json['results'];
    if (results is! List) {
      throw const SyncApiException(
        'La respuesta de envío no contiene resultados.',
      );
    }
    return results
        .map((raw) {
          final map = _asMap(raw);
          return PushResult(
            opId: _requiredString(map, 'opId'),
            status: _requiredString(map, 'status'),
            changeSeq: map['changeSeq'] == null
                ? null
                : int.tryParse(map['changeSeq'].toString()),
            message: map['message']?.toString(),
          );
        })
        .toList(growable: false);
  }

  @override
  Future<ChangePage> changes({
    required DeviceCredentials credentials,
    required int since,
    required int limit,
  }) async {
    final json = await _requestJson(
      () => _client.get(
        _uri(credentials.baseUri, credentials.apiPath, '/changes').replace(
          queryParameters: {
            'since': since.toString(),
            'limit': limit.toString(),
            'deviceId': credentials.deviceId,
          },
        ),
        headers: _authorizedHeaders(credentials),
      ),
    );
    final rawChanges = json['changes'];
    final nextSeq = int.tryParse(json['nextSeq']?.toString() ?? '');
    if (rawChanges is! List || nextSeq == null || json['hasMore'] is! bool) {
      throw const SyncApiException('La respuesta de cambios está incompleta.');
    }
    final changes = rawChanges
        .map((raw) {
          final map = _asMap(raw);
          final seq = int.tryParse(map['seq']?.toString() ?? '');
          final payload = map['payload'];
          if (seq == null || payload is! Map) {
            throw const SyncApiException('Un cambio recibido no es válido.');
          }
          return SyncChange(
            seq: seq,
            entity: _requiredString(map, 'entity'),
            entityId: _requiredString(map, 'entityId'),
            opType: _requiredString(map, 'opType'),
            payload: Map<String, dynamic>.from(payload),
            originDeviceId: map['originDeviceId']?.toString(),
            createdAt: _requiredString(map, 'createdAt'),
          );
        })
        .toList(growable: false);
    return ChangePage(
      changes: changes,
      nextSeq: nextSeq,
      hasMore: json['hasMore']! as bool,
    );
  }

  @override
  Future<void> heartbeat({
    required DeviceCredentials credentials,
    required int lastPulledSeq,
    required int pendingOutbox,
    required String appVersion,
  }) async {
    await _requestJson(
      () => _client.post(
        _uri(credentials.baseUri, credentials.apiPath, '/heartbeat'),
        headers: _authorizedHeaders(credentials),
        body: jsonEncode({
          'deviceId': credentials.deviceId,
          'lastPulledSeq': lastPulledSeq,
          'pendingOutbox': pendingOutbox,
          'appVersion': appVersion,
        }),
      ),
      allowEmpty: true,
    );
  }

  Map<String, String> _authorizedHeaders(DeviceCredentials credentials) => {
    'Content-Type': 'application/json',
    'Authorization': 'Bearer ${credentials.deviceToken}',
  };

  Uri _uri(Uri baseUri, String apiPath, String endpoint) {
    final cleanPath = apiPath.startsWith('/') ? apiPath : '/$apiPath';
    final prefix = cleanPath.endsWith('/')
        ? cleanPath.substring(0, cleanPath.length - 1)
        : cleanPath;
    return baseUri.replace(path: '$prefix$endpoint', queryParameters: null);
  }

  Future<Map<String, dynamic>> _requestJson(
    Future<http.Response> Function() request, {
    bool allowEmpty = false,
  }) async {
    final http.Response response;
    try {
      response = await request().timeout(timeout);
    } on TimeoutException {
      throw const SyncApiException('El servidor tardó demasiado en responder.');
    } on SocketException catch (error) {
      throw SyncApiException(
        'No hay conexión con el servidor: ${error.message}',
      );
    } on http.ClientException catch (error) {
      throw SyncApiException(
        'No hay conexión con el servidor: ${error.message}',
      );
    }
    if (response.statusCode < 200 || response.statusCode >= 300) {
      var message = 'El servidor respondió con HTTP ${response.statusCode}.';
      try {
        final body = jsonDecode(response.body);
        if (body is Map && (body['message'] != null || body['error'] != null)) {
          message = (body['message'] ?? body['error']).toString();
        }
      } on FormatException {
        // Keep the useful HTTP status when the host returned no JSON error.
      }
      throw SyncApiException(message, response.statusCode);
    }
    if (response.body.isEmpty) {
      if (allowEmpty) return const {};
      throw const SyncApiException('El servidor devolvió una respuesta vacía.');
    }
    final Object? decoded;
    try {
      decoded = jsonDecode(response.body);
    } on FormatException {
      throw const SyncApiException('El servidor devolvió JSON no válido.');
    }
    return _asMap(decoded);
  }

  Map<String, dynamic> _asMap(Object? raw) {
    if (raw is! Map) {
      throw const SyncApiException('El servidor devolvió un objeto no válido.');
    }
    return Map<String, dynamic>.from(raw);
  }

  String _requiredString(Map<String, dynamic> json, String key) {
    final value = json[key]?.toString();
    if (value == null || value.isEmpty) {
      throw SyncApiException('Falta $key en la respuesta del servidor.');
    }
    return value;
  }
}
