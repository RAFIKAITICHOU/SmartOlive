import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/grove.dart';
import '../../../core/widgets/ui_kit.dart';
import '../data/alert_repository.dart';

class AlertsScreen extends ConsumerStatefulWidget {
  const AlertsScreen({super.key});

  @override
  ConsumerState<AlertsScreen> createState() => _AlertsScreenState();
}

class _AlertsScreenState extends ConsumerState<AlertsScreen> {
  List<AlertModel> _alerts = [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _refresh();
  }

  Future<void> _refresh() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final list = await ref.read(alertRepositoryProvider).listAlerts();
      setState(() => _alerts = list);
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _acknowledge(AlertModel a) async {
    await ref.read(alertRepositoryProvider).acknowledge(a.id);
    await _refresh();
  }

  @override
  Widget build(BuildContext context) {
    final waiting = _alerts.where((a) => a.status != 'ACKNOWLEDGED').toList();
    final seen = _alerts.where((a) => a.status == 'ACKNOWLEDGED').toList();

    return RefreshIndicator(
      onRefresh: _refresh,
      edgeOffset: MediaQuery.paddingOf(context).top,
      child: _loading
          ? const LoadingState()
          : _error != null
              ? ErrorState(message: _error!, onRetry: _refresh)
              : _alerts.isEmpty
                  ? const EmptyState(
                      title: 'Aucune alerte active',
                      message:
                          'Les alertes apparaissent uniquement après confirmation par un agronome.',
                    )
                  : ListView(
                      physics: const AlwaysScrollableScrollPhysics(),
                      padding: pagePadding(context),
                      children: [
                        for (final a in waiting)
                          Padding(
                            key: ValueKey(a.id),
                            padding: const EdgeInsets.only(bottom: 16),
                            child: _AlertPane(alert: a, onAcknowledge: () => _acknowledge(a)),
                          ),
                        if (seen.isNotEmpty) ...[
                          SectionTitle('Déjà vues', top: waiting.isEmpty ? 0 : 12),
                          GlassGroup(
                            children: [
                              for (final a in seen)
                                GlassRow(
                                  leading: _Gauge(alert: a),
                                  title: diseaseNameFr(a.disease),
                                  detail: _PriorityText(alert: a),
                                  trailing: Icon(
                                    Icons.check_rounded,
                                    color: context.c.primary,
                                    semanticLabel: 'Réception confirmée',
                                  ),
                                ),
                            ],
                          ),
                        ],
                      ],
                    ),
    );
  }
}

/// Name, colour and number of bars of a priority level.
(String, Color, int) _priorityLook(BuildContext context, String level) {
  final c = context.c;
  switch (level.toUpperCase()) {
    case 'CRITICAL':
      return ('critique', c.danger, 4);
    case 'HIGH':
      return ('élevée', c.warning, 3);
    case 'MEDIUM':
      return ('modérée', c.primary, 2);
    case 'LOW':
      return ('faible', c.primary, 1);
    default:
      return (level, c.primary, 1);
  }
}

class _PriorityText extends StatelessWidget {
  final AlertModel alert;

  const _PriorityText({required this.alert});

  @override
  Widget build(BuildContext context) {
    final (label, color, _) = _priorityLook(context, alert.priorityLevel);
    return StatusText(
      StatusLook('Priorité $label', color, Icons.flag_outlined),
      date: dateLabelFr(alert.createdAt),
    );
  }
}

/// Four bars that rise with the priority.
class _Gauge extends StatelessWidget {
  final AlertModel alert;

  const _Gauge({required this.alert});

  @override
  Widget build(BuildContext context) {
    final (_, color, bars) = _priorityLook(context, alert.priorityLevel);
    return ExcludeSemantics(
      child: TweenAnimationBuilder<double>(
        tween: Tween(begin: 0, end: 1),
        duration: context.still ? Duration.zero : const Duration(milliseconds: 700),
        builder: (context, t, _) => Row(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.end,
          children: [
            for (var i = 0; i < 4; i++)
              Container(
                width: 6,
                height: 11.0 +
                    7 * i * Interval(i * 0.15, 0.55 + i * 0.15, curve: OliveMotion.settle).transform(t),
                margin: EdgeInsets.only(left: i == 0 ? 0 : 3),
                decoration: BoxDecoration(
                  color: i < bars ? color : context.c.line,
                  borderRadius: BorderRadius.circular(3),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

class _AlertPane extends StatelessWidget {
  final AlertModel alert;
  final VoidCallback onAcknowledge;

  const _AlertPane({required this.alert, required this.onAcknowledge});

  @override
  Widget build(BuildContext context) {
    final a = alert;
    final advice = a.agronomistComment;
    return Glass(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          GlassRow(
            leading: _Gauge(alert: a),
            title: diseaseNameFr(a.disease),
            detail: _PriorityText(alert: a),
          ),
          if (advice != null && advice.isNotEmpty)
            Padding(
              padding: const EdgeInsets.fromLTRB(76, 0, 20, 8),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'Conseil de l\'agronome',
                    style: context.type.bodySmall?.copyWith(fontWeight: FontWeight.w600),
                  ),
                  const SizedBox(height: 2),
                  Text(advice, style: context.type.bodyMedium),
                ],
              ),
            ),
          Padding(
            padding: const EdgeInsets.fromLTRB(12, 6, 12, 12),
            child: PrimaryButton(label: 'Accuser réception', quiet: true, onPressed: onAcknowledge),
          ),
        ],
      ),
    );
  }
}
