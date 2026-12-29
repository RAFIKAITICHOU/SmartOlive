import 'dart:math' as math;
import 'dart:ui' as ui;

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../theme/app_theme.dart';
import '../theme/theme_controller.dart';
import 'grove.dart';
import 'smart_olive_logo.dart';

/// Page margins. The upper and lower ones clear the header and the floating
/// bar, under which the page scrolls.
EdgeInsets pagePadding(BuildContext context, {double extraBottom = 0}) {
  final safe = MediaQuery.paddingOf(context);
  return EdgeInsets.fromLTRB(20, safe.top + 8, 20, safe.bottom + 24 + extraBottom);
}

DateTime? _localDate(String? iso) => iso == null ? null : DateTime.tryParse(iso)?.toLocal();

int _daysAgo(DateTime date) {
  final now = DateTime.now();
  return DateTime(now.year, now.month, now.day)
      .difference(DateTime(date.year, date.month, date.day))
      .inDays;
}

/// "Aujourd'hui", "Hier" or "Plus tôt": the headings of a list by date.
String dayGroupFr(String? iso) {
  final date = _localDate(iso);
  if (date == null) return 'Plus tôt';
  return switch (_daysAgo(date)) { <= 0 => 'Aujourd\'hui', 1 => 'Hier', _ => 'Plus tôt' };
}

/// "14:05" today, "hier à 09:12", "le 24/12 à 18:30".
String? dateLabelFr(String? iso) {
  final date = _localDate(iso);
  if (date == null) return null;
  String two(int v) => v.toString().padLeft(2, '0');
  final time = '${two(date.hour)}:${two(date.minute)}';
  return switch (_daysAgo(date)) {
    <= 0 => time,
    1 => 'hier à $time',
    _ => 'le ${two(date.day)}/${two(date.month)} à $time',
  };
}

String percentFr(double value) => '${(value * 100).toStringAsFixed(0)} %';

/// The French name alone: "Œil de paon (Peacock Spot)" becomes "Œil de paon".
String diseaseNameFr(String? code) => diseaseLabelFr(code).split(' (').first;

/// Look of a diagnosis status. The codes themselves are not changed.
/// Colour speaks only when something is certain, doubtful or wrong.
class StatusLook {
  final String label;
  final Color color;
  final IconData icon;

  const StatusLook(this.label, this.color, this.icon);

  static StatusLook of(BuildContext context, String status) {
    final c = context.c;
    switch (status) {
      case 'CONFIRMED':
        return StatusLook('Confirmé', c.primary, Icons.verified_rounded);
      case 'COMPLETED':
        return StatusLook('Provisoire', c.ink2, Icons.schedule_rounded);
      case 'ABSTAINED':
        return StatusLook('Incertain', c.warning, Icons.help_outline_rounded);
      case 'FAILED':
        return StatusLook('Échec', c.danger, Icons.error_outline_rounded);
      case 'INVALID_IMAGE':
        return StatusLook('Image refusée', c.danger, Icons.hide_image_outlined);
      case 'PENDING':
      case 'PROCESSING':
        return StatusLook('En analyse', c.ink2, Icons.autorenew_rounded);
      default:
        return StatusLook(status, c.ink2, Icons.info_outline_rounded);
    }
  }
}

/// Moves a page into place once. Glass is never faded: it would lose its blur.
class Arrive extends StatelessWidget {
  final Offset from;
  final Widget child;

  const Arrive({super.key, this.from = const Offset(0, 20), required this.child});

  @override
  Widget build(BuildContext context) {
    if (context.still) return child;
    return TweenAnimationBuilder<double>(
      tween: Tween(begin: 1, end: 0),
      duration: OliveMotion.enter,
      curve: OliveMotion.settle,
      child: child,
      builder: (context, t, child) => Transform.translate(offset: from * t, child: child),
    );
  }
}

