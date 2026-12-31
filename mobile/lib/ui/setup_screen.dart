import 'package:material_ui/material_ui.dart';

import '../models/sync_models.dart';
import '../state/app_controller.dart';
import 'qr_scanner_screen.dart';

final class SetupScreen extends StatefulWidget {
  const SetupScreen({super.key, required this.controller});

  final AppController controller;

  @override
  State<SetupScreen> createState() => _SetupScreenState();
}

class _SetupScreenState extends State<SetupScreen> {
  final _host = TextEditingController();
  final _port = TextEditingController(text: '8080');
  final _token = TextEditingController();
  final _deviceName = TextEditingController(text: 'Ado-Money Android');
  bool _busy = false;
  String? _error;
  String? _hint;
  PairingQrData? _qr;

  @override
  void dispose() {
    _host.dispose();
    _port.dispose();
    _token.dispose();
    _deviceName.dispose();
    super.dispose();
  }

  Future<void> _scan() async {
    final raw = await Navigator.of(
      context,
    ).push<String>(MaterialPageRoute(builder: (_) => const QrScannerScreen()));
    if (raw == null || !mounted) return;
    try {
      final qr = PairingQrData.parse(raw);
      setState(() {
        _qr = qr;
        _port.text = qr.port.toString();
        _token.text = qr.pairingToken;
        _error = null;
        _hint = 'QR leído. Buscando Ado-Money en esta red…';
      });
      await _pairQr(qr);
    } on FormatException catch (error) {
      setState(() => _error = error.message);
    }
  }

  Future<void> _pairQr(PairingQrData qr) async {
    setState(() => _busy = true);
    try {
      await widget.controller.pairUsingQr(qr, _deviceName.text);
    } on HostNotDiscoveredException {
      if (!mounted) return;
      setState(() {
        _hint = 'El QR quedó cargado. No se pudo descubrir el servidor; ingresa su IP y pulsa «Vincular».';
        _error = null;
      });
    } on Object catch (error) {
      if (!mounted) return;
      setState(() {
        _error = _message(error);
        _hint = 'Puedes revisar los datos y usar la vinculación manual.';
      });
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _pairManual() async {
    setState(() {
      _busy = true;
      _error = null;
      _hint = null;
    });
    try {
      await widget.controller.pairManual(
        host: _host.text,
        port: int.tryParse(_port.text.trim()) ?? 0,
        pairingToken: _token.text,
        deviceName: _deviceName.text,
        expectedHostId: _qr?.hostId,
      );
    } on Object catch (error) {
      if (mounted) setState(() => _error = _message(error));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  String _message(Object error) {
    if (error is FormatException) return error.message;
    return error.toString();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Vincular Ado-Money')),
      body: SafeArea(
        child: Center(
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(20),
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 520),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text(
                    'Conecta con tu servidor local',
                    style: Theme.of(context).textTheme.headlineSmall,
                  ),
                  const SizedBox(height: 8),
                  const Text(
                    'El servidor y el teléfono deben estar en la misma red. No se usa ningún servicio en la nube.',
                  ),
                  const SizedBox(height: 20),
                  FilledButton.icon(
                    onPressed: _busy ? null : _scan,
                    icon: const Icon(Icons.qr_code_scanner),
                    label: const Text('Escanear QR de vinculación'),
                  ),
                  const SizedBox(height: 12),
                  const Row(
                    children: [
                      Expanded(child: Divider()),
                      Padding(
                        padding: EdgeInsets.symmetric(horizontal: 12),
                        child: Text('o configura manualmente'),
                      ),
                      Expanded(child: Divider()),
                    ],
                  ),
                  const SizedBox(height: 12),
                  TextField(
                    controller: _host,
                    enabled: !_busy,
                    keyboardType: TextInputType.url,
                    autocorrect: false,
                    decoration: const InputDecoration(
                      labelText: 'IP o nombre del servidor',
                      hintText: '192.168.1.20',
                      border: OutlineInputBorder(),
                    ),
                  ),
                  const SizedBox(height: 12),
                  TextField(
                    controller: _port,
                    enabled: !_busy,
                    keyboardType: TextInputType.number,
                    decoration: const InputDecoration(
                      labelText: 'Puerto',
                      hintText: '8080',
                      border: OutlineInputBorder(),
                    ),
                  ),
                  const SizedBox(height: 12),
                  TextField(
                    controller: _token,
                    enabled: !_busy,
                    autocorrect: false,
                    decoration: const InputDecoration(
                      labelText: 'Token de vinculación',
                      border: OutlineInputBorder(),
                    ),
                  ),
                  const SizedBox(height: 12),
                  TextField(
                    controller: _deviceName,
                    enabled: !_busy,
                    decoration: const InputDecoration(
                      labelText: 'Nombre de este dispositivo',
                      border: OutlineInputBorder(),
                    ),
                  ),
                  if (_hint != null) ...[
                    const SizedBox(height: 16),
                    Text(
                      _hint!,
                      style: TextStyle(
                        color: Theme.of(context).colorScheme.primary,
                      ),
                    ),
                  ],
                  if (_error != null) ...[
                    const SizedBox(height: 16),
                    Text(
                      _error!,
                      style: TextStyle(
                        color: Theme.of(context).colorScheme.error,
                      ),
                    ),
                  ],
                  const SizedBox(height: 20),
                  FilledButton.icon(
                    onPressed: _busy ? null : _pairManual,
                    icon: _busy
                        ? const SizedBox.square(
                            dimension: 18,
                            child: CircularProgressIndicator(strokeWidth: 2),
                          )
                        : const Icon(Icons.link),
                    label: Text(_busy ? 'Vinculando…' : 'Vincular'),
                  ),
                  const SizedBox(height: 12),
                  const Text(
                    'Conexión HTTP solo en tu red local. La IP y el puerto manuales funcionan aunque el descubrimiento mDNS no esté disponible.',
                    textAlign: TextAlign.center,
                    style: TextStyle(fontSize: 12),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}
