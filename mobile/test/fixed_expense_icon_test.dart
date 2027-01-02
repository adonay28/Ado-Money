import 'package:ado_money/ui/fixed_expense_icon.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

void main() {
  test('maps the chosen icon and falls back to the default', () {
    expect(fixedExpenseIcon('HOME'), Icons.home_outlined);
    expect(fixedExpenseIcon('INTERNET'), Icons.wifi);
    expect(fixedExpenseIcon(null), Icons.repeat);
    expect(fixedExpenseIcon('REPEAT'), Icons.repeat);
  });
}
