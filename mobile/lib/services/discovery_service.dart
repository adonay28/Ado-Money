import 'dart:async';

import 'package:multicast_dns/multicast_dns.dart';

final class DiscoveredHost {
  const DiscoveredHost({required this.host, required this.port});

  final String host;
  final int port;
}

abstract interface class HostDiscovery {
  Future<DiscoveredHost?> discover({
    required String service,
    required int preferredPort,
    Duration timeout,
  });
}

/// Best-effort mDNS discovery. Pairing never depends on this class because the
/// setup screen always exposes the manual host/IP and port fields as fallback.
final class MdnsDiscovery implements HostDiscovery {
  const MdnsDiscovery();

  @override
  Future<DiscoveredHost?> discover({
    required String service,
    required int preferredPort,
    Duration timeout = const Duration(seconds: 5),
  }) async {
    final client = MDnsClient();
    try {
      await client.start();
      return await _lookup(
        client,
        service,
        preferredPort,
      ).timeout(timeout, onTimeout: () => null);
    } on Object {
      return null;
    } finally {
      client.stop();
    }
  }

  Future<DiscoveredHost?> _lookup(
    MDnsClient client,
    String service,
    int preferredPort,
  ) async {
    await for (final ptr in client.lookup<PtrResourceRecord>(
      ResourceRecordQuery.serverPointer(service),
    )) {
      await for (final srv in client.lookup<SrvResourceRecord>(
        ResourceRecordQuery.service(ptr.domainName),
      )) {
        await for (final address in client.lookup<IPAddressResourceRecord>(
          ResourceRecordQuery.addressIPv4(srv.target),
        )) {
          return DiscoveredHost(
            host: address.address.address,
            port: preferredPort,
          );
        }
      }
    }
    return null;
  }
}
