import 'dart:math' as math;
import 'dart:ui' as ui;

import 'package:flutter/material.dart';

import '../theme/app_theme.dart';
import 'brand_paths.dart';
import 'grove.dart';

/// The SmartOlive logo.
///
/// When [animate] is true it plays once: the olive appears, two leaves carve
/// the "S" out of it, the small leaf opens, a light passes over the fruit and
/// the name is uncovered from left to right. With [breathing] the leaf keeps
/// swaying gently, to show that work is going on. Each time [flutterKey]
/// changes, the leaf moves once, as if touched by the wind.
/// If the user asked the system to reduce motion, the finished logo is shown.
class SmartOliveLogo extends StatefulWidget {
  final double size;
  final bool showName;
  final bool animate;
  final bool breathing;
  final Object? flutterKey;

  const SmartOliveLogo({
    super.key,
    this.size = 96,
    this.showName = false,
    this.animate = false,
    this.breathing = false,
    this.flutterKey,
  });

  static const Duration introDuration = Duration(milliseconds: 2000);

  @override
  State<SmartOliveLogo> createState() => _SmartOliveLogoState();
}

class _SmartOliveLogoState extends State<SmartOliveLogo> with TickerProviderStateMixin {
  late final AnimationController _intro = AnimationController(
    vsync: this,
    duration: SmartOliveLogo.introDuration,
  );
  late final AnimationController _sway = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 1700),
  );

  late final Animation<double> _olive = _part(0, 0.28, OliveMotion.settle);
  late final Animation<double> _carve = _part(0.12, 0.46, Curves.easeInOutCubic);
  late final Animation<double> _leaf = _part(0.38, 0.66, Curves.easeOutBack);
  late final Animation<double> _name = _part(0.46, 0.84, Curves.easeInOutCubic);
  late final Animation<double> _glint = _part(0.6, 1, Curves.easeInOut);

  Animation<double> _part(double begin, double end, Curve curve) =>
      CurvedAnimation(parent: _intro, curve: Interval(begin, end, curve: curve));

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _sync();
  }

  @override
  void didUpdateWidget(SmartOliveLogo oldWidget) {
    super.didUpdateWidget(oldWidget);
    _sync();
    if (oldWidget.flutterKey != widget.flutterKey && !widget.breathing && !context.still) {
      _sway.forward(from: 0);
    }
  }

  bool get _flutters => widget.flutterKey != null;

  void _sync() {
    final still = MediaQuery.maybeDisableAnimationsOf(context) ?? false;
    if (!widget.animate || still) {
      _intro.value = 1;
    } else if (_intro.status == AnimationStatus.dismissed) {
      _intro.forward();
    }
    if (widget.breathing && !still) {
      if (!_sway.isAnimating) _sway.repeat(reverse: true);
    } else if (_sway.isAnimating && !_flutters) {
      _sway
        ..stop()
        ..value = 0;
    }
  }

  @override
  void dispose() {
    _intro.dispose();
    _sway.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    final nameWidth = widget.size * 1.9;
    final nameHeight = nameWidth * BrandPaths.wordmarkBox.height / BrandPaths.wordmarkBox.width;

    return Semantics(
      label: 'SmartOlive',
      image: true,
      child: RepaintBoundary(
        child: AnimatedBuilder(
          animation: Listenable.merge([_intro, _sway]),
          builder: (context, _) {
            final sway = _flutters && !widget.breathing
                ? math.sin(_sway.value * math.pi * 4) * (1 - _sway.value) * 1.6
                : Curves.easeInOutSine.transform(_sway.value);
            return Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                CustomPaint(
                  size: Size.square(widget.size),
                  painter: _SymbolPainter(
                    olive: _olive.value,
                    carve: _carve.value,
                    leaf: _leaf.value,
                    sway: sway,
                    glint: _glint.value,
                    body: c.logoBody,
                    leafColor: c.logoLeaf,
                  ),
                ),
                if (widget.showName) ...[
                  SizedBox(height: widget.size * 0.16),
                  ClipRect(
                    clipper: _Uncover(_name.value),
                    child: CustomPaint(
                      size: Size(nameWidth, nameHeight),
                      painter: _NamePainter(c.ink, c.logoBody),
                    ),
                  ),
                ],
              ],
            );
          },
        ),
      ),
    );
  }
}

class _SymbolPainter extends CustomPainter {
  final double olive;
  final double carve;
  final double leaf;
  final double sway;
  final double glint;
  final Color body;
  final Color leafColor;

  const _SymbolPainter({
    required this.olive,
    required this.carve,
    required this.leaf,
    required this.sway,
    required this.glint,
    required this.body,
    required this.leafColor,
  });

