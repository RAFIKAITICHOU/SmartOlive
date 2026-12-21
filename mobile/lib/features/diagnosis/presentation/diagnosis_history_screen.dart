import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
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
      final list = await ref.read(diagnosisRepositoryProvider).listDiagnoses();
      setState(() => _items = list);
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Color _statusColor(String status) {
    switch (status) {
      case 'CONFIRMED':
        return OliveColors.primary;
      case 'COMPLETED':
        return OliveColors.info;
      case 'ABSTAINED':
        return OliveColors.warning;
      case 'FAILED':
      case 'INVALID_IMAGE':
        return OliveColors.danger;
      default:
        return OliveColors.textSecondary;
    }
  }

  void _showDetail(DiagnosisModel d) {
    showModalBottomSheet(
      context: context,
      isScrollControlled: true,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(20)),
      ),
      builder: (_) => Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Chip(
                  label: Text(d.status, style: const TextStyle(color: Colors.white)),
                  backgroundColor: _statusColor(d.status),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: Text(
                    diseaseLabelFr(d.primaryDisease),
                    style: const TextStyle(fontSize: 18, fontWeight: FontWeight.bold),
                  ),
                ),
              ],
            ),
            const SizedBox(height: 12),
            if (d.calibratedConfidence != null)
              Text(
                'Confiance : ${(d.calibratedConfidence! * 100).toStringAsFixed(1)} % ${d.calibrated ? '(calibrée)' : '(non calibrée)'}',
              ),
            if (d.modelVersion != null) Text('Modèle : ${d.modelVersion}'),
            if (d.inferenceTimeMs != null) Text('Temps d\'inférence : ${d.inferenceTimeMs} ms'),
            if (d.detections.isNotEmpty) ...[
              const SizedBox(height: 10),
              Text('Lésions localisées (boîtes) : ${d.detections.length}'),
            ],
            if (d.abstentionReason != null && d.abstentionReason!.isNotEmpty) ...[
              const SizedBox(height: 10),
              Text('Motif d\'abstention : ${d.abstentionReason}',
                  style: const TextStyle(color: OliveColors.warning)),
            ],
            const SizedBox(height: 14),
            Container(
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(
                color: d.isConfirmed
                    ? OliveColors.primary.withValues(alpha: 0.1)
                    : OliveColors.warning.withValues(alpha: 0.12),
                borderRadius: BorderRadius.circular(10),
              ),
              child: Text(
                d.provisionalWarning ??
                    'Résultat IA provisoire en attente de confirmation par un agronome.',
                style: TextStyle(
                  color: d.isConfirmed ? OliveColors.primaryDark : OliveColors.warning,
                  fontWeight: FontWeight.w500,
                ),
              ),
            ),
            const SizedBox(height: 16),
          ],
        ),
      ),
    );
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
              : _items.isEmpty
                  ? ListView(
                      padding: const EdgeInsets.all(32),
                      children: const [
                        Icon(Icons.biotech_outlined, size: 56, color: OliveColors.textSecondary),
                        SizedBox(height: 12),
                        Text(
                          'Aucun diagnostic pour le moment.\nPhotographiez un olivier dans l\'onglet Capture.',
                          textAlign: TextAlign.center,
                          style: TextStyle(color: OliveColors.textSecondary),
                        ),
                      ],
                    )
                  : ListView.builder(
                      padding: const EdgeInsets.all(12),
                      itemCount: _items.length,
                      itemBuilder: (ctx, i) {
                        final d = _items[i];
                        return Card(
                          margin: const EdgeInsets.only(bottom: 10),
                          child: ListTile(
                            onTap: () => _showDetail(d),
                            leading: CircleAvatar(
                              backgroundColor: _statusColor(d.status).withValues(alpha: 0.15),
                              child: Icon(
                                d.isConfirmed
                                    ? Icons.verified_rounded
                                    : d.isAbstained
                                        ? Icons.help_outline
                                        : Icons.biotech,
                                color: _statusColor(d.status),
                              ),
                            ),
                            title: Text(
                              diseaseLabelFr(d.primaryDisease),
                              style: const TextStyle(fontWeight: FontWeight.w600),
                            ),
                            subtitle: Text(
                              d.isConfirmed
                                  ? 'Confirmé par un agronome'
                                  : d.isAbstained
                                      ? 'Incertain — validation humaine requise'
                                      : 'Provisoire IA • ${d.calibratedConfidence != null ? '${(d.calibratedConfidence! * 100).toStringAsFixed(0)} %' : d.status}',
                            ),
                            trailing: Chip(
                              label: Text(
                                d.status,
                                style: const TextStyle(fontSize: 11, color: Colors.white),
                              ),
                              backgroundColor: _statusColor(d.status),
                            ),
                          ),
                        );
                      },
                    ),
    );
  }
}
