import 'dart:math' as math;
import 'dart:typed_data';
import 'dart:ui' as ui;

import 'package:flutter/material.dart';

import '../theme/app_theme.dart';

/// How the light of a photo is spread, from dark to bright, with the average
/// colour of each level. It is measured on the real pixels of the photo.
class PhotoTones {
  /// Heights between 0 and 1, the tallest level being 1.
  final List<double> levels;
  final List<Color> colors;

  const PhotoTones(this.levels, this.colors);

  static const int count = 28;

  /// Returns null when the photo cannot be read; the chart is then left out.
  static Future<PhotoTones?> measure(Uint8List bytes) async {
    try {
      final codec = await ui.instantiateImageCodec(bytes, targetWidth: 120);
      final frame = await codec.getNextFrame();
      final data = await frame.image.toByteData();
      frame.image.dispose();
      codec.dispose();
      if (data == null) return null;

      final n = List<int>.filled(count, 0);
      final red = List<int>.filled(count, 0);
      final green = List<int>.filled(count, 0);
      final blue = List<int>.filled(count, 0);
      for (var i = 0; i + 3 < data.lengthInBytes; i += 4) {
        final r = data.getUint8(i);
        final g = data.getUint8(i + 1);
        final b = data.getUint8(i + 2);
        final light = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 256;
        final k = math.min((light * count).floor(), count - 1);
        n[k]++;
        red[k] += r;
        green[k] += g;
        blue[k] += b;
      }
      final top = n.reduce(math.max);
      if (top == 0) return null;
      return PhotoTones(
        [for (final v in n) v / top],
        [
          for (var k = 0; k < count; k++)
            n[k] == 0
                ? Colors.transparent
                : Color.fromARGB(255, red[k] ~/ n[k], green[k] ~/ n[k], blue[k] ~/ n[k]),
        ],
      );
    } catch (_) {
      return null;
    }
  }
}

/// Bars that rise from left to right, over the real colours of the photo.
class PhotoTonesChart extends StatelessWidget {
  final PhotoTones tones;
  final double height;
  final Color color;
  final TextStyle? labelStyle;

  const PhotoTonesChart({
    super.key,
    required this.tones,
    required this.color,
    this.height = 84,
    this.labelStyle,
  });

  @override
  Widget build(BuildContext context) {
    final small = labelStyle ?? context.type.bodySmall;
    return Semantics(
      label: 'Répartition de la lumière dans la photo, du sombre au clair',
      child: ExcludeSemantics(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            TweenAnimationBuilder<double>(
              tween: Tween(begin: 0, end: 1),
              duration: context.still ? Duration.zero : const Duration(milliseconds: 1100),
              builder: (context, t, _) => CustomPaint(
                size: Size.fromHeight(height),
                painter: _TonesPainter(tones, t, color),
              ),
            ),
            const SizedBox(height: 6),
            Row(
              children: [
                Text('Sombre', style: small),
                const Spacer(),
                Text('Clair', style: small),
              ],
            ),
          ],
        ),
      ),
    );
  }
}

class _TonesPainter extends CustomPainter {
  final PhotoTones tones;
  final double t;
  final Color color;

  const _TonesPainter(this.tones, this.t, this.color);

  @override
  void paint(Canvas canvas, Size size) {
    const strip = 8.0;
    const gap = 6.0;
    final n = tones.levels.length;
    final step = size.width / n;
    final base = size.height - strip - gap;
    final bar = Paint()..color = color;
    final tint = Paint();

    canvas
      ..save()
      ..clipRRect(
        RRect.fromRectAndRadius(
          Rect.fromLTWH(0, size.height - strip, size.width, strip),
          const Radius.circular(strip / 2),
        ),
      )
      ..drawRect(Offset.zero & size, tint..color = color.withValues(alpha: 0.15));
    for (var i = 0; i < n; i++) {
      final shown = ((t * 1.6) - i / n * 0.6).clamp(0.0, 1.0);
      final tone = tones.colors[i];
      if (tone.a == 0) continue;
      canvas.drawRect(
        Rect.fromLTWH(i * step, size.height - strip, step + 0.5, strip),
        tint..color = tone.withValues(alpha: shown),
      );
    }
    canvas.restore();

    for (var i = 0; i < n; i++) {
      if (tones.levels[i] == 0) continue;
      final local = ((t * 1.6) - i / n * 0.6).clamp(0.0, 1.0);
      final h = math.max(2.0, base * tones.levels[i] * OliveMotion.settle.transform(local));
      canvas.drawRRect(
        RRect.fromRectAndCorners(
          Rect.fromLTWH(i * step + 1, base - h, step - 2, h),
          topLeft: const Radius.circular(3),
          topRight: const Radius.circular(3),
        ),
        bar,
      );
    }
  }

  @override
  bool shouldRepaint(_TonesPainter old) => old.t != t || old.tones != tones || old.color != color;
}

