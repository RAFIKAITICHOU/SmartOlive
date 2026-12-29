import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

/// Every colour of the application. There are two sets: the grove by day,
/// where the green is that of the silver side of an olive leaf, and the grove
/// at dusk. Screens never write a colour themselves.
@immutable
class OlivePalette extends ThemeExtension<OlivePalette> {
  /// Backdrop: sky, ground, leaves far and near, and the light between them.
  final Color bgTop;
  final Color bgBottom;
  final Color leafFar;
  final Color leafNear;
  final Color glow;
  final Color ink;
  final Color ink2;
  final Color primary;
  final Color onPrimary;
  final Color accent;
  final Color logoBody;
  final Color logoLeaf;
  final Color warning;
  final Color danger;
  final Color glassHi;
  final Color glassLo;
  final Color rimHi;
  final Color rimLo;
  final Color line;
  final Color field;
  final Color sheet;
  final Color shadow;

  const OlivePalette({
    required this.bgTop,
    required this.bgBottom,
    required this.leafFar,
    required this.leafNear,
    required this.glow,
    required this.ink,
    required this.ink2,
    required this.primary,
    required this.onPrimary,
    required this.accent,
    required this.logoBody,
    required this.logoLeaf,
    required this.warning,
    required this.danger,
    required this.glassHi,
    required this.glassLo,
    required this.rimHi,
    required this.rimLo,
    required this.line,
    required this.field,
    required this.sheet,
    required this.shadow,
  });

  static const day = OlivePalette(
    bgTop: Color(0xFFE9F0E6),
    bgBottom: Color(0xFFCDDCC8),
    leafFar: Color(0xFFA9C197),
    leafNear: Color(0xFF7E9F66),
    glow: Color(0xFFF5EBB4),
    ink: Color(0xFF17251A),
    ink2: Color(0xFF45563F),
    primary: Color(0xFF3F6122),
    onPrimary: Color(0xFFFFFFFF),
    accent: Color(0xFF9FC131),
    logoBody: Color(0xFF55792B),
    logoLeaf: Color(0xFF9FC131),
    warning: Color(0xFF8A4B00),
    danger: Color(0xFFA8322A),
    glassHi: Color(0xB8FFFFFF),
    glassLo: Color(0x7AFFFFFF),
    rimHi: Color(0xF2FFFFFF),
    rimLo: Color(0x4DFFFFFF),
    line: Color(0x1F2F4519),
    field: Color(0x8CFFFFFF),
    sheet: Color(0xEBF1F6EE),
    shadow: Color(0x24324A22),
  );

  static const night = OlivePalette(
    bgTop: Color(0xFF14261C),
    bgBottom: Color(0xFF0A1611),
    leafFar: Color(0xFF1F3D2A),
    leafNear: Color(0xFF31552F),
    glow: Color(0xFF6F7F2B),
    ink: Color(0xFFF1F5EC),
    ink2: Color(0xFFBECBB8),
    primary: Color(0xFFBAD75E),
    onPrimary: Color(0xFF15220F),
    accent: Color(0xFF9FC131),
    logoBody: Color(0xFF8DB648),
    logoLeaf: Color(0xFFC9E56A),
    warning: Color(0xFFF3BE6B),
    danger: Color(0xFFFF9C8F),
    glassHi: Color(0x26E9F5DC),
    glassLo: Color(0x12E9F5DC),
    rimHi: Color(0x59EAF6DC),
    rimLo: Color(0x14EAF6DC),
    line: Color(0x1FE9F5DC),
    field: Color(0x14E9F5DC),
    sheet: Color(0xEB15291E),
    shadow: Color(0x66000000),
  );

  @override
  OlivePalette copyWith() => this;

