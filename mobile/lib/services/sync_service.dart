import '../data/app_database.dart';
import '../models/sync_models.dart';
import 'sync_api.dart';

final class SyncService {
  SyncService({
    required this.database,
    required this.api,
    this.appVersion = '1.0.0+1',
  });

  final AppDatabase database;
  final SyncApi api;
  final String appVersion;

  Future<SyncSummary> synchronize(DeviceCredentials credentials) async {
    var applied = 0;
    var rejected = 0;

    // Push first. A lost response leaves rows pending; the next attempt sends
    // the exact same opId so the host can answer DUPLICATE instead of duplicating.
    while (true) {
      final pending = await database.pendingOperations();
      if (pending.isEmpty) break;
      final results = await api.push(
        credentials: credentials,
        operations: pending,
      );
      await database.applyPushResults(results);
      applied += results
          .where(
            (result) =>
                const {'APPLIED', 'DUPLICATE', 'STALE'}.contains(result.status),
          )
          .length;
      rejected += results.where((result) => result.status == 'REJECTED').length;

      final remaining = await database.pendingOperations();
      if (remaining.isEmpty) break;
      final attempted = pending.map((op) => op.opId).toSet();
      final madeProgress =
          remaining.any((op) => !attempted.contains(op.opId)) ||
          remaining.length < pending.length;
      final allAttemptedRemain = remaining.every(
        (op) => attempted.contains(op.opId),
      );
      if (!madeProgress && allAttemptedRemain) {
        throw const SyncApiException(
          'El servidor no confirmó todas las operaciones; se reintentarán después.',
        );
      }
    }

    var received = 0;
    var since = await database.lastChangeSeq();
    while (true) {
      final page = await api.changes(
        credentials: credentials,
        since: since,
        limit: 200,
      );
      if (page.nextSeq < since) {
        throw const SyncApiException(
          'El servidor devolvió un cursor anterior.',
        );
      }
      if (page.hasMore && page.nextSeq == since) {
        throw const SyncApiException('La paginación del servidor no avanza.');
      }
      await database.applyChangePage(page);
      received += page.changes.length;
      since = page.nextSeq;
      if (!page.hasMore) break;
    }

    // Heartbeat is part of a successful foreground sync. Its failure does not
    // undo acknowledged rows or pages already committed atomically.
    try {
      await sendHeartbeat(credentials);
    } on Object {
      // The next active heartbeat or manual sync will try again.
    }

    return SyncSummary(
      appliedOperations: applied,
      rejectedOperations: rejected,
      receivedChanges: received,
      lastChangeSeq: since,
    );
  }

  Future<void> sendHeartbeat(DeviceCredentials credentials) async {
    final seq = await database.lastChangeSeq();
    final pending = await database.outboxCount('PENDING');
    await api.heartbeat(
      credentials: credentials,
      lastPulledSeq: seq,
      pendingOutbox: pending,
      appVersion: appVersion,
    );
  }
}
