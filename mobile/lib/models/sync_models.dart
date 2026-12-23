import 'dart:convert';

final class DeviceCredentials {
  const DeviceCredentials({
    required this.host,
    required this.port,
    required this.deviceId,
    required this.deviceToken,
    required this.hostId,
    this.apiPath = '/api/sync',
  });

  final String host;
  final int port;
  final String deviceId;
  final String deviceToken;
  final String hostId;
  final String apiPath;

  Uri get baseUri => Uri(scheme: 'http', host: host, port: port);
}

final class PairingResult {
  const PairingResult({
    required this.deviceId,
    required this.deviceToken,
    required this.hostId,
    this.apiPath = '/api/sync',
  });

  final String deviceId;
  final String deviceToken;
  final String hostId;
  final String apiPath;
}

final class PairingQrData {
  const PairingQrData({
    required this.port,
    required this.pairingToken,
    required this.expiresAt,
    this.hostId,
    this.service = '_ado-money._tcp.local.',
  });

  final int port;
  final String pairingToken;
  final DateTime expiresAt;
  final String? hostId;
  final String service;

  factory PairingQrData.parse(String raw) {
    final Object? decoded;
    try {
      decoded = _decodeJson(raw);
    } on FormatException {
      throw const FormatException('El QR no contiene JSON válido.');
    }
    if (decoded is! Map<String, dynamic>) {
      throw const FormatException('El QR no tiene el formato de Ado-Money.');
    }
    if (decoded['v'] != 1 || decoded['service'] != '_ado-money._tcp.local.') {
      throw const FormatException('Este QR no pertenece a Ado-Money.');
    }
    final port = decoded['port'];
    final token = decoded['pairingToken'];
    final expiresRaw = decoded['expiresAt'];
    if (port is! int ||
        port < 1 ||
        port > 65535 ||
        token is! String ||
        token.isEmpty ||
        expiresRaw is! String) {
      throw const FormatException('El QR de Ado-Money está incompleto.');
    }
    final expiresAt = DateTime.tryParse(expiresRaw);
    if (expiresAt == null) {
      throw const FormatException(
        'La fecha de vencimiento del QR no es válida.',
      );
    }
    return PairingQrData(
      port: port,
      pairingToken: token,
      expiresAt: expiresAt.toUtc(),
      hostId: decoded['hostId']?.toString(),
    );
  }

  bool isExpired(DateTime now) => !expiresAt.isAfter(now.toUtc());
}

Object? _decodeJson(String raw) {
  // Isolated to keep all pairing format errors in PairingQrData.parse.
  return const JsonDecoder().convert(raw);
}

final class PushResult {
  const PushResult({
    required this.opId,
    required this.status,
    this.changeSeq,
    this.message,
  });

  final String opId;
  final String status;
  final int? changeSeq;
  final String? message;
}

final class SyncChange {
  const SyncChange({
    required this.seq,
    required this.entity,
    required this.entityId,
    required this.opType,
    required this.payload,
    required this.createdAt,
    this.originDeviceId,
  });

  final int seq;
  final String entity;
  final String entityId;
  final String opType;
  final Map<String, dynamic> payload;
  final String createdAt;
  final String? originDeviceId;
}

final class ChangePage {
  const ChangePage({
    required this.changes,
    required this.nextSeq,
    required this.hasMore,
  });

  final List<SyncChange> changes;
  final int nextSeq;
  final bool hasMore;
}

final class SyncSummary {
  const SyncSummary({
    required this.appliedOperations,
    required this.rejectedOperations,
    required this.receivedChanges,
    required this.lastChangeSeq,
  });

  final int appliedOperations;
  final int rejectedOperations;
  final int receivedChanges;
  final int lastChangeSeq;
}
