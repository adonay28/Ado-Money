import 'package:decimal/decimal.dart';

import '../models/entities.dart';

final class Money {
  const Money._();

  static Decimal parseInput(String source, {required String label}) {
    final normalized = normalizeInput(source);
    if (!RegExp(r'^\d+(?:\.\d+)?$').hasMatch(normalized)) {
      throw FormatException('$label debe ser un número válido.');
    }
    final value = Decimal.tryParse(normalized);
    if (value == null || value <= Decimal.zero) {
      throw FormatException('$label debe ser mayor que cero.');
    }
    return value;
  }

  static String normalizeInput(String source) {
    var value = source.trim().replaceAll(RegExp(r'[\s\u00a0\u202f]'), '');
    if (value.isEmpty) return value;

    final comma = value.lastIndexOf(',');
    final dot = value.lastIndexOf('.');
    if (comma >= 0 && dot >= 0) {
      if (comma > dot) {
        value = value.replaceAll('.', '').replaceAll(',', '.');
      } else {
        value = value.replaceAll(',', '');
      }
    } else if (comma >= 0) {
      final parts = value.split(',');
      if (parts.length > 2 &&
          parts.skip(1).take(parts.length - 2).every((p) => p.length == 3) &&
          parts.last.length == 3) {
        value = parts.join();
      } else {
        value = '${parts.sublist(0, parts.length - 1).join()}.${parts.last}';
      }
    } else if (dot >= 0) {
      final parts = value.split('.');
      final allThousands =
          parts.length > 1 &&
          parts.first.isNotEmpty &&
          parts.skip(1).every((part) => part.length == 3);
      if (allThousands) {
        value = parts.join();
      } else if (parts.length > 2) {
        value = '${parts.sublist(0, parts.length - 1).join()}.${parts.last}';
      }
    }
    return value;
  }

  static Decimal amountCop({
    required Decimal originalAmount,
    required String currency,
    Decimal? exchangeRateCop,
  }) {
    if (!const {'COP', 'USD', 'EUR'}.contains(currency)) {
      throw const FormatException('La moneda debe ser COP, USD o EUR.');
    }
    if (currency == 'COP') return originalAmount.round(scale: 2);
    if (exchangeRateCop == null || exchangeRateCop <= Decimal.zero) {
      throw FormatException(
        'Captura una tasa COP por $currency mayor que cero.',
      );
    }
    return (originalAmount * exchangeRateCop).round(scale: 2);
  }

  static String decimalJson(Decimal value) => value.toString();

  static String fixedCop(Decimal value) => value.toStringAsFixed(2);

  static String formatCop(String value) => formatDecimal(Decimal.parse(value));

  static String formatDecimal(Decimal value) {
    final fixed = value.toStringAsFixed(2);
    final parts = fixed.split('.');
    final negative = parts.first.startsWith('-');
    final digits = negative ? parts.first.substring(1) : parts.first;
    final grouped = digits.replaceAllMapped(
      RegExp(r'\B(?=(\d{3})+(?!\d))'),
      (_) => '.',
    );
    return '${negative ? '-' : ''}\$ $grouped,${parts[1]} COP';
  }

  static String formatOriginal(Movement movement) =>
      formatAmount(movement.originalAmount, movement.currency);

  static String formatAmount(String amount, String currency) {
    final value = Decimal.parse(amount);
    return '${_plainWithGrouping(value)} $currency';
  }

  static String _plainWithGrouping(Decimal value) {
    final raw = value.toString();
    final parts = raw.split('.');
    final grouped = parts.first.replaceAllMapped(
      RegExp(r'\B(?=(\d{3})+(?!\d))'),
      (_) => '.',
    );
    return parts.length == 1 ? grouped : '$grouped,${parts[1]}';
  }
}

final class PlanTotals {
  const PlanTotals({required this.incomeCop, required this.expensesCop});

  final Decimal incomeCop;
  final Decimal expensesCop;

  Decimal get balanceCop => incomeCop - expensesCop;

  factory PlanTotals.fromMovements(Iterable<Movement> movements) {
    var income = Decimal.zero;
    var expenses = Decimal.zero;
    for (final movement in movements) {
      final amount = Decimal.parse(movement.amountCop);
      if (movement.type == 'INCOME') {
        income += amount;
      } else if (movement.type == 'EXPENSE') {
        expenses += amount;
      }
    }
    return PlanTotals(incomeCop: income, expensesCop: expenses);
  }
}
