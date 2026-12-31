import 'package:ado_money/models/entities.dart';
import 'package:ado_money/services/money.dart';
import 'package:decimal/decimal.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('Money decimal arithmetic', () {
    test('parses Spanish and plain decimal inputs without doubles', () {
      expect(
        Money.parseInput('4.000,55', label: 'Valor'),
        Decimal.parse('4000.55'),
      );
      expect(Money.parseInput('25.50', label: 'Valor'), Decimal.parse('25.50'));
      expect(
        Money.parseInput('1.234.567', label: 'Valor'),
        Decimal.parse('1234567'),
      );
      expect(Money.parseInput('1,25', label: 'Valor'), Decimal.parse('1.25'));
      expect(
        () => Money.parseInput('0', label: 'Valor'),
        throwsFormatException,
      );
    });

    test('calculates USD and EUR with manual rates and HALF_UP', () {
      final usd = Money.amountCop(
        originalAmount: Decimal.parse('25.50'),
        currency: 'USD',
        exchangeRateCop: Decimal.parse('3900'),
      );
      expect(Money.fixedCop(usd), '99450.00');

      final eur = Money.amountCop(
        originalAmount: Decimal.parse('2.5'),
        currency: 'EUR',
        exchangeRateCop: Decimal.parse('4000.10'),
      );
      expect(Money.fixedCop(eur), '10000.25');

      final rounded = Money.amountCop(
        originalAmount: Decimal.parse('1.005'),
        currency: 'USD',
        exchangeRateCop: Decimal.parse('2'),
      );
      expect(Money.fixedCop(rounded), '2.01');
    });

    test('retains precision beyond IEEE-754 safe integers', () {
      final result = Money.amountCop(
        originalAmount: Decimal.parse('100000000000000000000.10'),
        currency: 'USD',
        exchangeRateCop: Decimal.parse('2'),
      );
      expect(Money.fixedCop(result), '200000000000000000000.20');
    });

    test('requires a positive manual rate for foreign currencies', () {
      expect(
        () => Money.amountCop(originalAmount: Decimal.one, currency: 'EUR'),
        throwsFormatException,
      );
    });

    test('plan totals use exact decimal addition and subtraction', () {
      final totals = PlanTotals.fromMovements([
        movement('income', 'INCOME', '100000000000000000000.10'),
        movement('expense', 'EXPENSE', '0.20'),
      ]);
      expect(totals.incomeCop, Decimal.parse('100000000000000000000.10'));
      expect(totals.expensesCop, Decimal.parse('0.20'));
      expect(totals.balanceCop, Decimal.parse('99999999999999999999.90'));
    });
  });
}

Movement movement(String id, String type, String amountCop) => Movement(
  id: id,
  type: type,
  description: id,
  originalAmount: amountCop,
  currency: 'COP',
  amountCop: amountCop,
);
