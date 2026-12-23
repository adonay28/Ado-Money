import 'package:material_ui/material_ui.dart';

import 'data/app_database.dart';
import 'data/credentials_store.dart';
import 'services/sync_api.dart';
import 'state/app_controller.dart';
import 'ui/ado_money_app.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  final database = await AppDatabase().open();
  final controller = AppController(
    database: database,
    credentialsStore: SecureCredentialsStore(),
    syncApi: HttpSyncApi(),
  );
  runApp(AdoMoneyApp(controller: controller));
}