  @override
  void paint(Canvas canvas, Size size) {
    const box = BrandPaths.symbolBox;
    final k = size.width / box.width;
    canvas
      ..save()
      ..scale(k)
      ..translate(-box.left, -box.top);

    if (olive > 0) {
      final s = 0.72 + 0.28 * olive;
      const base = Offset(112, 246);
      final path = BrandPaths.carvedOlive(carve);
      canvas
        ..save()
        ..translate(base.dx, base.dy)
        ..scale(s)
        ..translate(-base.dx, -base.dy)
        ..drawPath(
          path,
          Paint()
            ..isAntiAlias = true
            ..color = body.withValues(alpha: olive.clamp(0.0, 1.0)),
        );
      if (glint > 0 && glint < 1) {
        final x = box.left - 60 + glint * (box.width + 60);
        canvas.drawPath(
          path,
          Paint()
            ..shader = ui.Gradient.linear(
              Offset(x - 45, 60),
              Offset(x + 45, 100),
              const [Color(0x00FFFFFF), Color(0x73FFFFFF), Color(0x00FFFFFF)],
              const [0, 0.5, 1],
            ),
        );
      }
      canvas.restore();
    }

    if (leaf > 0) {
      const base = BrandPaths.leafBase;
      canvas
        ..save()
        ..translate(base.dx, base.dy)
        ..rotate((1 - leaf) * 0.7 - sway * 0.16 * math.min(leaf, 1))
        ..scale(leaf)
        ..translate(-base.dx, -base.dy)
        ..drawPath(
          BrandPaths.leaf,
          Paint()
            ..isAntiAlias = true
            ..color = leafColor,
        )
        ..restore();
    }
    canvas.restore();
  }

  @override
  bool shouldRepaint(_SymbolPainter old) =>
      old.olive != olive || old.carve != carve || old.leaf != leaf ||
      old.sway != sway || old.glint != glint || old.body != body || old.leafColor != leafColor;
}

class _NamePainter extends CustomPainter {
  final Color smart;
  final Color olive;

  const _NamePainter(this.smart, this.olive);

  @override
  void paint(Canvas canvas, Size size) {
    canvas
      ..save()
      ..scale(size.width / BrandPaths.wordmarkBox.width)
      ..drawPath(BrandPaths.wordSmart, Paint()..color = smart)
      ..drawPath(BrandPaths.wordOlive, Paint()..color = olive)
      ..restore();
  }

  @override
  bool shouldRepaint(_NamePainter old) => old.smart != smart || old.olive != olive;
}

/// Uncovers the name from left to right.
class _Uncover extends CustomClipper<Rect> {
  final double part;

  const _Uncover(this.part);

  @override
  Rect getClip(Size size) => Rect.fromLTWH(0, 0, size.width * part.clamp(0.0, 1.0), size.height);

  @override
  bool shouldReclip(_Uncover old) => old.part != part;
}

/// Plays the logo once when the application starts, on top of the first
/// screen, which loads underneath. It never delays the session check, and a
/// touch skips it.
class BrandIntro extends StatefulWidget {
  final bool ready;
  final Widget child;

  const BrandIntro({super.key, required this.ready, required this.child});

  @override
  State<BrandIntro> createState() => _BrandIntroState();
}

class _BrandIntroState extends State<BrandIntro> with SingleTickerProviderStateMixin {
  late final AnimationController _clock = AnimationController(
    vsync: this,
    duration: SmartOliveLogo.introDuration + const Duration(milliseconds: 250),
  )..addStatusListener((status) {
      if (status == AnimationStatus.completed) setState(() {});
    });
  bool _gone = false;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (MediaQuery.maybeDisableAnimationsOf(context) ?? false) {
      _gone = true;
    } else if (_clock.status == AnimationStatus.dismissed) {
      _clock.forward();
    }
  }

  @override
  void dispose() {
    _clock.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final leaving = widget.ready && _clock.isCompleted;
    return Stack(
      fit: StackFit.expand,
      children: [
        // The page underneath comes forward while the logo leaves.
        AnimatedScale(
          scale: leaving || _gone ? 1 : 0.94,
          duration: OliveMotion.enter,
          curve: OliveMotion.settle,
          child: widget.child,
        ),
        if (!_gone)
          IgnorePointer(
            ignoring: leaving,
            child: AnimatedOpacity(
              opacity: leaving ? 0 : 1,
              duration: OliveMotion.move,
              curve: Curves.easeOut,
              onEnd: () => setState(() => _gone = true),
              child: GestureDetector(
                behavior: HitTestBehavior.opaque,
                onTap: () => _clock.value = 1,
                child: Stack(
                  fit: StackFit.expand,
                  children: [
                    const GroveBackdrop(),
                    AnimatedScale(
                      scale: leaving ? 1.12 : 1,
                      duration: OliveMotion.move,
                      curve: Curves.easeOut,
                      child: const LogoStage(animate: true),
                    ),
                  ],
                ),
              ),
            ),
          ),
      ],
    );
  }
}

/// The logo alone, in the middle of the grove.
class LogoStage extends StatelessWidget {
  final bool animate;

  const LogoStage({super.key, this.animate = false});

  @override
  Widget build(BuildContext context) {
    return Center(
      child: SmartOliveLogo(size: 148, showName: true, animate: animate, breathing: true),
    );
  }
}
