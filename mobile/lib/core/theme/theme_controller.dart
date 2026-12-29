import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';

/// Light, dark, or the choice of the phone. Only the appearance is kept here.
final themeModeProvider = StateNotifierProvider<ThemeModeController, ThemeMode>(
  (ref) => ThemeModeController()..restore(),
);

class ThemeModeController extends StateNotifier<ThemeMode> {
  static const _key = 'smartolive_theme';
  static const _storage = FlutterSecureStorage();

  ThemeModeController() : super(ThemeMode.system);

  bool _chosen = false;

  Future<void> restore() async {
    try {
      final name = await _storage.read(key: _key);
      if (!mounted || _chosen) return;
      state = ThemeMode.values.firstWhere((m) => m.name == name, orElse: () => ThemeMode.system);
    } catch (_) {
      // Without storage the application follows the phone.
    }
  }

  Future<void> choose(ThemeMode mode) async {
    _chosen = true;
    state = mode;
    try {
      await _storage.write(key: _key, value: mode.name);
    } catch (_) {
      // The choice still holds until the application is closed.
    }
  }
}
