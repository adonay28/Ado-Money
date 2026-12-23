import 'dart:async';

import 'package:material_ui/material_ui.dart';

import '../state/app_controller.dart';
import 'home_screen.dart';
import 'setup_screen.dart';

final class AdoMoneyApp extends StatefulWidget {
  const AdoMoneyApp({super.key, required this.controller});

  final AppController controller;

  @override
  State<AdoMoneyApp> createState() => _AdoMoneyAppState();
}

class _AdoMoneyAppState extends State<AdoMoneyApp> with WidgetsBindingObserver {
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    unawaited(widget.controller.initialize());
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    widget.controller.setActive(state == AppLifecycleState.resumed);
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    widget.controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    const seed = Color(0xFF176B57);
    return MaterialApp(
      title: 'Ado-Money',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        useMaterial3: true,
        colorScheme: ColorScheme.fromSeed(seedColor: seed),
        scaffoldBackgroundColor: const Color(0xFFF5F7F6),
        appBarTheme: const AppBarTheme(
          backgroundColor: seed,
          foregroundColor: Colors.white,
        ),
      ),
      home: AnimatedBuilder(
        animation: widget.controller,
        builder: (context, _) {
          if (!widget.controller.initialized) {
            return const Scaffold(
              body: Center(
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    CircularProgressIndicator(),
                    SizedBox(height: 16),
                    Text('Abriendo tus datos locales…'),
                  ],
                ),
              ),
            );
          }
          return widget.controller.credentials == null
              ? SetupScreen(controller: widget.controller)
              : HomeScreen(controller: widget.controller);
        },
      ),
    );
  }
}
