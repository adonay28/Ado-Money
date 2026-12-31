import 'package:decimal/decimal.dart';
import 'package:uuid/uuid.dart';

import '../models/entities.dart';
import '../services/money.dart';
import 'app_database.dart';

final class LocalRepository {
  LocalRepository({
    required this.database,
    Uuid? uuid,
    DateTime Function()? clock,
  }) : _uuid = uuid ?? const Uuid(),
       _clock = clock ?? (() => DateTime.now().toUtc());

  final AppDatabase database;
  final Uuid _uuid;
  final DateTime Function() _clock;

  Future<Movement> addExpense({
    required String description,
    required String amount,
    required String currency,
    required String periodId,
    String? exchangeRate,
    String? date,
  }) async {
    final cleanDescription = description.trim();
    if (cleanDescription.isEmpty) {
      throw const FormatException('La descripción es obligatoria.');
    }
    if (cleanDescription.length > 255) {
      throw const FormatException(
        'La descripción no puede superar 255 caracteres.',
      );
    }
    final original = Money.parseInput(amount, label: 'El importe');
    final Decimal? rate = currency == 'COP'
        ? null
        : Money.parseInput(exchangeRate ?? '', label: 'La tasa');
    final converted = Money.amountCop(
      originalAmount: original,
      currency: currency,
      exchangeRateCop: rate,
    );
    if (date != null && date.isNotEmpty && DateTime.tryParse(date) == null) {
      throw const FormatException('La fecha no es válida.');
    }

    // Both UUIDs and the timestamp are created exactly once. Retries reuse the
    // persisted outbox row rather than building a new operation.
    final expense = OfflineExpense(
      id: _uuid.v4(),
      opId: _uuid.v4(),
      clientTs: _clock().toUtc().toIso8601String(),
      description: cleanDescription,
      originalAmount: Money.decimalJson(original),
      currency: currency,
      exchangeRateCop: rate == null ? null : Money.decimalJson(rate),
      amountCop: Money.fixedCop(converted),
      periodId: periodId,
      date: date == null || date.isEmpty ? null : date,
    );
    return database.addExpenseOffline(expense);
  }
}
