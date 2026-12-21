import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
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

    final submitted = await showDialog<bool>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setLocal) => AlertDialog(
          title: const Text('Décision agronomique'),
          content: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Text(
                  'Prédiction IA : ${diseaseLabelFr(item.primaryDisease)} '
                  '(${((item.calibratedConfidence ?? 0) * 100).toStringAsFixed(0)} %)',
                  style: const TextStyle(fontWeight: FontWeight.w600),
                ),
                const SizedBox(height: 12),
                DropdownButtonFormField<String>(
                  initialValue: decision,
                  isExpanded: true,
                  decoration: const InputDecoration(labelText: 'Décision'),
                  items: const [
                    DropdownMenuItem(value: 'CONFIRMED', child: Text('Confirmer le diagnostic')),
                    DropdownMenuItem(value: 'CORRECTED', child: Text('Corriger la maladie')),
                    DropdownMenuItem(value: 'REJECTED', child: Text('Rejeter (aucune alerte)')),
                  ],
                  onChanged: (v) => setLocal(() => decision = v!),
                ),
                if (decision == 'CORRECTED') ...[
                  const SizedBox(height: 10),
                  DropdownButtonFormField<String>(
                    initialValue: oliveDiseaseCodes.contains(correctedDisease)
                        ? correctedDisease
                        : oliveDiseaseCodes.first,
                    isExpanded: true,
                    decoration: const InputDecoration(labelText: 'Maladie corrigée'),
                    items: oliveDiseaseCodes
                        .map((c) => DropdownMenuItem(value: c, child: Text(diseaseLabelFr(c))))
                        .toList(),
                    onChanged: (v) => setLocal(() => correctedDisease = v!),
                  ),
                ],
                if (decision != 'REJECTED') ...[
                  const SizedBox(height: 10),
                  DropdownButtonFormField<String>(
                    initialValue: severity,
                    isExpanded: true,
                    decoration: const InputDecoration(labelText: 'Gravité'),
                    items: const [
                      DropdownMenuItem(value: 'LOW', child: Text('Faible (LOW)')),
                      DropdownMenuItem(value: 'MEDIUM', child: Text('Modérée (MEDIUM)')),
                      DropdownMenuItem(value: 'HIGH', child: Text('Élevée (HIGH)')),
                      DropdownMenuItem(value: 'CRITICAL', child: Text('Critique (CRITICAL)')),
                    ],
                    onChanged: (v) => setLocal(() => severity = v!),
                  ),
                  const SizedBox(height: 10),
                  TextField(
                    controller: areaCtrl,
                    keyboardType: TextInputType.number,
                    decoration: const InputDecoration(labelText: 'Surface affectée (%)'),
                  ),
                ],
                const SizedBox(height: 10),
                TextField(
                  controller: commentCtrl,
                  maxLines: 3,
                  decoration: const InputDecoration(labelText: 'Observations / Recommandations'),
                ),
              ],
            ),
          ),
          actions: [
            TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Annuler')),
            ElevatedButton(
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
              child: const Text('Enregistrer'),
            ),
          ],
        ),
      ),
    );

    if (submitted == true) {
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
      child: _loading
          ? const Center(child: CircularProgressIndicator())
          : _error != null
              ? ListView(
                  padding: const EdgeInsets.all(24),
                  children: [
                    Text(_error!, style: const TextStyle(color: OliveColors.danger)),
                    const SizedBox(height: 12),
                    ElevatedButton(onPressed: _refresh, child: const Text('Réessayer')),
                  ],
                )
              : _queue.isEmpty
                  ? ListView(
                      padding: const EdgeInsets.all(32),
                      children: const [
                        Icon(Icons.task_alt_rounded, size: 56, color: OliveColors.primary),
                        SizedBox(height: 12),
                        Text(
                          'Aucun dossier en attente de validation.',
                          textAlign: TextAlign.center,
                          style: TextStyle(color: OliveColors.textSecondary),
                        ),
                      ],
                    )
                  : ListView.builder(
                      padding: const EdgeInsets.all(12),
                      itemCount: _queue.length,
                      itemBuilder: (ctx, i) {
                        final item = _queue[i];
                        return Card(
                          margin: const EdgeInsets.only(bottom: 10),
                          child: ListTile(
                            onTap: () => _openDecisionDialog(item),
                            leading: Icon(
                              item.uncertain ? Icons.warning_amber_rounded : Icons.assignment_outlined,
                              color: item.uncertain ? OliveColors.warning : OliveColors.primary,
                              size: 32,
                            ),
                            title: Text(
                              diseaseLabelFr(item.primaryDisease),
                              style: const TextStyle(fontWeight: FontWeight.w600),
                            ),
                            subtitle: Text(
                              'Statut IA : ${item.diagnosisStatus} • Confiance : ${((item.calibratedConfidence ?? 0) * 100).toStringAsFixed(0)} %',
                            ),
                            trailing: ElevatedButton(
                              onPressed: () => _openDecisionDialog(item),
                              child: const Text('Valider'),
                            ),
                          ),
                        );
                      },
                    ),
    );
  }
}
