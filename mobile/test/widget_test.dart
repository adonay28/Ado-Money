import 'package:ado_money/models/entities.dart';
import 'package:ado_money/ui/expense_form.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

void main() {
  testWidgets('expense form captures USD and its manual COP rate', (
    tester,
  ) async {
    ExpenseFormData? submitted;
    const period = Period(
      id: 'period-1',
      startDate: '2026-12-25',
      endDate: '2027-01-07',
    );
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: SingleChildScrollView(
            padding: const EdgeInsets.all(16),
            child: ExpenseForm(
              periods: const [period],
              initialPeriodId: period.id,
              onSubmit: (data) async => submitted = data,
            ),
          ),
        ),
      ),
    );

    await tester.enterText(
      find.byKey(const Key('expense-description')),
      'Almuerzo',
    );
    await tester.enterText(find.byKey(const Key('expense-amount')), '25.50');
    await tester.tap(find.byKey(const Key('expense-currency')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('USD').last);
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('expense-rate')), '3900');
    await tester.ensureVisible(find.byKey(const Key('expense-submit')));
    await tester.tap(find.byKey(const Key('expense-submit')));
    await tester.pumpAndSettle();

    expect(submitted, isNotNull);
    expect(submitted!.description, 'Almuerzo');
    expect(submitted!.amount, '25.50');
    expect(submitted!.currency, 'USD');
    expect(submitted!.exchangeRate, '3900');
    expect(submitted!.periodId, 'period-1');
  });

  testWidgets('foreign currency requires a manual rate before submission', (
    tester,
  ) async {
    var submitted = false;
    const period = Period(
      id: 'p',
      startDate: '2026-12-25',
      endDate: '2027-01-07',
    );
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: SingleChildScrollView(
            child: ExpenseForm(
              periods: const [period],
              initialPeriodId: 'p',
              onSubmit: (_) async => submitted = true,
            ),
          ),
        ),
      ),
    );
    await tester.enterText(
      find.byKey(const Key('expense-description')),
      'Libro',
    );
    await tester.enterText(find.byKey(const Key('expense-amount')), '10');
    await tester.tap(find.byKey(const Key('expense-currency')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('EUR').last);
    await tester.pumpAndSettle();
    await tester.ensureVisible(find.byKey(const Key('expense-submit')));
    await tester.tap(find.byKey(const Key('expense-submit')));
    await tester.pump();

    expect(find.text('La tasa debe ser un número válido.'), findsOneWidget);
    expect(submitted, isFalse);
  });
}
