import 'package:material_ui/material_ui.dart';

import '../state/app_controller.dart';
import 'catalog_views.dart';
import 'expense_form.dart';
import 'plan_view.dart';

final class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key, required this.controller});

  final AppController controller;

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  int _section = 0;

  Future<void> _sync() async {
    final success = await widget.controller.syncNow();
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(
          success
              ? 'Sincronización completada.'
              : widget.controller.lastError ?? 'No se pudo sincronizar.',
        ),
      ),
    );
  }

  Future<void> _addExpense() async {
    final periodId = widget.controller.selectedPeriodId;
    if (periodId == null) return;
    await showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      builder: (sheetContext) => SingleChildScrollView(
        padding: EdgeInsets.fromLTRB(
          20,
          20,
          20,
          20 + MediaQuery.of(sheetContext).viewInsets.bottom,
        ),
        child: ExpenseForm(
          periods: widget.controller.periods,
          initialPeriodId: periodId,
          onSubmit: (data) async {
            await widget.controller.addExpense(
              description: data.description,
              amount: data.amount,
              currency: data.currency,
              exchangeRate: data.exchangeRate,
              periodId: data.periodId,
              date: data.date,
            );
            if (!mounted || !sheetContext.mounted) return;
            Navigator.of(sheetContext).pop();
            ScaffoldMessenger.of(context).showSnackBar(
              const SnackBar(
                content: Text(
                  'Gasto guardado localmente; pendiente de sincronizar.',
                ),
              ),
            );
          },
        ),
      ),
    );
  }

  Future<void> _confirmUnpair() async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Desvincular dispositivo'),
        content: const Text(
          'Se borrarán las credenciales de este teléfono. Los datos locales y los gastos pendientes se conservarán.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancelar'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Desvincular'),
          ),
        ],
      ),
    );
    if (confirmed == true) await widget.controller.unpair();
  }

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: widget.controller,
      builder: (context, _) {
        final views = [
          PlanView(controller: widget.controller),
          FixedExpensesView(controller: widget.controller),
          DebtsView(controller: widget.controller),
        ];
        return Scaffold(
          appBar: AppBar(
            title: const Text('Ado-Money'),
            actions: [
              IconButton(
                key: const Key('sync-now'),
                tooltip: 'Sincronizar ahora',
                onPressed: widget.controller.isSyncing ? null : _sync,
                icon: widget.controller.isSyncing
                    ? const SizedBox.square(
                        dimension: 20,
                        child: CircularProgressIndicator(
                          color: Colors.white,
                          strokeWidth: 2,
                        ),
                      )
                    : const Icon(Icons.sync),
              ),
              PopupMenuButton<String>(
                onSelected: (value) {
                  if (value == 'unpair') _confirmUnpair();
                },
                itemBuilder: (_) => const [
                  PopupMenuItem(
                    value: 'unpair',
                    child: Text('Desvincular dispositivo'),
                  ),
                ],
              ),
            ],
          ),
          body: IndexedStack(index: _section, children: views),
          floatingActionButton:
              _section == 0 && widget.controller.selectedPeriod != null
              ? FloatingActionButton.extended(
                  key: const Key('add-expense'),
                  onPressed: _addExpense,
                  icon: const Icon(Icons.add),
                  label: const Text('Agregar gasto'),
                )
              : null,
          bottomNavigationBar: NavigationBar(
            selectedIndex: _section,
            onDestinationSelected: (value) => setState(() => _section = value),
            destinations: const [
              NavigationDestination(
                icon: Icon(Icons.calendar_month),
                label: 'Planificación',
              ),
              NavigationDestination(
                icon: Icon(Icons.repeat),
                label: 'Gastos fijos',
              ),
              NavigationDestination(
                icon: Icon(Icons.account_balance_wallet_outlined),
                label: 'Deudas',
              ),
            ],
          ),
        );
      },
    );
  }
}
