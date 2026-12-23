import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/widgets.dart';
import 'package:uuid/uuid.dart';

import '../data/app_database.dart';
import '../data/credentials_store.dart';
import '../data/local_repository.dart';
import '../models/entities.dart';
import '../models/sync_models.dart';
import '../services/discovery_service.dart';
import '../services/sync_api.dart';
import '../services/sync_service.dart';

final class HostNotDiscoveredException implements Exception {
  const HostNotDiscoveredException();

  @override
  String toString() =>
      'No se encontró el servidor en la red. Ingresa su IP y puerto manualmente.';
}

final class AppController extends ChangeNotifier {
  AppController({
    required AppDatabase database,
    required this.credentialsStore,
    required SyncApi syncApi,
    HostDiscovery? discovery,
    Uuid? uuid,
    DateTime Function()? clock,
    String appVersion = '1.0.0+1',
  }) : _database = database,
       _syncApi = syncApi,
       _discovery = discovery ?? const MdnsDiscovery(),
       _clock = clock ?? (() => DateTime.now().toUtc()),
       _appVersion = appVersion {
    _repository = LocalRepository(database: database, uuid: uuid, clock: clock);
    _syncService = SyncService(
      database: database,
      api: syncApi,
      appVersion: appVersion,
    );
  }

  final AppDatabase _database;
  final CredentialsStore credentialsStore;
  final SyncApi _syncApi;
  final HostDiscovery _discovery;
  final DateTime Function() _clock;
  final String _appVersion;
  late final LocalRepository _repository;
  late final SyncService _syncService;

  DeviceCredentials? credentials;
  List<Period> periods = const [];
  List<Movement> movements = const [];
  List<FixedExpense> fixedExpenses = const [];
  List<Debt> debts = const [];
  String? selectedPeriodId;
  int pendingCount = 0;
  int failedCount = 0;
  int lastChangeSeq = 0;
  DateTime? lastSyncAt;
  SyncSummary? lastSummary;
  String? lastError;
  bool initialized = false;
  bool isSyncing = false;
  bool _active = true;
  bool _disposed = false;
  Future<bool>? _syncFuture;
  Timer? _heartbeatTimer;

  Period? get selectedPeriod {
    for (final period in periods) {
      if (period.id == selectedPeriodId) return period;
    }
    return null;
  }

  Future<void> initialize() async {
    credentials = await credentialsStore.read();
    await _reload(notify: false);
    initialized = true;
    _notify();
    _heartbeatTimer = Timer.periodic(const Duration(seconds: 30), (_) {
      if (_active) unawaited(_heartbeatSilently());
    });
    if (credentials != null) await syncNow();
  }

  Future<void> _reload({bool notify = true}) async {
    final loadedPeriods = await _database.periods();
    periods = loadedPeriods;
    final selectionExists = loadedPeriods.any(
      (period) => period.id == selectedPeriodId,
    );
    if (!selectionExists) {
      selectedPeriodId = _closestPeriod(loadedPeriods)?.id;
    }
    final periodId = selectedPeriodId;
    movements = periodId == null
        ? const []
        : await _database.movementsForPeriod(periodId);
    fixedExpenses = await _database.fixedExpenses();
    debts = await _database.debts();
    pendingCount = await _database.outboxCount('PENDING');
    failedCount = await _database.outboxCount('FAILED');
    lastChangeSeq = await _database.lastChangeSeq();
    final syncedAt = await _database.syncState('last_sync_at');
    lastSyncAt = syncedAt == null ? null : DateTime.tryParse(syncedAt);
    if (notify) _notify();
  }

  Period? _closestPeriod(List<Period> values) {
    if (values.isEmpty) return null;
    final today = _clock().toUtc();
    Period? closest;
    var closestDays = 1 << 30;
    for (final period in values) {
      final start = DateTime.tryParse(period.startDate);
      final end = DateTime.tryParse(period.endDate);
      if (start == null || end == null) continue;
      final distance = today.isBefore(start)
          ? start.difference(today).inDays
          : today.isAfter(end)
          ? today.difference(end).inDays
          : 0;
      if (distance < closestDays) {
        closest = period;
        closestDays = distance;
      }
    }
    return closest ?? values.last;
  }

  Future<void> selectPeriod(String periodId) async {
    if (selectedPeriodId == periodId) return;
    selectedPeriodId = periodId;
    movements = await _database.movementsForPeriod(periodId);
    _notify();
  }

  Future<Movement> addExpense({
    required String description,
    required String amount,
    required String currency,
    required String periodId,
    String? exchangeRate,
    String? date,
  }) async {
    final movement = await _repository.addExpense(
      description: description,
      amount: amount,
      currency: currency,
      periodId: periodId,
      exchangeRate: exchangeRate,
      date: date,
    );
    selectedPeriodId = periodId;
    await _reload();
    return movement;
  }

