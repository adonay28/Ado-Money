/// Día mostrado: si el mes no tiene el día guardado, es el último día de ese mes.
int displayedDueDay(int dueDay, int year, int month) {
  if (dueDay < 1 || dueDay > 31) {
    throw ArgumentError('El día de vencimiento debe ser un entero de 1 a 31');
  }
  final lastDay = DateTime(year, month + 1, 0).day;
  return dueDay < lastDay ? dueDay : lastDay;
}

String? formatDueDay(int? dueDay, [DateTime? now]) {
  if (dueDay == null) return null;
  final date = now ?? DateTime.now();
  return 'Vence el ${displayedDueDay(dueDay, date.year, date.month)}';
}