/// Title of a part of a page.
class SectionTitle extends StatelessWidget {
  final String text;
  final Widget? trailing;
  final double top;

  /// Over a pane the title lines up with its rounded corner; in a sheet, with
  /// what follows.
  final double inset;

  const SectionTitle(this.text, {super.key, this.trailing, this.top = 24, this.inset = 4});

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: EdgeInsets.fromLTRB(inset, top, inset, 10),
      child: Row(
        children: [
          Expanded(child: Text(text, style: context.type.titleMedium)),
          if (trailing != null) trailing!,
        ],
      ),
    );
  }
}

/// Rows that belong together, on one pane, parted by hairlines.
class GlassGroup extends StatelessWidget {
  final List<Widget> children;

  /// Where the hairline starts, so that it lines up with the text.
  final double indent;

  const GlassGroup({super.key, required this.children, this.indent = 76});

  @override
  Widget build(BuildContext context) {
    return Glass(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          for (final (i, child) in children.indexed) ...[
            if (i > 0)
              Container(
                height: 1,
                margin: EdgeInsets.only(left: indent, right: 16),
                color: context.c.line,
              ),
            child,
          ],
        ],
      ),
    );
  }
}

/// One row: something to look at, a title, a line of detail, an end.
class GlassRow extends StatelessWidget {
  final Widget? leading;
  final String title;
  final Widget? detail;
  final Widget? trailing;
  final VoidCallback? onTap;

  const GlassRow({
    super.key,
    this.leading,
    required this.title,
    this.detail,
    this.trailing,
    this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return Pressable(
      onTap: onTap,
      tint: true,
      child: ConstrainedBox(
        constraints: const BoxConstraints(minHeight: 76),
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 12),
          child: Row(
            children: [
              if (leading != null) ...[
                SizedBox(width: 48, child: Center(child: leading)),
                const SizedBox(width: 12),
              ],
              Expanded(
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(title, style: context.type.titleMedium),
                    if (detail != null) ...[const SizedBox(height: 3), detail!],
                  ],
                ),
              ),
              if (trailing != null) ...[const SizedBox(width: 12), trailing!],
            ],
          ),
        ),
      ),
    );
  }
}

/// Answers on the way down, not on release.
class Pressable extends StatefulWidget {
  final Widget child;
  final VoidCallback? onTap;

  /// Darkens the surface instead of shrinking it: for rows inside a pane.
  final bool tint;
  final String? label;

  const Pressable({
    super.key,
    required this.child,
    required this.onTap,
    this.tint = false,
    this.label,
  });

  @override
  State<Pressable> createState() => _PressableState();
}

class _PressableState extends State<Pressable> {
  bool _down = false;

  void _press(bool value) {
    if (_down != value) setState(() => _down = value);
  }

  @override
  Widget build(BuildContext context) {
    if (widget.onTap == null) return widget.child;
    return Semantics(
      button: true,
      label: widget.label,
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTapDown: (_) => _press(true),
        onTapUp: (_) => _press(false),
        onTapCancel: () => _press(false),
        onTap: widget.onTap,
        child: widget.tint
            ? AnimatedContainer(
                duration: OliveMotion.press,
                color: context.c.ink.withValues(alpha: _down ? 0.07 : 0),
                child: widget.child,
              )
            : AnimatedScale(
                scale: _down ? 0.96 : 1,
                duration: OliveMotion.press,
                curve: Curves.easeOut,
                child: widget.child,
              ),
      ),
    );
  }
}

/// A status in words, with its colour and its icon.
class StatusText extends StatelessWidget {
  final StatusLook look;
  final String? date;

  const StatusText(this.look, {super.key, this.date});

  @override
  Widget build(BuildContext context) {
    final small = context.type.bodySmall;
    return Text.rich(
      TextSpan(
        children: [
          TextSpan(
            text: look.label,
            style: small?.copyWith(color: look.color, fontWeight: FontWeight.w600),
          ),
          if (date != null) TextSpan(text: ', $date'),
        ],
      ),
      style: small,
    );
  }
}

