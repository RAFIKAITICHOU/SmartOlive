import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/charts.dart';
import '../../../core/widgets/grove.dart';
import '../../../core/widgets/ui_kit.dart';
import '../../plant_images/presentation/plant_photo.dart';
import '../data/diagnosis_repository.dart';
import '../domain/diagnosis_model.dart';

class DiagnosisHistoryScreen extends ConsumerStatefulWidget {
  const DiagnosisHistoryScreen({super.key});

  @override
  ConsumerState<DiagnosisHistoryScreen> createState() => _DiagnosisHistoryScreenState();
}

class _DiagnosisHistoryScreenState extends ConsumerState<DiagnosisHistoryScreen> {
  List<DiagnosisModel> _items = [];
  bool _loading = true;
  bool _refreshing = false;
  String? _error;
  Timer? _pendingRefreshTimer;

  @override
  void initState() {
    super.initState();
    _refresh();
  }

  @override
  void dispose() {
    _pendingRefreshTimer?.cancel();
    super.dispose();
  }

  Future<void> _refresh({bool showLoading = true}) async {
    if (_refreshing) return;
    _refreshing = true;
    if (showLoading && mounted) {
      setState(() {
        _loading = true;
        _error = null;
      });
    }
    try {
      final list = await ref.read(diagnosisRepositoryProvider).listDiagnoses();
      if (!mounted) return;
      setState(() => _items = list);
      _updatePendingRefreshTimer();
    } catch (e) {
      if (showLoading && mounted) setState(() => _error = e.toString());
    } finally {
      _refreshing = false;
      if (showLoading && mounted) setState(() => _loading = false);
    }
  }

  void _updatePendingRefreshTimer() {
    final hasPending = _items.any((item) => item.isPending);
    if (hasPending && _pendingRefreshTimer == null) {
      _pendingRefreshTimer = Timer.periodic(
        const Duration(seconds: 1),
        (_) => _refresh(showLoading: false),
      );
    } else if (!hasPending) {
      _pendingRefreshTimer?.cancel();
      _pendingRefreshTimer = null;
    }
  }

  void _showDetail(DiagnosisModel d) {
    showOliveSheet<void>(
      context: context,
      builder: (_) => DiagnosisDetailSheet(diagnosis: d),
    );
  }

  @override
  Widget build(BuildContext context) {
    return RefreshIndicator(
      onRefresh: _refresh,
      edgeOffset: MediaQuery.paddingOf(context).top,
      child: _loading
          ? const LoadingState()
          : _error != null
              ? ErrorState(message: _error!, onRetry: _refresh)
              : _items.isEmpty
                  ? const EmptyState(
                      title: 'Aucun diagnostic',
                      message:
                          'Aucun diagnostic pour le moment.\nPhotographiez un olivier dans l\'onglet Capture.',
                    )
                  : _list(context),
    );
  }

  Widget _list(BuildContext context) {
    final pending = _items.where((d) => d.isPending).toList();
    final done = _items.where((d) => !d.isPending).toList();
    final days = <String, List<DiagnosisModel>>{};
    for (final d in done) {
      days.putIfAbsent(dayGroupFr(d.createdAt), () => []).add(d);
    }

    return ListView(
      physics: const AlwaysScrollableScrollPhysics(),
      padding: pagePadding(context),
      children: [
        AnimatedSize(
          duration: OliveMotion.move,
          curve: OliveMotion.settle,
          alignment: Alignment.topCenter,
          clipBehavior: Clip.none,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              for (final d in pending)
                Padding(
                  key: ValueKey(d.id),
                  padding: const EdgeInsets.only(bottom: 16),
                  child: _RunningPane(onTap: () => _showDetail(d)),
                ),
            ],
          ),
        ),
        if (done.length > 1) _Overview(items: done),
        for (final (i, day) in days.entries.indexed) ...[
          SectionTitle(day.key, top: i == 0 && done.length < 2 && pending.isEmpty ? 0 : 28),
          GlassGroup(
            children: [
              for (final d in day.value)
                _DiagnosisRow(key: ValueKey(d.id), diagnosis: d, onTap: () => _showDetail(d)),
            ],
          ),
        ],
      ],
    );
  }
}

/// A photo being analysed: the only thing to look at until it ends.
class _RunningPane extends StatelessWidget {
  final VoidCallback onTap;

  const _RunningPane({required this.onTap});

  @override
  Widget build(BuildContext context) {
    return Pressable(
      onTap: onTap,
      child: Glass(
        padding: const EdgeInsets.fromLTRB(20, 24, 20, 20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            const NetworkFlow(height: 128),
            const SizedBox(height: 20),
            Text('Analyse de la photo', style: context.type.titleLarge),
            const SizedBox(height: 2),
            Text('Le résultat arrive dans un instant', style: context.type.bodySmall),
          ],
        ),
      ),
    );
  }
}

/// The history at a glance. Uncertain results are counted apart: no disease
/// was retained for them.
class _Overview extends StatelessWidget {
  final List<DiagnosisModel> items;

