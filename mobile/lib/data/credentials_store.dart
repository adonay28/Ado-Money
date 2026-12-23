import 'package:flutter_secure_storage/flutter_secure_storage.dart';

import '../models/sync_models.dart';

abstract interface class CredentialsStore {
  Future<DeviceCredentials?> read();
  Future<void> save(DeviceCredentials credentials);
  Future<void> clear();
}

final class SecureCredentialsStore implements CredentialsStore {
  SecureCredentialsStore({FlutterSecureStorage? storage})
    : _storage = storage ?? const FlutterSecureStorage();

  static const _host = 'host';
  static const _port = 'port';
  static const _deviceId = 'deviceId';
  static const _deviceToken = 'deviceToken';
  static const _hostId = 'hostId';
  static const _apiPath = 'apiPath';

  final FlutterSecureStorage _storage;

  @override
  Future<DeviceCredentials?> read() async {
    final values = await _storage.readAll();
    final host = values[_host];
    final port = int.tryParse(values[_port] ?? '');
    final deviceId = values[_deviceId];
    final token = values[_deviceToken];
    final hostId = values[_hostId];
    if (host == null ||
        port == null ||
        deviceId == null ||
        token == null ||
        hostId == null) {
      return null;
    }
    return DeviceCredentials(
      host: host,
      port: port,
      deviceId: deviceId,
      deviceToken: token,
      hostId: hostId,
      apiPath: values[_apiPath] ?? '/api/sync',
    );
  }

  @override
  Future<void> save(DeviceCredentials credentials) async {
    await _storage.write(key: _host, value: credentials.host);
    await _storage.write(key: _port, value: credentials.port.toString());
    await _storage.write(key: _deviceId, value: credentials.deviceId);
    await _storage.write(key: _deviceToken, value: credentials.deviceToken);
    await _storage.write(key: _hostId, value: credentials.hostId);
    await _storage.write(key: _apiPath, value: credentials.apiPath);
  }

  @override
  Future<void> clear() => _storage.deleteAll();
}