  @override
  OlivePalette lerp(OlivePalette? other, double t) {
    if (other == null) return this;
    Color mix(Color a, Color b) => Color.lerp(a, b, t)!;
    return OlivePalette(
      bgTop: mix(bgTop, other.bgTop),
      bgBottom: mix(bgBottom, other.bgBottom),
      leafFar: mix(leafFar, other.leafFar),
      leafNear: mix(leafNear, other.leafNear),
      glow: mix(glow, other.glow),
      ink: mix(ink, other.ink),
      ink2: mix(ink2, other.ink2),
      primary: mix(primary, other.primary),
      onPrimary: mix(onPrimary, other.onPrimary),
      accent: mix(accent, other.accent),
      logoBody: mix(logoBody, other.logoBody),
      logoLeaf: mix(logoLeaf, other.logoLeaf),
      warning: mix(warning, other.warning),
      danger: mix(danger, other.danger),
      glassHi: mix(glassHi, other.glassHi),
      glassLo: mix(glassLo, other.glassLo),
      rimHi: mix(rimHi, other.rimHi),
      rimLo: mix(rimLo, other.rimLo),
      line: mix(line, other.line),
      field: mix(field, other.field),
      sheet: mix(sheet, other.sheet),
      shadow: mix(shadow, other.shadow),
    );
  }
}

extension OliveContext on BuildContext {
  OlivePalette get c => Theme.of(this).extension<OlivePalette>() ?? OlivePalette.day;
  TextTheme get type => Theme.of(this).textTheme;
  bool get still => MediaQuery.maybeDisableAnimationsOf(this) ?? false;
}

/// Three radii, one for each level: panel, control inside it, small detail.
class OliveRadius {
  static const double panel = 28;
  static const double control = 18;
  static const double small = 10;
}

/// One motion vocabulary: quick for feedback, calm for what moves.
class OliveMotion {
  static const Duration press = Duration(milliseconds: 110);
  static const Duration quick = Duration(milliseconds: 180);
  static const Duration move = Duration(milliseconds: 340);
  static const Duration enter = Duration(milliseconds: 460);
  static const Curve settle = Cubic(0.22, 1, 0.36, 1);
}

class AppTheme {
  static ThemeData light() => _build(OlivePalette.day, Brightness.light);
  static ThemeData dark() => _build(OlivePalette.night, Brightness.dark);