  Future<void> pairManual({
    required String host,
    required int port,
    required String pairingToken,
    required String deviceName,
    String? expectedHostId,
  }) async {
    final cleanHost = host.trim();
    if (cleanHost.isEmpty ||
        cleanHost.contains('://') ||
        cleanHost.contains('/')) {
      throw const FormatException(
        'Ingresa solo la IP o el nombre del servidor.',
      );
    }
    if (port < 1 || port > 65535) {
      throw const FormatException('El puerto debe estar entre 1 y 65535.');
    }
    if (pairingToken.trim().isEmpty) {
      throw const FormatException('El token de vinculación es obligatorio.');
    }
    await _pair(
      baseUri: Uri(scheme: 'http', host: cleanHost, port: port),
      pairingToken: pairingToken.trim(),
      deviceName: deviceName.trim().isEmpty
          ? 'Ado-Money Android'
          : deviceName.trim(),
      expectedHostId: expectedHostId,
    );
  }

  Future<void> pairUsingQr(PairingQrData qr, String deviceName) async {
    if (qr.isExpired(_clock())) {
      throw const FormatException(
        'El QR venció. Genera uno nuevo en el servidor.',
      );
    }
    final host = await _discovery.discover(
      service: qr.service,
      preferredPort: qr.port,
      timeout: const Duration(seconds: 5),
    );
    if (host == null) throw const HostNotDiscoveredException();
    await _pair(
      baseUri: Uri(scheme: 'http', host: host.host, port: host.port),
      pairingToken: qr.pairingToken,
      deviceName: deviceName.trim().isEmpty
          ? 'Ado-Money Android'
          : deviceName.trim(),
      expectedHostId: qr.hostId,
    );
  }

  Future<void> _pair({
    required Uri baseUri,
    required String pairingToken,
    required String deviceName,
    String? expectedHostId,
  }) async {
    final result = await _syncApi.pair(
      baseUri: baseUri,
      pairingToken: pairingToken,
      deviceName: deviceName,
      appVersion: _appVersion,
    );
    if (expectedHostId != null && expectedHostId != result.hostId) {
      throw const SyncApiException(
        'El servidor no coincide con el hostId del QR.',
      );
    }
    final paired = DeviceCredentials(
      host: baseUri.host,
      port: baseUri.port,
      deviceId: result.deviceId,
      deviceToken: result.deviceToken,
      hostId: result.hostId,
      apiPath: result.apiPath,
    );
    await credentialsStore.save(paired);
    credentials = paired;
    lastError = null;
    _notify();
    await syncNow();
  }

  Future<bool> syncNow() {
    final current = _syncFuture;
    if (current != null) return current;
    late final Future<bool> future;
    future = _performSync().whenComplete(() {
      if (identical(_syncFuture, future)) _syncFuture = null;
    });
    _syncFuture = future;
    return future;
  }

  Future<bool> _performSync() async {
    final paired = credentials;
    if (paired == null) return false;
    isSyncing = true;
    lastError = null;
    _notify();
    try {
      final summary = await _syncService.synchronize(paired);
      lastSummary = summary;
      final now = _clock().toUtc();
      await _database.setSyncState('last_sync_at', now.toIso8601String());
      await _reload(notify: false);
      if (summary.rejectedOperations > 0) {
        final rejected = summary.rejectedOperations;
        lastError = rejected == 1
            ? '1 operación fue rechazada. Revisa el detalle en Movimientos.'
            : '$rejected operaciones fueron rechazadas. Revisa el detalle en Movimientos.';
      }
      return summary.rejectedOperations == 0;
    } on Object catch (error) {
      lastError = error is SyncApiException || error is FormatException
          ? error.toString()
          : 'No se pudo completar la sincronización. Los cambios locales siguen guardados. $error';
      await _reload(notify: false);
      return false;
    } finally {
      isSyncing = false;
      _notify();
    }
  }

  void setActive(bool active) {
    _active = active;
    if (active) unawaited(_heartbeatSilently());
  }

  Future<void> _heartbeatSilently() async {
    final paired = credentials;
    if (paired == null || isSyncing || _disposed) return;
    try {
      await _syncService.sendHeartbeat(paired);
    } on Object {
      // Connectivity errors do not alter pending operations or the pull cursor.
    }
  }

  Future<void> unpair() async {
    await credentialsStore.clear();
    credentials = null;
    lastSummary = null;
    lastError = null;
    _notify();
  }

  void _notify() {
    if (!_disposed) notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    _heartbeatTimer?.cancel();
    unawaited(_database.close());
    super.dispose();
  }
}
