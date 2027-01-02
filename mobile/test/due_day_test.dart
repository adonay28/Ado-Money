import 'package:ado_money/ui/due_day.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  test('keeps the stored day when the month has it', () {
    expect(displayedDueDay(31, 2027, 1), 31);
    expect(displayedDueDay(29, 2028, 2), 29);
    expect(displayedDueDay(30, 2027, 4), 30);
  });

  test('shows the last day of a short month', () {
    expect(displayedDueDay(31, 2027, 2), 28);
    expect(displayedDueDay(30, 2027, 2), 28);
    expect(displayedDueDay(29, 2027, 2), 28);
    expect(displayedDueDay(31, 2028, 2), 29);
    expect(displayedDueDay(31, 2027, 4), 30);
    expect(formatDueDay(31, DateTime(2027, 2, 10)), 'Vence el 28');
    expect(formatDueDay(null, DateTime(2027, 2, 10)), isNull);
  });
}