  static ThemeData _build(OlivePalette c, Brightness brightness) {
    const family = 'Figtree';
    final scheme = ColorScheme.fromSeed(
      seedColor: c.primary,
      brightness: brightness,
      primary: c.primary,
      onPrimary: c.onPrimary,
      secondary: c.accent,
      surface: c.bgTop,
      onSurface: c.ink,
      error: c.danger,
    );

    TextStyle style(double size, FontWeight weight, double height, double spacing, Color color) =>
        TextStyle(
          fontFamily: family,
          fontSize: size,
          fontWeight: weight,
          height: height,
          letterSpacing: spacing,
          color: color,
        );

    // Four sizes only. Large text is tightened, small text is left open.
    final base = ThemeData(brightness: brightness, colorScheme: scheme, fontFamily: family);
    final text = base.textTheme.copyWith(
      headlineMedium: style(30, FontWeight.w700, 1.1, -0.9, c.ink),
      titleLarge: style(22, FontWeight.w700, 1.2, -0.5, c.ink),
      titleMedium: style(16, FontWeight.w600, 1.3, -0.15, c.ink),
      bodyLarge: style(16, FontWeight.w400, 1.45, 0, c.ink),
      bodyMedium: style(16, FontWeight.w400, 1.45, 0, c.ink),
      bodySmall: style(14, FontWeight.w500, 1.35, 0, c.ink2),
      labelLarge: style(16, FontWeight.w600, 1.2, 0, c.ink),
    );

    OutlineInputBorder border(Color color, double width) => OutlineInputBorder(
          borderRadius: BorderRadius.circular(OliveRadius.control),
          borderSide: BorderSide(color: color, width: width),
        );

    return base.copyWith(
      extensions: [c],
      textTheme: text,
      scaffoldBackgroundColor: Colors.transparent,
      canvasColor: c.bgTop,
      splashFactory: NoSplash.splashFactory,
      highlightColor: Colors.transparent,
      pageTransitionsTheme: const PageTransitionsTheme(
        builders: {
          TargetPlatform.android: _GrovePageTransition(),
          TargetPlatform.iOS: _GrovePageTransition(),
          TargetPlatform.windows: _GrovePageTransition(),
          TargetPlatform.macOS: _GrovePageTransition(),
          TargetPlatform.linux: _GrovePageTransition(),
        },
      ),
      appBarTheme: AppBarTheme(
        backgroundColor: Colors.transparent,
        foregroundColor: c.ink,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        scrolledUnderElevation: 0,
        centerTitle: false,
        titleTextStyle: text.titleLarge,
        systemOverlayStyle: overlay(brightness),
      ),
      textButtonTheme: TextButtonThemeData(
        style: TextButton.styleFrom(
          foregroundColor: c.primary,
          minimumSize: const Size(48, 48),
          shape: const StadiumBorder(),
          textStyle: text.labelLarge,
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: c.field,
        contentPadding: const EdgeInsets.symmetric(horizontal: 18, vertical: 17),
        labelStyle: TextStyle(fontFamily: family, color: c.ink2),
        floatingLabelStyle: TextStyle(
          fontFamily: family,
          color: c.primary,
          fontWeight: FontWeight.w600,
        ),
        errorStyle: TextStyle(fontFamily: family, color: c.danger, fontWeight: FontWeight.w500),
        suffixIconColor: c.ink2,
        border: border(c.line, 1),
        enabledBorder: border(c.line, 1),
        focusedBorder: border(c.primary, 1.8),
        errorBorder: border(c.danger, 1.2),
        focusedErrorBorder: border(c.danger, 1.8),
      ),
      textSelectionTheme: TextSelectionThemeData(
        cursorColor: c.primary,
        selectionColor: c.primary.withValues(alpha: 0.25),
        selectionHandleColor: c.primary,
      ),
      sliderTheme: SliderThemeData(
        activeTrackColor: c.primary,
        inactiveTrackColor: c.line,
        thumbColor: c.primary,
        overlayColor: c.primary.withValues(alpha: 0.12),
        trackHeight: 6,
      ),
      switchTheme: SwitchThemeData(
        trackColor: WidgetStateProperty.resolveWith(
          (s) => s.contains(WidgetState.selected) ? c.primary : c.line,
        ),
        thumbColor: WidgetStateProperty.resolveWith(
          (s) => s.contains(WidgetState.selected) ? c.onPrimary : c.ink2,
        ),
        trackOutlineColor: const WidgetStatePropertyAll(Colors.transparent),
      ),
      snackBarTheme: SnackBarThemeData(
        behavior: SnackBarBehavior.floating,
        backgroundColor: c.ink,
        contentTextStyle: TextStyle(fontFamily: family, color: c.bgTop, fontSize: 15),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(OliveRadius.control)),
      ),
      progressIndicatorTheme: ProgressIndicatorThemeData(
        color: c.primary,
        refreshBackgroundColor: c.bgTop,
      ),
    );
  }

  static SystemUiOverlayStyle overlay(Brightness brightness) =>
      (brightness == Brightness.dark ? SystemUiOverlayStyle.light : SystemUiOverlayStyle.dark)
          .copyWith(statusBarColor: Colors.transparent);
}

/// Pages are transparent over the grove, so the old one leaves before the new
/// one arrives; the way back is the same path, reversed.
class _GrovePageTransition extends PageTransitionsBuilder {
  const _GrovePageTransition();

  @override
  Widget buildTransitions<T>(
    PageRoute<T> route,
    BuildContext context,
    Animation<double> animation,
    Animation<double> secondaryAnimation,
    Widget child,
  ) {
    return AnimatedBuilder(
      animation: Listenable.merge([animation, secondaryAnimation]),
      child: child,
      builder: (context, child) {
        // Glass cannot be faded without losing its blur: the page moves instead.
        final shown = animation.value > 0.3 && secondaryAnimation.value < 0.3;
        final arrive = const Interval(0.3, 1, curve: OliveMotion.settle).transform(animation.value);
        return IgnorePointer(
          ignoring: !shown,
          child: Opacity(
            opacity: shown ? 1 : 0,
            child: Transform.translate(offset: Offset(36 * (1 - arrive), 0), child: child),
          ),
        );
      },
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
