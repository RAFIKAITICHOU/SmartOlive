import 'package:flutter/material.dart';

class OliveColors {
  static const Color primary = Color(0xFF3D5A2C);
  static const Color primaryDark = Color(0xFF283D1C);
  static const Color secondary = Color(0xFF6B8E4E);
  static const Color background = Color(0xFFF6F7F2);
  static const Color surface = Colors.white;
  static const Color warning = Color(0xFFD98218);
  static const Color danger = Color(0xFFC94236);
  static const Color info = Color(0xFF2B6CB0);
  static const Color textPrimary = Color(0xFF1E2918);
  static const Color textSecondary = Color(0xFF5A6554);
}

class AppTheme {
  static ThemeData light() {
    final colorScheme = ColorScheme.fromSeed(
      seedColor: OliveColors.primary,
      primary: OliveColors.primary,
      secondary: OliveColors.secondary,
      surface: OliveColors.surface,
      error: OliveColors.danger,
      brightness: Brightness.light,
    );

    return ThemeData(
      useMaterial3: true,
      colorScheme: colorScheme,
      scaffoldBackgroundColor: OliveColors.background,
      appBarTheme: const AppBarTheme(
        backgroundColor: OliveColors.primary,
        foregroundColor: Colors.white,
        elevation: 0,
        centerTitle: false,
      ),
      cardTheme: CardThemeData(
        color: Colors.white,
        elevation: 1,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
      ),
      elevatedButtonTheme: ElevatedButtonThemeData(
        style: ElevatedButton.styleFrom(
          backgroundColor: OliveColors.primary,
          foregroundColor: Colors.white,
          padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 14),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
          textStyle: const TextStyle(fontWeight: FontWeight.w600, fontSize: 15),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: Colors.white,
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(12),
          borderSide: const BorderSide(color: Color(0xFFD2D8CC)),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(12),
          borderSide: const BorderSide(color: Color(0xFFD2D8CC)),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(12),
          borderSide: const BorderSide(color: OliveColors.primary, width: 1.8),
        ),
      ),
    );
  }
}

String diseaseLabelFr(String? code) {
  switch ((code ?? '').toLowerCase()) {
    case 'peacock_spot':
      return 'Œil de paon (Peacock Spot)';
    case 'aculus':
      return 'Acariose (Aculus)';
    case 'tuberculosis':
      return 'Tuberculose de l\'olivier';
    case 'psyllid':
      return 'Psylle de l\'olivier';
    case 'black_scale':
      return 'Cochenille noire (Black Scale)';
    case 'anthracnose':
      return 'Anthracnose';
    case 'olive_fly':
      return 'Mouche de l\'olive';
    default:
      return code == null || code.isEmpty ? 'Indéterminé' : code;
  }
}

const List<String> oliveDiseaseCodes = [
  'peacock_spot',
  'aculus',
  'tuberculosis',
  'psyllid',
  'black_scale',
  'anthracnose',
  'olive_fly',
];