/// The model at work: light crosses the layers of a network. It is a drawing
/// that says "work in progress"; it shows no figure because none exists yet.
class NetworkFlow extends StatefulWidget {
  final double height;

  const NetworkFlow({super.key, this.height = 120});

  @override
  State<NetworkFlow> createState() => _NetworkFlowState();
}

class _NetworkFlowState extends State<NetworkFlow> with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 2600),
  );

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (context.still) {
      _controller
        ..stop()
        ..value = 0.35;
    } else if (!_controller.isAnimating) {
      _controller.repeat();
    }
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Semantics(
      label: 'Analyse en cours',
      child: RepaintBoundary(
        child: CustomPaint(
          size: Size.fromHeight(widget.height),
          painter: _NetworkPainter(_controller, context.c),
        ),
      ),
    );
  }
}

class _NetworkPainter extends CustomPainter {
  final Animation<double> time;

  final OlivePalette c;

  _NetworkPainter(this.time, this.c) : super(repaint: time);

  static const _layers = [4, 6, 6, 5, 3];

  @override
  void paint(Canvas canvas, Size size) {
    const r = 5.0;
    final last = _layers.length - 1;
    Offset node(int l, int i) {
      final n = _layers[l];
      final step = (size.height - 2 * r - 4) / 5;
      return Offset(
        r + 4 + (size.width - 2 * r - 8) * l / last,
        size.height / 2 + (i - (n - 1) / 2) * step,
      );
    }

    final edge = Paint()
      ..color = c.ink.withValues(alpha: 0.09)
      ..strokeWidth = 1;
    for (var l = 0; l < last; l++) {
      for (var a = 0; a < _layers[l]; a++) {
        for (var b = 0; b < _layers[l + 1]; b++) {
          canvas.drawLine(node(l, a), node(l + 1, b), edge);
        }
      }
    }

    final glow = List.generate(_layers.length, (_) => 0.0);
    final beam = Paint()
      ..strokeWidth = 2.2
      ..strokeCap = StrokeCap.round;

    for (final shift in const [0.0, 0.5]) {
      // The wave runs a little past both ends so that the loop has no jump.
      final head = ((time.value + shift) % 1) * (last + 1.6) - 0.6;
      for (var l = 0; l <= last; l++) {
        glow[l] = math.max(glow[l], (1 - (head - l).abs() / 0.6).clamp(0.0, 1.0));
      }
      for (var l = 0; l < last; l++) {
        final to = (head - l).clamp(0.0, 1.0);
        final from = (head - l - 0.45).clamp(0.0, 1.0);
        if (to <= from) continue;
        for (var a = 0; a < _layers[l]; a++) {
          for (var b = 0; b < _layers[l + 1]; b++) {
            // The same third of the links is always used: a path, not noise.
            if ((a * 5 + b * 3 + l) % 3 != 0) continue;
            final p = node(l, a);
            final q = node(l + 1, b);
            final s = Offset.lerp(p, q, from)!;
            final e = Offset.lerp(p, q, to)!;
            if ((e - s).distance < 0.5) continue;
            beam.shader = ui.Gradient.linear(s, e, [
              c.accent.withValues(alpha: 0),
              c.accent,
            ]);
            canvas.drawLine(s, e, beam);
          }
        }
      }
    }

    final fill = Paint();
    for (var l = 0; l <= last; l++) {
      for (var i = 0; i < _layers[l]; i++) {
        final p = node(l, i);
        if (glow[l] > 0) {
          canvas.drawCircle(
            p,
            r + 5 * glow[l],
            fill..color = c.accent.withValues(alpha: 0.28 * glow[l]),
          );
        }
        canvas.drawCircle(
            p,
            r,
            fill..color = Color.lerp(Color.lerp(c.bgBottom, c.ink2, 0.45)!, c.primary, glow[l])!,
          );
      }
    }
  }

  @override
  bool shouldRepaint(_NetworkPainter old) => old.time != time || old.c != c;
}

/// One line of a bar chart: name, bar, value. The bar grows once and then
/// follows its value.
class BarLine extends StatelessWidget {
  final String label;
  final String value;
  final double fraction;
  final Color? color;
  final int index;

  const BarLine({
    super.key,
    required this.label,
    required this.value,
    required this.fraction,
    this.color,
    this.index = 0,
  });

