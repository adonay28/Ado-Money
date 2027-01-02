import 'dart:convert';

String? nullableText(Object? value) => value?.toString();

int integerValue(Object? value, [int fallback = 0]) {
  if (value is int) return value;
  return int.tryParse(value?.toString() ?? '') ?? fallback;
}

int? nullableInt(Object? value) {
  if (value == null) return null;
  if (value is int) return value;
  return int.tryParse(value.toString());
}

final class Period {
  const Period({
    required this.id,
    required this.startDate,
    required this.endDate,
    this.createdAt,
    this.updatedAt,
    this.version = 0,
    this.deletedAt,
    this.lastOpId,
  });

  final String id;
  final String startDate;
  final String endDate;
  final String? createdAt;
  final String? updatedAt;
  final int version;
  final String? deletedAt;
  final String? lastOpId;

  factory Period.fromMap(Map<String, Object?> map) => Period(
    id: map['id']! as String,
    startDate: map['start_date']! as String,
    endDate: map['end_date']! as String,
    createdAt: nullableText(map['created_at']),
    updatedAt: nullableText(map['updated_at']),
    version: integerValue(map['version']),
    deletedAt: nullableText(map['deleted_at']),
    lastOpId: nullableText(map['last_op_id']),
  );
}

final class Movement {
  const Movement({
    required this.id,
    required this.type,
    required this.description,
    required this.originalAmount,
    required this.currency,
    required this.amountCop,
    this.date,
    this.exchangeRateCop,
    this.periodId,
    this.fixedExpenseId,
    this.categoryId,
    this.createdAt,
    this.updatedAt,
    this.version = 0,
    this.deletedAt,
    this.lastOpId,
    this.localSyncStatus = 'SYNCED',
    this.localSyncError,
    this.outboxOpId,
  });

  final String id;
  final String type;
  final String? date;
  final String description;
  final String originalAmount;
  final String currency;
  final String? exchangeRateCop;
  final String amountCop;
  final String? periodId;
  final String? fixedExpenseId;
  final String? categoryId;
  final String? createdAt;
  final String? updatedAt;
  final int version;
  final String? deletedAt;
  final String? lastOpId;
  final String localSyncStatus;
  final String? localSyncError;
  final String? outboxOpId;

  bool get isPending => localSyncStatus == 'PENDING';
  bool get hasFailed => localSyncStatus == 'FAILED';

  factory Movement.fromMap(Map<String, Object?> map) => Movement(
    id: map['id']! as String,
    type: map['type']! as String,
    date: nullableText(map['date']),
    description: map['description']! as String,
    originalAmount: map['original_amount']! as String,
    currency: map['currency']! as String,
    exchangeRateCop: nullableText(map['exchange_rate_cop']),
    amountCop: map['amount_cop']! as String,
    periodId: nullableText(map['period_id']),
    fixedExpenseId: nullableText(map['fixed_expense_id']),
    categoryId: nullableText(map['category_id']),
    createdAt: nullableText(map['created_at']),
    updatedAt: nullableText(map['updated_at']),
    version: integerValue(map['version']),
    deletedAt: nullableText(map['deleted_at']),
    lastOpId: nullableText(map['last_op_id']),
    localSyncStatus: map['local_sync_status']! as String,
    localSyncError: nullableText(map['local_sync_error']),
    outboxOpId: nullableText(map['outbox_op_id']),
  );
}

final class FixedExpense {
  const FixedExpense({
    required this.id,
    required this.description,
    required this.originalAmount,
    required this.currency,
    this.categoryId,
    this.dueDay,
    this.icon = 'REPEAT',
    this.sortOrder = 0,
    this.createdAt,
    this.updatedAt,
    this.version = 0,
    this.deletedAt,
    this.lastOpId,
  });

  final String id;
  final String description;
  final String originalAmount;
  final String currency;
  final String? categoryId;
  final int? dueDay;
  final String icon;
  final int sortOrder;
  final String? createdAt;
  final String? updatedAt;
  final int version;
  final String? deletedAt;
  final String? lastOpId;

  factory FixedExpense.fromMap(Map<String, Object?> map) => FixedExpense(
    id: map['id']! as String,
    description: map['description']! as String,
    originalAmount: map['original_amount']! as String,
    currency: map['currency']! as String,
    categoryId: nullableText(map['category_id']),
    dueDay: nullableInt(map['due_day']),
    icon: nullableText(map['icon']) ?? 'REPEAT',
    sortOrder: integerValue(map['sort_order']),
    createdAt: nullableText(map['created_at']),
    updatedAt: nullableText(map['updated_at']),
    version: integerValue(map['version']),
    deletedAt: nullableText(map['deleted_at']),
    lastOpId: nullableText(map['last_op_id']),
  );
}

final class Debt {
  const Debt({
    required this.id,
    required this.description,
    required this.originalAmount,
    required this.currency,
    required this.amountCop,
    this.exchangeRateCop,
    this.createdAt,
    this.updatedAt,
    this.version = 0,
    this.deletedAt,
    this.lastOpId,
  });

  final String id;
  final String description;
  final String originalAmount;
  final String currency;
  final String? exchangeRateCop;
  final String amountCop;
  final String? createdAt;
  final String? updatedAt;
  final int version;
  final String? deletedAt;
  final String? lastOpId;

  factory Debt.fromMap(Map<String, Object?> map) => Debt(
    id: map['id']! as String,
    description: map['description']! as String,
    originalAmount: map['original_amount']! as String,
    currency: map['currency']! as String,
    exchangeRateCop: nullableText(map['exchange_rate_cop']),
    amountCop: map['amount_cop']! as String,
    createdAt: nullableText(map['created_at']),
    updatedAt: nullableText(map['updated_at']),
    version: integerValue(map['version']),
    deletedAt: nullableText(map['deleted_at']),
    lastOpId: nullableText(map['last_op_id']),
  );
}

final class OutboxOperation {
  const OutboxOperation({
    required this.opId,
    required this.entity,
    required this.opType,
    required this.payload,
    required this.clientTs,
    required this.status,
    this.lastError,
  });

  final String opId;
  final String entity;
  final String opType;
  final Map<String, dynamic> payload;
  final String clientTs;
  final String status;
  final String? lastError;

  factory OutboxOperation.fromMap(Map<String, Object?> map) => OutboxOperation(
    opId: map['op_id']! as String,
    entity: map['entity']! as String,
    opType: map['op_type']! as String,
    payload: jsonDecode(map['payload']! as String) as Map<String, dynamic>,
    clientTs: map['client_ts']! as String,
    status: map['status']! as String,
    lastError: nullableText(map['last_error']),
  );

  Map<String, dynamic> toSyncJson() => {
    'opId': opId,
    'entity': entity,
    'opType': opType,
    'clientTs': clientTs,
    'payload': payload,
  };
}

final class OfflineExpense {
  const OfflineExpense({
    required this.id,
    required this.opId,
    required this.clientTs,
    required this.description,
    required this.originalAmount,
    required this.currency,
    required this.amountCop,
    required this.periodId,
    this.date,
    this.exchangeRateCop,
  });

  final String id;
  final String opId;
  final String clientTs;
  final String description;
  final String originalAmount;
  final String currency;
  final String? exchangeRateCop;
  final String amountCop;
  final String periodId;
  final String? date;
}
