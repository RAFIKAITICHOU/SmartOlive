import 'dart:math' as math;
import 'dart:ui' as ui;

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../theme/app_theme.dart';

/// Which tab is open, from -1 to 1. The leaves slide a little with it, the
/// near ones more than the far ones: moving in the application moves the grove.
final ValueNotifier<double> groveShift = ValueNotifier(0);

/// What stands behind the glass: olive leaves out of focus, and light.
/// The leaves are the leaf of the SmartOlive logo.
class GroveBackdrop extends StatelessWidget {
  const GroveBackdrop({super.key});

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    final still = context.still;
    return DecoratedBox(
      decoration: BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [c.bgTop, c.bgBottom],
        ),
      ),
      child: ClipRect(
        child: ValueListenableBuilder<double>(
          valueListenable: groveShift,
          builder: (context, target, _) => TweenAnimationBuilder<double>(
            tween: Tween(end: still ? 0 : target),
            duration: const Duration(milliseconds: 700),
            curve: OliveMotion.settle,
            builder: (context, x, _) => Stack(
              fit: StackFit.expand,
              children: [
                _layer(x * -10, _LightPainter(c.glow)),
                _layer(x * -18, _LeavesPainter(c.leafFar, _far, 26)),
                _layer(x * -40, _LeavesPainter(c.leafNear, _near, 11)),
              ],
            ),
          ),
        ),
      ),
    );
  }

  Widget _layer(double dx, CustomPainter painter) => Transform.translate(
        offset: Offset(dx, 0),
        child: RepaintBoundary(child: CustomPaint(painter: painter)),
      );

  // x, y (parts of the screen), length (part of the width), angle, opacity.
  static const _far = [
    (0.86, 0.16, 0.70, 2.5, 0.75),
    (0.10, 0.34, 0.80, -0.5, 0.65),
    (0.92, 0.58, 0.75, -2.3, 0.70),
    (0.22, 0.82, 0.90, 0.4, 0.75),
  ];
  static const _near = [
    (1.02, 0.07, 0.62, 2.75, 0.85),
    (0.80, 0.23, 0.46, 2.15, 0.55),
    (-0.06, 0.50, 0.58, -0.75, 0.70),
    (0.05, 0.64, 0.44, -0.05, 0.50),
    (1.04, 0.80, 0.66, -2.55, 0.80),
    (0.62, 0.99, 0.60, -0.9, 0.60),
  ];
}

class _LightPainter extends CustomPainter {
  final Color color;

  const _LightPainter(this.color);

  @override
  void paint(Canvas canvas, Size size) {
    for (final (x, y, r, a) in const [(0.18, 0.05, 0.9, 0.75), (0.78, 0.44, 0.6, 0.4)]) {
      final center = Offset(size.width * x, size.height * y);
      final radius = size.width * r;
      canvas.drawCircle(
        center,
        radius,
        Paint()
          ..shader = ui.Gradient.radial(
            center,
            radius,
            [color.withValues(alpha: a), color.withValues(alpha: 0)],
          ),
      );
    }
  }

  @override
  bool shouldRepaint(_LightPainter old) => old.color != color;
}

class _LeavesPainter extends CustomPainter {
  final Color color;
  final List<(double, double, double, double, double)> leaves;
  final double blur;

  const _LeavesPainter(this.color, this.leaves, this.blur);

  /// An olive leaf, long and narrow, one unit long.
  static final Path _leaf = Path()
    ..moveTo(0, 0)
    ..cubicTo(0.22, -0.17, 0.70, -0.19, 1, -0.02)
    ..cubicTo(0.72, 0.14, 0.26, 0.15, 0, 0)
    ..close();

