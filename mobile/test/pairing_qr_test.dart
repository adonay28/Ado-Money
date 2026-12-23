import 'package:ado_money/models/sync_models.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  test('parses the pairing QR and checks expiration in UTC', () {
    final qr = PairingQrData.parse(
      '{"v":1,"service":"_ado-money._tcp.local.","port":8080,'
      '"pairingToken":"token","expiresAt":"2026-12-23T13:00:00Z","hostId":"host-1"}',
    );

    expect(qr.port, 8080);
    expect(qr.pairingToken, 'token');
    expect(qr.hostId, 'host-1');
    expect(qr.isExpired(DateTime.utc(2026, 12, 23, 12)), isFalse);
    expect(qr.isExpired(DateTime.utc(2026, 12, 23, 14)), isTrue);
  });

  test('rejects a QR for another service', () {
    expect(
      () => PairingQrData.parse(
        '{"v":1,"service":"other","port":8080,"pairingToken":"x",'
        '"expiresAt":"2026-12-23T13:00:00Z"}',
      ),
      throwsFormatException,
    );
  });
}
