import 'package:decimal/decimal.dart';
import 'package:material_ui/material_ui.dart';

import '../models/entities.dart';
import '../services/money.dart';
import '../state/app_controller.dart';
import 'date_format.dart';
import 'sync_status_card.dart';

final class PlanView extends StatelessWidget {
  const PlanView({super.key, required this.controller});

  final AppController controller;

  Future<void> _refresh() async {
    await controller.syncNow();
  }

  @override
  Widget build(BuildContext context) {
    final period = controller.selectedPeriod;
    final totals = PlanTotals.fromMovements(controller.movements);
    return RefreshIndicator(
      onRefresh: _refresh,
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(16, 12, 16, 96),
        children: [
          SyncStatusCard(controller: controller),
          const SizedBox(height: 16),
          if (controller.periods.isNotEmpty)
            DropdownButtonFormField<String>(
              key: ValueKey(controller.selectedPeriodId),
              initialValue: controller.selectedPeriodId,
              decoration: const InputDecoration(
                labelText: 'Quincena',
                border: OutlineInputBorder(),
              ),
              items: controller.periods
                  .map(
                    (item) => DropdownMenuItem(
                      value: item.id,
                      child: Text(
                        formatPeriodRange(item.startDate, item.endDate),
                        overflow: TextOverflow.ellipsis,
                      ),
                    ),
                  )
                  .toList(),
              onChanged: (value) {
                if (value != null) controller.selectPeriod(value);
              },
            ),
          const SizedBox(height: 16),
          if (period == null)
            const _EmptyPeriods()
          else ...[
            Text(
              'Planificación actual',
              style: Theme.of(context).textTheme.titleMedium,
            ),
            const SizedBox(height: 4),
            Text(
              formatPeriodRange(period.startDate, period.endDate),
              style: Theme.of(context).textTheme.titleLarge,
            ),
            const SizedBox(height: 12),
            PlanSummary(totals: totals),
            const SizedBox(height: 20),
            Text(
              'Movimientos de la quincena',
              style: Theme.of(context).textTheme.titleMedium,
            ),
            const SizedBox(height: 8),
            if (controller.movements.isEmpty)
              const Card(
                child: Padding(
                  padding: EdgeInsets.all(20),
                  child: Text('Todavía no hay movimientos en esta quincena.'),
                ),
              )
            else
              ...controller.movements.map(
                (movement) => MovementCard(movement: movement),
              ),
          ],
        ],
      ),
    );
  }
}

final class PlanSummary extends StatelessWidget {
  const PlanSummary({super.key, required this.totals});

  final PlanTotals totals;

  @override
  Widget build(BuildContext context) {
    return Card(
      color: Theme.of(context).colorScheme.primaryContainer,
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 16, horizontal: 8),
        child: Row(
          children: [
            _SummaryValue(label: 'Ingresos', value: totals.incomeCop),
            _SummaryValue(label: 'Gastos', value: totals.expensesCop),
            _SummaryValue(label: 'Saldo', value: totals.balanceCop),
          ],
        ),
      ),
    );
  }
}

class _SummaryValue extends StatelessWidget {
  const _SummaryValue({required this.label, required this.value});

  final String label;
  final Decimal value;

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: Column(
        children: [
          Text(label, style: Theme.of(context).textTheme.labelMedium),
          const SizedBox(height: 4),
          Text(
            Money.formatDecimal(value),
            textAlign: TextAlign.center,
            style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 13),
          ),
        ],
      ),
    );
  }
}

final class MovementCard extends StatelessWidget {
  const MovementCard({super.key, required this.movement});

  final Movement movement;

  @override
  Widget build(BuildContext context) {
    final status = movement.hasFailed
        ? 'Error'
        : movement.isPending
        ? 'Pendiente'
        : 'Sincronizado';
    final statusColor = movement.hasFailed
        ? Theme.of(context).colorScheme.error
        : movement.isPending
        ? Colors.orange.shade800
        : Theme.of(context).colorScheme.primary;
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Expanded(
                  child: Text(
                    movement.description,
                    style: const TextStyle(fontWeight: FontWeight.w600),
                  ),
                ),
                const SizedBox(width: 8),
                Text(
                  status,
                  style: TextStyle(
                    color: statusColor,
                    fontSize: 12,
                    fontWeight: FontWeight.w600,
                  ),
                ),
              ],
            ),
            const SizedBox(height: 8),
            Text(Money.formatOriginal(movement)),
            Text(
              '${movement.type == 'INCOME' ? 'Ingreso' : 'Gasto'} · ${Money.formatCop(movement.amountCop)}',
            ),
            if (movement.date != null)
              Text('Fecha: ${formatDate(movement.date!)}'),
            if (movement.exchangeRateCop != null)
              Text(
                'Tasa manual: ${movement.exchangeRateCop} COP por ${movement.currency}',
              ),
            if (movement.localSyncError != null)
              Padding(
                padding: const EdgeInsets.only(top: 6),
                child: Text(
                  movement.localSyncError!,
                  style: TextStyle(color: Theme.of(context).colorScheme.error),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

class _EmptyPeriods extends StatelessWidget {
  const _EmptyPeriods();

  @override
  Widget build(BuildContext context) {
    return const Card(
      child: Padding(
        padding: EdgeInsets.all(24),
        child: Column(
          children: [
            Icon(Icons.date_range, size: 40),
            SizedBox(height: 12),
            Text(
              'Todavía no hay quincenas creadas',
              textAlign: TextAlign.center,
              style: TextStyle(fontWeight: FontWeight.w600, fontSize: 18),
            ),
            SizedBox(height: 8),
            Text(
              'Créalas manualmente en la app de escritorio y luego sincroniza. Este cliente nunca crea periodos automáticamente.',
              textAlign: TextAlign.center,
            ),
          ],
        ),
      ),
    );
  }
}
