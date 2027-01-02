import 'package:decimal/decimal.dart';
import 'package:material_ui/material_ui.dart';

import '../models/entities.dart';
import '../services/money.dart';
import '../state/app_controller.dart';
import 'due_day.dart';
import 'fixed_expense_icon.dart';
import 'sync_status_card.dart';

final class FixedExpensesView extends StatelessWidget {
  const FixedExpensesView({super.key, required this.controller});

  final AppController controller;

  @override
  Widget build(BuildContext context) {
    return RefreshIndicator(
      onRefresh: () async {
        await controller.syncNow();
      },
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(16, 12, 16, 32),
        children: [
          SyncStatusCard(controller: controller),
          const SizedBox(height: 20),
          Text(
            'Gastos fijos',
            style: Theme.of(context).textTheme.headlineSmall,
          ),
          const SizedBox(height: 4),
          const Text('Plantillas repetibles replicadas desde el servidor.'),
          const SizedBox(height: 12),
          if (controller.fixedExpenses.isEmpty)
            const _EmptyCatalog('No hay gastos fijos sincronizados.')
          else
            ...controller.fixedExpenses.map(
              (expense) => Card(
                child: ListTile(
                  leading: Icon(fixedExpenseIcon(expense.icon)),
                  title: Text(expense.description),
                  subtitle: Text(formatDueDay(expense.dueDay) ?? 'Gasto fijo'),
                  trailing: Text(
                    Money.formatAmount(
                      expense.originalAmount,
                      expense.currency,
                    ),
                    style: const TextStyle(fontWeight: FontWeight.w600),
                  ),
                ),
              ),
            ),
        ],
      ),
    );
  }
}

final class DebtsView extends StatelessWidget {
  const DebtsView({super.key, required this.controller});

  final AppController controller;

  @override
  Widget build(BuildContext context) {
    var total = Decimal.zero;
    for (final debt in controller.debts) {
      total += Decimal.parse(debt.amountCop);
    }
    return RefreshIndicator(
      onRefresh: () async {
        await controller.syncNow();
      },
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(16, 12, 16, 32),
        children: [
          SyncStatusCard(controller: controller),
          const SizedBox(height: 20),
          Text('Deudas', style: Theme.of(context).textTheme.headlineSmall),
          const SizedBox(height: 8),
          Card(
            color: Theme.of(context).colorScheme.secondaryContainer,
            child: ListTile(
              title: const Text('Total en COP'),
              subtitle: Text('${controller.debts.length} deuda(s) visibles'),
              trailing: Text(
                Money.formatDecimal(total),
                style: const TextStyle(fontWeight: FontWeight.w700),
              ),
            ),
          ),
          const SizedBox(height: 12),
          if (controller.debts.isEmpty)
            const _EmptyCatalog('No hay deudas sincronizadas.')
          else
            ...controller.debts.map((debt) => _DebtCard(debt: debt)),
        ],
      ),
    );
  }
}

class _DebtCard extends StatelessWidget {
  const _DebtCard({required this.debt});

  final Debt debt;

  @override
  Widget build(BuildContext context) {
    return Card(
      child: ListTile(
        leading: const Icon(Icons.account_balance_wallet_outlined),
        title: Text(debt.description),
        subtitle: Text(
          '${Money.formatAmount(debt.originalAmount, debt.currency)}\n${Money.formatCop(debt.amountCop)}',
        ),
        isThreeLine: true,
      ),
    );
  }
}

class _EmptyCatalog extends StatelessWidget {
  const _EmptyCatalog(this.message);

  final String message;

  @override
  Widget build(BuildContext context) => Card(
    child: Padding(padding: const EdgeInsets.all(20), child: Text(message)),
  );
}
