import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/ui_kit.dart';
import '../../plant_images/presentation/plant_photo.dart';
import '../data/agronomist_review_repository.dart';

class AgronomistQueueScreen extends ConsumerStatefulWidget {
  const AgronomistQueueScreen({super.key});

  @override
  ConsumerState<AgronomistQueueScreen> createState() => _AgronomistQueueScreenState();
}

class _AgronomistQueueScreenState extends ConsumerState<AgronomistQueueScreen> {
  List<ReviewQueueItemModel> _queue = [];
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
      final list = await ref.read(agronomistReviewRepositoryProvider).listPendingQueue();
      setState(() => _queue = list);
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _openDecisionDialog(ReviewQueueItemModel item) async {
    String decision = 'CONFIRMED';
    String correctedDisease = item.primaryDisease ?? oliveDiseaseCodes.first;
    String severity = 'MEDIUM';
    final areaCtrl = TextEditingController(text: '30');
    final commentCtrl = TextEditingController();

    final submitted = await showOliveSheet<bool>(
      context: context,
      title: 'Décision agronomique',
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setLocal) => Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            PlantPhoto(imageId: item.imageId),
            const SizedBox(height: 20),
            _PredictionSummary(item: item),
            const SizedBox(height: 24),
            Segmented<String>(
              options: const [
                ('CONFIRMED', 'Confirmer'),
                ('CORRECTED', 'Corriger'),
                ('REJECTED', 'Rejeter'),
              ],
              selected: decision,
              onChanged: (value) => setLocal(() => decision = value),
            ),
            const SizedBox(height: 12),
            Note(switch (decision) {
              'CONFIRMED' => 'Une alerte est envoyée à l\'agriculteur.',
              'CORRECTED' => 'La maladie choisie remplace celle de l\'IA.',
              _ => 'Aucune alerte n\'est créée.',
            }),
            AnimatedSize(
              duration: OliveMotion.move,
              curve: OliveMotion.settle,
              alignment: Alignment.topCenter,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  if (decision == 'CORRECTED') ...[
                    const SectionTitle('Maladie corrigée', inset: 0),
                    SheetGroup(
                      children: [
                        for (final code in oliveDiseaseCodes)
                          ChoiceRow(
                            label: diseaseNameFr(code),
                            selected: correctedDisease == code,
                            onTap: () => setLocal(() => correctedDisease = code),
                          ),
                      ],
                    ),
                  ],
                  if (decision != 'REJECTED') ...[
                    const SectionTitle('Gravité', inset: 0),
                    Segmented<String>(
                      options: const [
                        ('LOW', 'Faible'),
                        ('MEDIUM', 'Modérée'),
                        ('HIGH', 'Élevée'),
                        ('CRITICAL', 'Critique'),
                      ],
                      selected: severity,
                      onChanged: (value) => setLocal(() => severity = value),
                    ),
                    SectionTitle(
                      'Surface affectée',
                      inset: 0,
                      trailing: Text(
                        '${areaCtrl.text} %',
                        style: ctx.type.titleLarge?.copyWith(
                          fontFeatures: const [FontFeature.tabularFigures()],
                        ),
                      ),
                    ),
                    Slider(
                      value: (double.tryParse(areaCtrl.text) ?? 0).clamp(0.0, 100.0),
                      max: 100,
                      divisions: 100,
                      label: '${areaCtrl.text} %',
                      onChanged: (v) => setLocal(() => areaCtrl.text = v.round().toString()),
                    ),
                  ],
                ],
              ),
            ),
            const SizedBox(height: 16),
            TextField(
              controller: commentCtrl,
              minLines: 3,
              maxLines: 5,
              textCapitalization: TextCapitalization.sentences,
              decoration: const InputDecoration(
                labelText: 'Observations / Recommandations',
                alignLabelWithHint: true,
              ),
            ),
            const SizedBox(height: 20),
            PrimaryButton(
              label: 'Enregistrer',
              onPressed: () async {
                await ref.read(agronomistReviewRepositoryProvider).submitDecision(
                      diagnosisId: item.diagnosisId,
                      decision: decision,
                      correctedDisease: decision == 'CORRECTED' ? correctedDisease : null,
                      severityLevel: decision != 'REJECTED' ? severity : null,
                      affectedAreaPct: decision != 'REJECTED'
                          ? double.tryParse(areaCtrl.text)
                          : null,
                      comment: commentCtrl.text,
                    );
                if (ctx.mounted) Navigator.pop(ctx, true);
              },
            ),
            const SizedBox(height: 4),
            TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Annuler')),
          ],
        ),
      ),
    );

    if (submitted == true) {
      HapticFeedback.mediumImpact();
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Décision agronomique enregistrée et historisée.')),
        );
      }
      await _refresh();
    }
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
              : _queue.isEmpty
                  ? const EmptyState(
                      title: 'Tout est validé',
                      message: 'Aucun dossier en attente de validation.',
                    )
                  : ListView(
                      physics: const AlwaysScrollableScrollPhysics(),
                      padding: pagePadding(context),
                      children: [
                        SectionTitle(
                          _queue.length == 1
                              ? '1 dossier en attente'
                              : '${_queue.length} dossiers en attente',
                          top: 0,
                        ),
                        GlassGroup(
                          children: [
                            for (final item in _queue)
                              GlassRow(
                                key: ValueKey(item.diagnosisId),
                                leading: ConfidenceRing(
                                  value: item.calibratedConfidence ?? 0,
                                  color: _tone(context, item),
                                ),
                                title: diseaseNameFr(item.primaryDisease),
                                detail: StatusText(StatusLook.of(context, item.diagnosisStatus)),
                                trailing: Icon(Icons.chevron_right_rounded, color: context.c.ink2),
                                onTap: () => _openDecisionDialog(item),
                              ),
                          ],
                        ),
                      ],
                    ),
    );
  }
}

Color _tone(BuildContext context, ReviewQueueItemModel item) =>
    item.uncertain ? context.c.warning : context.c.primary;

class _PredictionSummary extends StatelessWidget {
  final ReviewQueueItemModel item;

  const _PredictionSummary({required this.item});

  @override
  Widget build(BuildContext context) {
    return Row(
      children: [
        ConfidenceRing(
          value: item.calibratedConfidence ?? 0,
          color: _tone(context, item),
          size: 72,
        ),
        const SizedBox(width: 18),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text('Prédiction de l\'IA', style: context.type.bodySmall),
              const SizedBox(height: 2),
              Text(diseaseNameFr(item.primaryDisease), style: context.type.titleLarge),
            ],
          ),
        ),
      ],
    );
  }
}
