import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/ui_kit.dart';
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

  Future<void> _markRead(NotificationModel n) async {
    await ref.read(notificationRepositoryProvider).markRead(n.id);
    await _refresh();
  }

  @override
  Widget build(BuildContext context) {
    final unread = _items.where((n) => !n.read).toList();
    final read = _items.where((n) => n.read).toList();

    return RefreshIndicator(
      onRefresh: _refresh,
      edgeOffset: MediaQuery.paddingOf(context).top,
      child: _loading
          ? const LoadingState()
          : _error != null
              ? ErrorState(message: _error!, onRetry: _refresh)
              : _items.isEmpty
                  ? const EmptyState(
                      title: 'Tout est calme',
                      message: 'Aucune notification pour le moment.',
                    )
                  : ListView(
                      physics: const AlwaysScrollableScrollPhysics(),
                      padding: pagePadding(context),
                      children: [
                        if (unread.isNotEmpty) ...[
                          const SectionTitle('Nouvelles', top: 0),
                          GlassGroup(
                            children: [
                              for (final n in unread)
                                _NotificationRow(notification: n, onTap: () => _markRead(n)),
                            ],
                          ),
                        ],
                        if (read.isNotEmpty) ...[
                          SectionTitle('Déjà lues', top: unread.isEmpty ? 0 : 28),
                          GlassGroup(
                            children: [
                              for (final n in read) _NotificationRow(notification: n, onTap: null),
                            ],
                          ),
                        ],
                      ],
                    ),
    );
  }
}

class _NotificationRow extends StatelessWidget {
  final NotificationModel notification;
  final VoidCallback? onTap;

  const _NotificationRow({required this.notification, required this.onTap});

  @override
  Widget build(BuildContext context) {
    final n = notification;
    final c = context.c;
    final alert = n.type == 'ALERT_CONFIRMED';
    final small = context.type.bodySmall;
    final date = dateLabelFr(n.createdAt);

    return GlassRow(
      onTap: onTap,
      leading: Icon(
        alert ? Icons.campaign_outlined : Icons.notifications_none_rounded,
        size: 26,
        color: n.read
            ? c.ink2
            : alert
                ? c.danger
                : c.primary,
      ),
      title: n.title,
      detail: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(n.message, style: small?.copyWith(color: n.read ? c.ink2 : c.ink)),
          if (date != null) ...[const SizedBox(height: 4), Text(date, style: small)],
        ],
      ),
      trailing: n.read
          ? null
          : Semantics(
              label: 'Non lue',
              child: Container(
                width: 10,
                height: 10,
                decoration: BoxDecoration(color: c.accent, shape: BoxShape.circle),
              ),
            ),
    );
  }
}
