import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'core/theme/app_theme.dart';
import 'features/authentication/presentation/auth_controller.dart';
import 'features/authentication/presentation/login_screen.dart';
import 'features/authentication/presentation/splash_screen.dart';
import 'features/dashboard/presentation/home_shell_screen.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(const ProviderScope(child: OliveDiseaseApp()));
}

class OliveDiseaseApp extends ConsumerWidget {
  const OliveDiseaseApp({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final authState = ref.watch(authControllerProvider);

    Widget home;
    switch (authState.status) {
      case AuthStatus.loading:
        home = const SplashScreen();
      case AuthStatus.authenticated:
        home = HomeShellScreen(user: authState.user!);
      case AuthStatus.unauthenticated:
        home = const LoginScreen();
    }

    return MaterialApp(
      title: 'Olive Diagnostic',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.light(),
      home: home,
    );
  }
}