  @override
  Widget build(BuildContext context) {
    final text = context.type;
    final wait = math.min(index, 6) * 70;
    final total = 700 + wait;
    return MergeSemantics(
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 7),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Row(
              children: [
                Expanded(child: Text(label, style: text.bodySmall?.copyWith(color: context.c.ink))),
                const SizedBox(width: 12),
                Text(
                  value,
                  style: text.titleMedium?.copyWith(
                    fontSize: 14,
                    fontFeatures: const [FontFeature.tabularFigures()],
                  ),
                ),
              ],
            ),
            const SizedBox(height: 6),
            TweenAnimationBuilder<double>(
              tween: Tween(begin: 0, end: fraction.clamp(0.0, 1.0)),
              duration: context.still ? Duration.zero : Duration(milliseconds: total),
              curve: Interval(wait / total, 1, curve: OliveMotion.settle),
              builder: (context, t, _) => CustomPaint(
                size: const Size.fromHeight(6),
                painter: _BarPainter(t, color ?? context.c.primary, context.c.line),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _BarPainter extends CustomPainter {
  final double value;
  final Color color;

  final Color track;

  const _BarPainter(this.value, this.color, this.track);

  @override
  void paint(Canvas canvas, Size size) {
    const radius = Radius.circular(4);
    canvas.drawRRect(
      RRect.fromRectAndRadius(Offset.zero & size, radius),
      Paint()..color = track,
    );
    if (value <= 0) return;
    canvas.drawRRect(
      RRect.fromRectAndRadius(Offset.zero & Size(size.width * value, size.height), radius),
      Paint()..color = color,
    );
  }

  @override
  bool shouldRepaint(_BarPainter old) => old.value != value || old.color != color;
}

/// How a total is shared: one bar cut in parts, and its legend with counts.
class SplitBar extends StatelessWidget {
  final List<(String label, int count, Color color)> parts;

  const SplitBar({super.key, required this.parts});

  @override
  Widget build(BuildContext context) {
    final shown = parts.where((p) => p.$2 > 0).toList();
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        TweenAnimationBuilder<double>(
          tween: Tween(begin: 0, end: 1),
          duration: context.still ? Duration.zero : const Duration(milliseconds: 800),
          curve: OliveMotion.settle,
          builder: (context, t, _) => CustomPaint(
            size: const Size.fromHeight(10),
            painter: _SplitPainter(shown, t, context.c.line),
          ),
        ),
        const SizedBox(height: 14),
        Wrap(
          spacing: 18,
          runSpacing: 8,
          children: [
            for (final (label, count, color) in shown)
              Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Container(
                    width: 8,
                    height: 8,
                    decoration: BoxDecoration(color: color, shape: BoxShape.circle),
                  ),
                  const SizedBox(width: 7),
                  Text('$count $label', style: context.type.bodySmall),
                ],
              ),
          ],
        ),
      ],
    );
  }
}

class _SplitPainter extends CustomPainter {
  final List<(String, int, Color)> parts;
  final double t;
  final Color track;

  const _SplitPainter(this.parts, this.t, this.track);

  @override
  void paint(Canvas canvas, Size size) {
    const gap = 3.0;
    final radius = Radius.circular(size.height / 2);
    canvas
      ..save()
      ..clipRRect(RRect.fromRectAndRadius(Offset.zero & size, radius));
    if (t < 1) canvas.drawRect(Offset.zero & size, Paint()..color = track);
    final total = parts.fold<int>(0, (sum, p) => sum + p.$2);
    final free = size.width - gap * (parts.length - 1);
    var x = 0.0;
    for (final (_, count, color) in parts) {
      final w = free * count / total * t;
      canvas.drawRect(Rect.fromLTWH(x, 0, w, size.height), Paint()..color = color);
      x += w + gap;
    }
    canvas.restore();
  }

  @override
  bool shouldRepaint(_SplitPainter old) => true;
}

/// A quiet halo around what is happening now.
class Pulse extends StatefulWidget {
  final Widget child;
  final bool active;

  const Pulse({super.key, required this.child, this.active = true});

  @override
  State<Pulse> createState() => _PulseState();
}

class _PulseState extends State<Pulse> with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 1500),
  );

  void _sync() {
    if (widget.active && !context.still) {
      if (!_controller.isAnimating) _controller.repeat();
    } else {
      _controller
        ..stop()
        ..value = 0;
    }
  }

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _sync();
  }

  @override
  void didUpdateWidget(Pulse old) {
    super.didUpdateWidget(old);
    if (old.active != widget.active) _sync();
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return CustomPaint(
      painter: _PulsePainter(_controller, context.c.accent, widget.active),
      child: widget.child,
    );
  }
}

class _PulsePainter extends CustomPainter {
  final Animation<double> time;
  final Color color;
  final bool active;

  _PulsePainter(this.time, this.color, this.active) : super(repaint: time);

  @override
  void paint(Canvas canvas, Size size) {
    if (!active) return;
    final t = Curves.easeOut.transform(time.value);
    canvas.drawCircle(
      size.center(Offset.zero),
      size.shortestSide / 2 + 10 * t,
      Paint()..color = color.withValues(alpha: 0.5 * (1 - t)),
    );
  }

  @override
  bool shouldRepaint(_PulsePainter old) =>
      old.time != time || old.color != color || old.active != active;
}
