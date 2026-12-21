import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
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

  Color _priorityColor(String level) {
    switch (level.toUpperCase()) {
      case 'CRITICAL':
        return OliveColors.danger;
      case 'HIGH':
        return OliveColors.warning;
      case 'MEDIUM':
        return OliveColors.info;
      default:
        return OliveColors.primary;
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
              : _alerts.isEmpty
                  ? ListView(
                      padding: const EdgeInsets.all(32),
                      children: const [
                        Icon(Icons.shield_outlined, size: 56, color: OliveColors.primary),
                        SizedBox(height: 12),
                        Text(
                          'Aucune alerte phytosanitaire active.\nLes alertes apparaissent uniquement après confirmation par un agronome.',
                          textAlign: TextAlign.center,
                          style: TextStyle(color: OliveColors.textSecondary),
                        ),
                      ],
                    )
                  : ListView.builder(
                      padding: const EdgeInsets.all(12),
                      itemCount: _alerts.length,
                      itemBuilder: (ctx, i) {
                        final a = _alerts[i];
                        final color = _priorityColor(a.priorityLevel);
                        return Card(
                          margin: const EdgeInsets.only(bottom: 10),
                          child: Padding(
                            padding: const EdgeInsets.all(14),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Row(
                                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                                  children: [
                                    Chip(
                                      label: Text(a.priorityLevel,
                                          style: const TextStyle(color: Colors.white, fontSize: 12)),
                                      backgroundColor: color,
                                    ),
                                    Text(
                                      a.status,
                                      style: const TextStyle(
                                        fontSize: 12,
                                        color: OliveColors.textSecondary,
                                      ),
                                    ),
                                  ],
                                ),
                                const SizedBox(height: 6),
                                Text(
                                  diseaseLabelFr(a.disease),
                                  style: const TextStyle(fontSize: 16, fontWeight: FontWeight.bold),
                                ),
                                if (a.agronomistComment != null && a.agronomistComment!.isNotEmpty) ...[
                                  const SizedBox(height: 4),
                                  Text(a.agronomistComment!),
                                ],
                                if (a.status != 'ACKNOWLEDGED') ...[
                                  const SizedBox(height: 10),
                                  Align(
                                    alignment: Alignment.centerRight,
                                    child: TextButton.icon(
                                      onPressed: () async {
                                        await ref.read(alertRepositoryProvider).acknowledge(a.id);
                                        await _refresh();
                                      },
                                      icon: const Icon(Icons.check_circle_outline),
                                      label: const Text('Accuser réception'),
                                    ),
                                  ),
                                ],
                              ],
                            ),
                          ),
                        );
                      },
                    ),
    );
  }
}