  @override
  void paint(Canvas canvas, Size size) {
    final width = math.min(size.width, 560.0);
    for (final (x, y, length, angle, alpha) in leaves) {
      final k = length * width;
      canvas
        ..save()
        ..translate(size.width * x, size.height * y)
        ..rotate(angle)
        ..scale(k)
        ..drawPath(
          _leaf,
          Paint()
            ..color = color.withValues(alpha: alpha)
            ..maskFilter = MaskFilter.blur(BlurStyle.normal, blur / k),
        )
        ..restore();
    }
  }

  @override
  bool shouldRepaint(_LeavesPainter old) => old.color != color;
}

/// The grove under every page. Used once, around the navigator.
class Grove extends StatelessWidget {
  final Widget child;

  const Grove({super.key, required this.child});

  @override
  Widget build(BuildContext context) {
    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: AppTheme.overlay(Theme.of(context).brightness),
      child: Stack(
        fit: StackFit.expand,
        children: [const GroveBackdrop(), child],
      ),
    );
  }
}

/// A pane of glass: it blurs what is behind it, catches light on its upper
/// edge and throws a soft shadow around itself, never under itself.
class Glass extends StatelessWidget {
  final Widget child;
  final EdgeInsets padding;
  final double radius;
  final double blur;

  const Glass({
    super.key,
    required this.child,
    this.padding = EdgeInsets.zero,
    this.radius = OliveRadius.panel,
    this.blur = 18,
  });

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    final shape = BorderRadius.circular(radius);
    final solid = MediaQuery.maybeHighContrastOf(context) ?? false;
    return CustomPaint(
      painter: _ShadowPainter(c.shadow, radius),
      child: ClipRRect(
        borderRadius: shape,
        child: BackdropFilter(
          filter: ui.ImageFilter.blur(sigmaX: blur, sigmaY: blur),
          child: CustomPaint(
            foregroundPainter: _RimPainter(c.rimHi, c.rimLo, radius),
            child: DecoratedBox(
              decoration: BoxDecoration(
                color: solid ? c.sheet.withValues(alpha: 1) : null,
                gradient: solid
                    ? null
                    : LinearGradient(
                        begin: Alignment.topLeft,
                        end: Alignment.bottomRight,
                        colors: [c.glassHi, c.glassLo],
                      ),
              ),
              child: Padding(padding: padding, child: child),
            ),
          ),
        ),
      ),
    );
  }
}

/// The shadow stops where the glass begins, so the glass stays clear.
class _ShadowPainter extends CustomPainter {
  final Color color;
  final double radius;

  const _ShadowPainter(this.color, this.radius);

  @override
  void paint(Canvas canvas, Size size) {
    final pane = RRect.fromRectAndRadius(Offset.zero & size, Radius.circular(radius));
    canvas
      ..save()
      ..clipPath(
        Path()
          ..fillType = PathFillType.evenOdd
          ..addRect(pane.outerRect.inflate(60))
          ..addRRect(pane.deflate(0.5)),
      )
      ..drawRRect(
        pane.shift(const Offset(0, 8)),
        Paint()
          ..color = color
          ..maskFilter = const MaskFilter.blur(BlurStyle.normal, 14),
      )
      ..restore();
  }

  @override
  bool shouldRepaint(_ShadowPainter old) => old.color != color || old.radius != radius;
}

class _RimPainter extends CustomPainter {
  final Color hi;
  final Color lo;
  final double radius;

  const _RimPainter(this.hi, this.lo, this.radius);

  @override
  void paint(Canvas canvas, Size size) {
    final rect = (Offset.zero & size).deflate(0.6);
    canvas.drawRRect(
      RRect.fromRectAndRadius(rect, Radius.circular(radius)),
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 1.2
        ..shader = ui.Gradient.linear(
          rect.topLeft,
          rect.bottomRight,
          [hi, lo, Color.lerp(hi, lo, 0.6)!],
          const [0, 0.55, 1],
        ),
    );
  }

  @override
  bool shouldRepaint(_RimPainter old) => old.hi != hi || old.lo != lo || old.radius != radius;
}