class InitialsAvatar extends StatelessWidget {
  final String name;
  final double size;
  final bool muted;

  const InitialsAvatar({super.key, required this.name, this.size = 44, this.muted = false});

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    final words = name.trim().split(RegExp(r'\s+')).where((w) => w.isNotEmpty).toList();
    final initials = words.isEmpty
        ? '?'
        : (words.first.characters.first + (words.length > 1 ? words.last.characters.first : ''))
            .toUpperCase();
    return Container(
      width: size,
      height: size,
      alignment: Alignment.center,
      decoration: BoxDecoration(
        color: muted ? c.line : c.primary.withValues(alpha: 0.16),
        shape: BoxShape.circle,
      ),
      child: ExcludeSemantics(
        child: Text(
          initials,
          textScaler: TextScaler.noScaling,
          style: context.type.titleMedium?.copyWith(
            fontSize: size * 0.34,
            color: muted ? c.ink2 : c.primary,
          ),
        ),
      ),
    );
  }
}

/// Confidence shown as a ring that fills once.
class ConfidenceRing extends StatelessWidget {
  final double value;
  final Color color;
  final double size;

  const ConfidenceRing({super.key, required this.value, required this.color, this.size = 48});

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    final target = value.clamp(0.0, 1.0);
    final large = size > 60;
    return Semantics(
      label: 'Confiance ${percentFr(target)}',
      child: ExcludeSemantics(
        child: TweenAnimationBuilder<double>(
          tween: Tween(begin: 0, end: target),
          duration: context.still ? Duration.zero : const Duration(milliseconds: 1000),
          curve: OliveMotion.settle,
          builder: (context, t, _) => CustomPaint(
            painter: _RingPainter(t, color, c.line, large ? size * 0.07 : 4),
            child: SizedBox.square(
              dimension: size,
              child: Center(
                child: Text(
                  percentFr(t),
                  textScaler: TextScaler.noScaling,
                  style: context.type.titleLarge?.copyWith(
                    fontSize: large ? size * 0.24 : 13,
                    letterSpacing: large ? -1.2 : -0.2,
                    fontFeatures: const [FontFeature.tabularFigures()],
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _RingPainter extends CustomPainter {
  final double value;
  final Color color;
  final Color track;
  final double stroke;

  const _RingPainter(this.value, this.color, this.track, this.stroke);

  @override
  void paint(Canvas canvas, Size size) {
    final rect = (Offset.zero & size).deflate(stroke / 2);
    final paint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = stroke
      ..strokeCap = StrokeCap.round;
    canvas.drawArc(rect, 0, math.pi * 2, false, paint..color = track);
    if (value > 0) {
      canvas.drawArc(rect, -math.pi / 2, math.pi * 2 * value, false, paint..color = color);
    }
  }

  @override
  bool shouldRepaint(_RingPainter old) =>
      old.value != value || old.color != color || old.track != track;
}

enum NoteTone { quiet, success, warning, danger }

/// A sentence that matters. No box: the icon and the colour are enough.
class Note extends StatelessWidget {
  final String text;
  final NoteTone tone;

  const Note(this.text, {super.key, this.tone = NoteTone.quiet});

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    final (color, icon) = switch (tone) {
      NoteTone.quiet => (c.ink2, Icons.info_outline_rounded),
      NoteTone.success => (c.primary, Icons.check_circle_outline_rounded),
      NoteTone.warning => (c.warning, Icons.schedule_rounded),
      NoteTone.danger => (c.danger, Icons.error_outline_rounded),
    };
    return Semantics(
      liveRegion: true,
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Icon(icon, size: 20, color: color),
          const SizedBox(width: 10),
          Expanded(
            child: Text(
              text,
              style: context.type.bodySmall?.copyWith(
                height: 1.45,
                color: tone == NoteTone.quiet ? c.ink2 : color,
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// The one main action of a page. Keeps its size while it is working.
class PrimaryButton extends StatelessWidget {
  final String label;
  final IconData? icon;
  final bool busy;

  /// A second, quieter action on the same page.
  final bool quiet;
  final VoidCallback? onPressed;

  const PrimaryButton({
    super.key,
    required this.label,
    this.icon,
    this.busy = false,
    this.quiet = false,
    required this.onPressed,
  });

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    final enabled = onPressed != null || busy;
    final fill = quiet
        ? c.primary.withValues(alpha: 0.13)
        : enabled
            ? c.primary
            : c.line;
    final ink = quiet
        ? c.primary
        : enabled
            ? c.onPrimary
            : c.ink2;
    final face = AnimatedContainer(
      duration: OliveMotion.quick,
      constraints: BoxConstraints(minHeight: quiet ? 48 : 56),
      padding: const EdgeInsets.symmetric(horizontal: 22, vertical: 12),
      decoration: BoxDecoration(color: fill, borderRadius: BorderRadius.circular(28)),
      child: Center(
        widthFactor: 1,
        heightFactor: 1,
        child: AnimatedSwitcher(
          duration: OliveMotion.quick,
          child: busy
              ? SizedBox.square(
                  key: const ValueKey('busy'),
                  dimension: 22,
                  child: CircularProgressIndicator(strokeWidth: 2.4, color: ink),
                )
              : Row(
                  key: ValueKey(label),
                  mainAxisSize: MainAxisSize.min,
                  mainAxisAlignment: MainAxisAlignment.center,
                  children: [
                    if (icon != null) ...[
                      Icon(icon, size: 20, color: ink),
                      const SizedBox(width: 9),
                    ],
                    Flexible(
                      child: Text(
                        label,
                        textAlign: TextAlign.center,
                        style: context.type.labelLarge?.copyWith(color: ink),
                      ),
                    ),
                  ],
                ),
        ),
      ),
    );
    if (onPressed == null) return Semantics(button: true, enabled: false, child: face);
    return Pressable(onTap: onPressed, child: face);
  }
}

/// Two to four choices side by side. The thumb slides to the chosen one and
/// can change direction at any moment.
class Segmented<T> extends StatelessWidget {
  final List<(T value, String label)> options;
  final T selected;
  final ValueChanged<T> onChanged;

  const Segmented({
    super.key,
    required this.options,
    required this.selected,
    required this.onChanged,
  });

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    final index = options.indexWhere((o) => o.$1 == selected);
    return Container(
      height: 48,
      padding: const EdgeInsets.all(4),
      decoration: BoxDecoration(color: c.line, borderRadius: BorderRadius.circular(24)),
      child: Stack(
        children: [
          if (index >= 0)
            AnimatedAlign(
              duration: context.still ? Duration.zero : OliveMotion.move,
              curve: OliveMotion.settle,
              alignment: Alignment(-1 + 2 * index / (options.length - 1), 0),
              child: FractionallySizedBox(
                widthFactor: 1 / options.length,
                heightFactor: 1,
                child: DecoratedBox(
                  decoration: BoxDecoration(
                    color: c.primary,
                    borderRadius: BorderRadius.circular(20),
                  ),
                ),
              ),
            ),
          Row(
            children: [
              for (final (value, label) in options)
                Expanded(
                  child: Semantics(
                    button: true,
                    selected: value == selected,
                    child: GestureDetector(
                      behavior: HitTestBehavior.opaque,
                      onTap: () {
                        HapticFeedback.selectionClick();
                        onChanged(value);
                      },
                      child: Center(
                        child: Padding(
                          padding: const EdgeInsets.symmetric(horizontal: 4),
                          child: FittedBox(
                            fit: BoxFit.scaleDown,
                            child: AnimatedDefaultTextStyle(
                              duration: OliveMotion.quick,
                              style: context.type.bodySmall!.copyWith(
                                fontWeight: FontWeight.w600,
                                color: value == selected ? c.onPrimary : c.ink,
                              ),
                              child: Text(label, maxLines: 1),
                            ),
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
            ],
          ),
        ],
      ),
    );
  }
}

/// A row that can be chosen among others.
class ChoiceRow extends StatelessWidget {
  final String label;
  final String? detail;
  final bool selected;
  final VoidCallback onTap;

  const ChoiceRow({
    super.key,
    required this.label,
    this.detail,
    required this.selected,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    return Semantics(
      selected: selected,
      child: Pressable(
        tint: true,
        onTap: () {
          HapticFeedback.selectionClick();
          onTap();
        },
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 15),
          child: Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(label, style: context.type.titleMedium),
                    if (detail != null) ...[
                      const SizedBox(height: 2),
                      Text(detail!, style: context.type.bodySmall),
                    ],
                  ],
                ),
              ),
              AnimatedContainer(
                duration: OliveMotion.quick,
                width: 24,
                height: 24,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  color: selected ? c.primary : Colors.transparent,
                  border: Border.all(
                    width: 2,
                    color: selected ? c.primary : c.ink2.withValues(alpha: 0.5),
                  ),
                ),
                child: AnimatedScale(
                  scale: selected ? 1 : 0,
                  duration: OliveMotion.quick,
                  child: Icon(Icons.check_rounded, size: 15, color: c.onPrimary),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// Rows of a sheet: a flat pane, because the sheet is already glass.
class SheetGroup extends StatelessWidget {
  final List<Widget> children;

  const SheetGroup({super.key, required this.children});

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    return ClipRRect(
      borderRadius: BorderRadius.circular(OliveRadius.control),
      child: ColoredBox(
        color: c.field,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            for (final (i, child) in children.indexed) ...[
              if (i > 0)
                Container(
                  height: 1,
                  margin: const EdgeInsets.symmetric(horizontal: 18),
                  color: c.line,
                ),
              child,
            ],
          ],
        ),
      ),
    );
  }
}

/// Glass sheet that comes from the bottom edge, follows the finger and stays
/// above the keyboard.
Future<T?> showOliveSheet<T>({
  required BuildContext context,
  String? title,
  String? subtitle,
  required WidgetBuilder builder,
}) {
  return showModalBottomSheet<T>(
    context: context,
    isScrollControlled: true,
    useSafeArea: true,
    elevation: 0,
    backgroundColor: Colors.transparent,
    barrierColor: const Color(0x66081009),
    constraints: const BoxConstraints(maxWidth: 640),
    builder: (ctx) {
      final c = ctx.c;
      const shape = BorderRadius.vertical(top: Radius.circular(32));
      return ClipRRect(
        borderRadius: shape,
        child: BackdropFilter(
          filter: ui.ImageFilter.blur(sigmaX: 28, sigmaY: 28),
          child: DecoratedBox(
            decoration: BoxDecoration(
              color: c.sheet,
              borderRadius: shape,
              border: Border(top: BorderSide(color: c.rimHi)),
            ),
            child: Padding(
              padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(ctx).bottom),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Center(
                    child: Container(
                      width: 40,
                      height: 5,
                      margin: const EdgeInsets.only(top: 12, bottom: 16),
                      decoration: BoxDecoration(
                        color: c.ink2.withValues(alpha: 0.4),
                        borderRadius: BorderRadius.circular(3),
                      ),
                    ),
                  ),
                  Flexible(
                    child: SingleChildScrollView(
                      padding: EdgeInsets.fromLTRB(
                        20,
                        0,
                        20,
                        MediaQuery.paddingOf(ctx).bottom + 20,
                      ),
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: [
                          if (title != null) Text(title, style: ctx.type.titleLarge),
                          if (subtitle != null) ...[
                            const SizedBox(height: 4),
                            Text(subtitle, style: ctx.type.bodySmall),
                          ],
                          if (title != null) const SizedBox(height: 20),
                          builder(ctx),
                        ],
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      );
    },
  );
}

/// A page with nothing to list: it says what will appear, and when.
class EmptyState extends StatelessWidget {
  final String title;
  final String message;

  const EmptyState({super.key, required this.title, required this.message});

  @override
  Widget build(BuildContext context) => _Message(title: title, message: message);
}

class ErrorState extends StatelessWidget {
  final String message;
  final VoidCallback onRetry;

  const ErrorState({super.key, required this.message, required this.onRetry});

  @override
  Widget build(BuildContext context) => _Message(
        title: 'Chargement impossible',
        message: message,
        action: PrimaryButton(label: 'Réessayer', onPressed: onRetry),
      );
}

class _Message extends StatelessWidget {
  final String title;
  final String message;
  final Widget? action;

  const _Message({required this.title, required this.message, this.action});

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(
      builder: (context, box) {
        final padding = pagePadding(context);
        return SingleChildScrollView(
          physics: const AlwaysScrollableScrollPhysics(),
          padding: padding,
          child: ConstrainedBox(
            constraints: BoxConstraints(minHeight: math.max(0, box.maxHeight - padding.vertical)),
            child: Center(
              child: Glass(
                padding: const EdgeInsets.fromLTRB(28, 32, 28, 28),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    const SmartOliveLogo(size: 72, animate: true),
                    const SizedBox(height: 20),
                    Text(title, textAlign: TextAlign.center, style: context.type.titleLarge),
                    const SizedBox(height: 8),
                    Text(
                      message,
                      textAlign: TextAlign.center,
                      style: context.type.bodyMedium?.copyWith(color: context.c.ink2),
                    ),
                    if (action != null) ...[const SizedBox(height: 24), action!],
                  ],
                ),
              ),
            ),
          ),
        );
      },
    );
  }
}

/// First loading of a page: the logo, alive.
class LoadingState extends StatelessWidget {
  const LoadingState({super.key});

  @override
  Widget build(BuildContext context) {
    return Center(
      // Appears only if the wait is noticeable, so fast answers do not flash.
      child: TweenAnimationBuilder<double>(
        tween: Tween(begin: 0, end: 1),
        duration: const Duration(milliseconds: 480),
        curve: const Interval(0.45, 1, curve: Curves.easeOut),
        builder: (context, t, child) => Opacity(opacity: t, child: child),
        child: const SmartOliveLogo(size: 72, breathing: true),
      ),
    );
  }
}

/// Goes from day to dusk and back.
class ThemeButton extends ConsumerWidget {
  const ThemeButton({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    return IconButton(
      tooltip: dark ? 'Passer au thème clair' : 'Passer au thème sombre',
      color: context.c.ink,
      onPressed: () {
        HapticFeedback.selectionClick();
        ref.read(themeModeProvider.notifier).choose(dark ? ThemeMode.light : ThemeMode.dark);
      },
      icon: AnimatedSwitcher(
        duration: OliveMotion.move,
        transitionBuilder: (child, t) => RotationTransition(
          turns: Tween(begin: 0.75, end: 1.0).animate(t),
          child: FadeTransition(opacity: t, child: child),
        ),
        child: Icon(
          dark ? Icons.light_mode_outlined : Icons.dark_mode_outlined,
          key: ValueKey(dark),
        ),
      ),
    );
  }
}

/// Light, dark, or as the phone.
class ThemeChoice extends ConsumerWidget {
  const ThemeChoice({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return Segmented<ThemeMode>(
      options: const [
        (ThemeMode.light, 'Clair'),
        (ThemeMode.dark, 'Sombre'),
        (ThemeMode.system, 'Automatique'),
      ],
      selected: ref.watch(themeModeProvider),
      onChanged: (mode) => ref.read(themeModeProvider.notifier).choose(mode),
    );
  }
}
