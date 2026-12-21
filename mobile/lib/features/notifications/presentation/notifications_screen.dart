import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../data/notification_repository.dart';

class NotificationsScreen extends ConsumerStatefulWidget {
  const NotificationsScreen({super.key});

  @override
  ConsumerState<NotificationsScreen> createState() => _NotificationsScreenState();
}

class _NotificationsScreenState extends ConsumerState<NotificationsScreen> {
  List<NotificationModel> _items = [];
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
      final list = await ref.read(notificationRepositoryProvider).listNotifications();
      setState(() => _items = list);
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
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
              : _items.isEmpty
                  ? ListView(
                      padding: const EdgeInsets.all(32),
                      children: const [
                        Icon(Icons.notifications_none, size: 56, color: OliveColors.textSecondary),
                        SizedBox(height: 12),
                        Text(
                          'Aucune notification pour le moment.',
                          textAlign: TextAlign.center,
                          style: TextStyle(color: OliveColors.textSecondary),
                        ),
                      ],
                    )
                  : ListView.builder(
                      padding: const EdgeInsets.all(12),
                      itemCount: _items.length,
                      itemBuilder: (ctx, i) {
                        final n = _items[i];
                        return Card(
                          color: n.read ? Colors.white : OliveColors.primary.withValues(alpha: 0.06),
                          margin: const EdgeInsets.only(bottom: 8),
                          child: ListTile(
                            onTap: n.read
                                ? null
                                : () async {
                                    await ref.read(notificationRepositoryProvider).markRead(n.id);
                                    await _refresh();
                                  },
                            leading: Icon(
                              n.type == 'ALERT_CONFIRMED'
                                  ? Icons.campaign_rounded
                                  : Icons.notifications_active_outlined,
                              color: n.type == 'ALERT_CONFIRMED'
                                  ? OliveColors.danger
                                  : OliveColors.primary,
                            ),
                            title: Text(
                              n.title,
                              style: TextStyle(
                                fontWeight: n.read ? FontWeight.normal : FontWeight.bold,
                              ),
                            ),
                            subtitle: Text(n.message),
                            trailing: n.read
                                ? const Icon(Icons.done, size: 18, color: OliveColors.textSecondary)
                                : const CircleAvatar(radius: 5, backgroundColor: OliveColors.primary),
                          ),
                        );
                      },
                    ),
    );
  }
}