  const _Overview({required this.items});

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    int count(bool Function(DiagnosisModel) test) => items.where(test).length;
    (String, int, Color) part(String one, String many, int n, Color color) =>
        (n > 1 ? many : one, n, color);
    final confirmed = count((d) => d.isConfirmed);
    final provisional = count((d) => d.status == 'COMPLETED');
    final uncertain = count((d) => d.isAbstained);
    final other = items.length - confirmed - provisional - uncertain;

    final found = <String, int>{};
    for (final d in items) {
      final disease = d.primaryDisease;
      if (disease == null || disease.isEmpty) continue;
      if (d.isConfirmed || d.status == 'COMPLETED') found[disease] = (found[disease] ?? 0) + 1;
    }
    final ranked = found.entries.toList()
      ..sort((a, b) => b.value != a.value ? b.value.compareTo(a.value) : a.key.compareTo(b.key));

    return Glass(
      padding: const EdgeInsets.all(20),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text('${items.length} analyses', style: context.type.titleLarge),
          const SizedBox(height: 14),
          SplitBar(
            parts: [
              part('confirmée', 'confirmées', confirmed, c.primary),
              part('provisoire', 'provisoires', provisional, c.ink2.withValues(alpha: 0.55)),
              part('incertaine', 'incertaines', uncertain, c.warning),
              part('sans résultat', 'sans résultat', other, c.danger),
            ],
          ),
          // Bars only help once one disease comes back more often than another.
          if (ranked.length > 1 && ranked.first.value > ranked.last.value) ...[
            const SizedBox(height: 22),
            Text('Maladies repérées', style: context.type.titleMedium),
            const SizedBox(height: 4),
            for (final (i, e) in ranked.take(3).indexed)
              BarLine(
                key: ValueKey(e.key),
                index: i,
                label: diseaseNameFr(e.key),
                value: '${e.value}',
                fraction: e.value / ranked.first.value,
              ),
          ],
        ],
      ),
    );
  }
}

class _DiagnosisRow extends StatelessWidget {
  final DiagnosisModel diagnosis;
  final VoidCallback onTap;

  const _DiagnosisRow({super.key, required this.diagnosis, required this.onTap});

  @override
  Widget build(BuildContext context) {
    final d = diagnosis;
    final look = StatusLook.of(context, d.status);
    return GlassRow(
      onTap: onTap,
      leading: d.calibratedConfidence != null
          ? ConfidenceRing(
              value: d.calibratedConfidence!,
              color: d.isAbstained ? look.color : context.c.primary,
            )
          : Icon(look.icon, size: 28, color: look.color),
      title: diseaseNameFr(d.primaryDisease),
      detail: StatusText(look, date: dateLabelFr(d.createdAt)),
      trailing: Icon(Icons.chevron_right_rounded, color: context.c.ink2),
    );
  }
}

class DiagnosisDetailSheet extends ConsumerStatefulWidget {
  final DiagnosisModel diagnosis;

  const DiagnosisDetailSheet({super.key, required this.diagnosis});

  @override
  ConsumerState<DiagnosisDetailSheet> createState() => _DiagnosisDetailSheetState();
}

class _DiagnosisDetailSheetState extends ConsumerState<DiagnosisDetailSheet> {
  late DiagnosisModel _diagnosis;
  Timer? _refreshTimer;
  bool _refreshing = false;

  @override
  void initState() {
    super.initState();
    _diagnosis = widget.diagnosis;
    _updateRefreshTimer();
  }

  @override
  void dispose() {
    _refreshTimer?.cancel();
    super.dispose();
  }

  void _updateRefreshTimer() {
    if (_diagnosis.isPending && _refreshTimer == null) {
      _refreshTimer = Timer.periodic(const Duration(seconds: 1), (_) => _refresh());
    } else if (!_diagnosis.isPending) {
      _refreshTimer?.cancel();
      _refreshTimer = null;
    }
  }

  Future<void> _refresh() async {
    if (_refreshing || !_diagnosis.isPending) return;
    _refreshing = true;
    try {
      final updated = await ref.read(diagnosisRepositoryProvider).getDiagnosis(_diagnosis.id);
      if (!mounted) return;
      setState(() => _diagnosis = updated);
      _updateRefreshTimer();
    } catch (_) {
      // Keep the provisional details visible and retry on the next tick.
    } finally {
      _refreshing = false;
    }
  }

