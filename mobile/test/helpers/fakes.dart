import 'package:ado_money/data/credentials_store.dart';
import 'package:ado_money/models/entities.dart';
import 'package:ado_money/models/sync_models.dart';
import 'package:ado_money/services/sync_api.dart';

final class MemoryCredentialsStore implements CredentialsStore {
  DeviceCredentials? value;

  @override
  Future<DeviceCredentials?> read() async => value;

  @override
  Future<void> save(DeviceCredentials credentials) async => value = credentials;

  @override
  Future<void> clear() async => value = null;
}

final class HeartbeatCall {
  const HeartbeatCall(this.lastPulledSeq, this.pendingOutbox, this.appVersion);

  final int lastPulledSeq;
  final int pendingOutbox;
  final String appVersion;
}

final class FakeSyncApi implements SyncApi {
  final pushedOperationIds = <List<String>>[];
  final changeRequests = <int>[];
  final heartbeats = <HeartbeatCall>[];
  final pages = <ChangePage>[];
  Future<List<PushResult>> Function(List<OutboxOperation> operations)? onPush;
  Object? changeError;

  @override
  Future<PairingResult> pair({
    required Uri baseUri,
    required String pairingToken,
    required String deviceName,
    required String appVersion,
  }) async => const PairingResult(
    deviceId: 'device-1',
    deviceToken: 'secret',
    hostId: 'host-1',
  );

  @override
  Future<List<PushResult>> push({
    required DeviceCredentials credentials,
    required List<OutboxOperation> operations,
  }) async {
    pushedOperationIds.add(operations.map((op) => op.opId).toList());
    final callback = onPush;
    if (callback != null) return callback(operations);
    return operations
        .map((op) => PushResult(opId: op.opId, status: 'APPLIED'))
        .toList();
  }

  @override
  Future<ChangePage> changes({
    required DeviceCredentials credentials,
    required int since,
    required int limit,
  }) async {
    changeRequests.add(since);
    final error = changeError;
    if (error != null) throw error;
    if (pages.isEmpty) {
      return ChangePage(changes: const [], nextSeq: since, hasMore: false);
    }
    return pages.removeAt(0);
  }

  @override
  Future<void> heartbeat({
    required DeviceCredentials credentials,
    required int lastPulledSeq,
    required int pendingOutbox,
    required String appVersion,
  }) async {
    heartbeats.add(HeartbeatCall(lastPulledSeq, pendingOutbox, appVersion));
  }
}
