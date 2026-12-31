import 'package:material_ui/material_ui.dart';

import '../state/app_controller.dart';
import 'date_format.dart';

final class SyncStatusCard extends StatelessWidget {
  const SyncStatusCard({super.key, required this.controller});

  final AppController controller;

  @override
  Widget build(BuildContext context) {
    final credentials = controller.credentials;
    final pending = controller.pendingCount;
    final failed = controller.failedCount;
    final hasError = failed > 0 || controller.lastError != null;
    final color = hasError
        ? Theme.of(context).colorScheme.error
        : pending > 0
        ? Colors.orange.shade800
        : Theme.of(context).colorScheme.primary;
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Icon(
                  controller.isSyncing
                      ? Icons.sync
                      : hasError
                      ? Icons.error_outline
                      : pending > 0
                      ? Icons.cloud_off
                      : Icons.check_circle_outline,
                  color: color,
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: Text(
                    controller.isSyncing
                        ? 'Sincronizando…'
                        : controller.lastError != null
                        ? 'Sincronización pendiente; tus datos locales están a salvo'
                        : failed > 0
                        ? 'Hay operaciones con error'
                        : pending > 0
                        ? 'Datos guardados localmente'
                        : controller.lastSyncAt == null
                        ? 'Datos locales; aún sin sincronizar'
                        : 'Datos sincronizados',
                    style: const TextStyle(fontWeight: FontWeight.w600),
                  ),
                ),
              ],
            ),
            const SizedBox(height: 8),
            Text(
              'Pendientes: $pending · Con error: $failed · Cursor: ${controller.lastChangeSeq}',
            ),
            if (controller.lastSyncAt != null)
              Text(
                'Última sincronización: ${formatDateTime(controller.lastSyncAt!)}',
              ),
            if (credentials != null)
              Text(
                'Servidor: ${credentials.host}:${credentials.port}',
                overflow: TextOverflow.ellipsis,
              ),
            if (controller.lastError != null) ...[
              const SizedBox(height: 8),
              Text(
                controller.lastError!,
                style: TextStyle(color: Theme.of(context).colorScheme.error),
              ),
            ],
          ],
        ),
      ),
    );
  }
}