  @override
  Widget build(BuildContext context) {
    final d = _diagnosis;
    final c = context.c;
    final look = StatusLook.of(context, d.status);
    final tone = d.isAbstained ? look.color : c.primary;
    final small = context.type.bodySmall;

    return AnimatedSize(
      duration: OliveMotion.move,
      curve: OliveMotion.settle,
      alignment: Alignment.topCenter,
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          // A refused photo is not kept by the server.
          if (d.status != 'INVALID_IMAGE') ...[
            PlantPhoto(imageId: d.imageId),
            const SizedBox(height: 20),
          ],
          if (d.isPending) ...[
            const NetworkFlow(height: 120),
            const SizedBox(height: 20),
          ],
          Row(
            children: [
              if (!d.isPending) ...[
                d.calibratedConfidence != null
                    ? ConfidenceRing(value: d.calibratedConfidence!, color: tone, size: 80)
                    : Icon(look.icon, size: 56, color: look.color),
                const SizedBox(width: 18),
              ],
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      d.isPending ? 'Analyse de la photo' : diseaseNameFr(d.primaryDisease),
                      style: context.type.titleLarge,
                    ),
                    const SizedBox(height: 4),
                    StatusText(look, date: dateLabelFr(d.createdAt)),
                  ],
                ),
              ),
            ],
          ),
          const SizedBox(height: 28),
          _Steps(diagnosis: d),
          const SizedBox(height: 28),
          Note(
            d.provisionalWarning ??
                'Résultat IA provisoire en attente de confirmation par un agronome.',
            tone: d.isConfirmed ? NoteTone.success : NoteTone.quiet,
          ),
          if (d.abstentionReason != null && d.abstentionReason!.isNotEmpty) ...[
            const SizedBox(height: 12),
            Note('Motif d\'abstention : ${d.abstentionReason}', tone: NoteTone.warning),
          ],
          if (d.detections.isNotEmpty) ...[
            const SectionTitle('Confiance par lésion', top: 28, inset: 0),
            _LesionChart(detections: d.detections, color: tone),
          ],
          if (d.calibratedConfidence != null) ...[
            const SizedBox(height: 24),
            Text(
              [
                'Confiance : ${(d.calibratedConfidence! * 100).toStringAsFixed(1)} % ${d.calibrated ? '(calibrée)' : '(non calibrée)'}',
                if (d.modelVersion != null) 'Modèle : ${d.modelVersion}',
                if (d.inferenceTimeMs != null) 'Temps d\'inférence : ${d.inferenceTimeMs} ms',
              ].join('\n'),
              style: small?.copyWith(height: 1.6),
            ),
          ],
        ],
      ),
    );
  }
}

/// Confidence of the model for each lesion it located.
class _LesionChart extends StatelessWidget {
  final List<DetectionModel> detections;
  final Color color;

  const _LesionChart({required this.detections, required this.color});

  @override
  Widget build(BuildContext context) {
    const shown = 6;
    final sorted = [...detections]
      ..sort((a, b) => b.calibratedConfidence.compareTo(a.calibratedConfidence));
    final mixed = detections.map((d) => d.disease).toSet().length > 1;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        for (final (i, d) in sorted.take(shown).indexed)
          BarLine(
            index: i,
            label: mixed ? 'Lésion ${i + 1}, ${diseaseNameFr(d.disease)}' : 'Lésion ${i + 1}',
            value: percentFr(d.calibratedConfidence),
            fraction: d.calibratedConfidence,
            color: color,
          ),
        if (sorted.length > shown)
          Text('Les $shown plus sûres sur ${sorted.length}', style: context.type.bodySmall),
      ],
    );
  }
}

/// Where the photo is on its way: photo, analysis, agronomist.
class _Steps extends StatelessWidget {
  final DiagnosisModel diagnosis;

  const _Steps({required this.diagnosis});

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    final d = diagnosis;
    final failed = d.status == 'FAILED' || d.status == 'INVALID_IMAGE';
    final reached = d.isConfirmed
        ? 3
        : d.isPending || failed
            ? 1
            : 2;
    const labels = ['Photo reçue', 'Analyse IA', 'Agronome'];

    return Semantics(
      label: 'Étape $reached sur 3',
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          for (var i = 0; i < 3; i++)
            Expanded(
              child: Column(
                children: [
                  Row(
                    children: [
                      Expanded(child: _line(c, i > 0, i < reached)),
                      Pulse(
                        active: i == 1 && d.isPending,
                        child: _dot(c, i < reached, failed && i == 1, active: i == 1 && d.isPending),
                      ),
                      Expanded(child: _line(c, i < 2, i + 1 < reached)),
                    ],
                  ),
                  const SizedBox(height: 8),
                  Text(
                    labels[i],
                    textAlign: TextAlign.center,
                    style: context.type.bodySmall?.copyWith(
                      color: i < reached ? c.ink : c.ink2,
                    ),
                  ),
                ],
              ),
            ),
        ],
      ),
    );
  }

  Widget _line(OlivePalette c, bool visible, bool done) => AnimatedContainer(
        duration: OliveMotion.move,
        height: 3,
        color: !visible
            ? Colors.transparent
            : done
                ? c.primary
                : c.line,
      );

  Widget _dot(OlivePalette c, bool done, bool failed, {bool active = false}) => AnimatedContainer(
        duration: OliveMotion.move,
        width: 26,
        height: 26,
        decoration: BoxDecoration(
          shape: BoxShape.circle,
          color: failed
              ? c.danger
              : done
                  ? c.primary
                  : c.line,
          border: Border.all(
            width: 2,
            color: active
                ? c.accent
                : failed
                ? c.danger
                : done
                    ? c.primary
                    : c.line,
          ),
        ),
        child: failed
            ? Icon(Icons.close_rounded, size: 16, color: c.bgTop)
            : done
                ? Icon(Icons.check_rounded, size: 16, color: c.onPrimary)
                : null,
      );
}
