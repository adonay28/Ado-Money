import 'package:material_ui/material_ui.dart';

IconData fixedExpenseIcon(String? icon) {
  return switch (icon) {
    'HOME' => Icons.home_outlined,
    'SERVICES' => Icons.bolt_outlined,
    'INTERNET' => Icons.wifi,
    'PHONE' => Icons.phone_outlined,
    'WORK' => Icons.work_outline,
    'FOOD' => Icons.restaurant_outlined,
    'TRANSPORT' => Icons.directions_car_outlined,
    'ENTERTAINMENT' => Icons.play_circle_outline,
    'HEALTH' => Icons.favorite_outline,
    'EDUCATION' => Icons.menu_book_outlined,
    'SHOPPING' => Icons.shopping_bag_outlined,
    'TRAVEL' => Icons.flight_outlined,
    'GIFT' => Icons.card_giftcard_outlined,
    'PET' => Icons.pets_outlined,
    'SAVINGS' => Icons.savings_outlined,
    'TAG' => Icons.sell_outlined,
    'OTHER' => Icons.more_horiz,
    _ => Icons.repeat,
  };
}
