import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../../admin/presentation/admin_users_screen.dart';
import '../../agronomist_review/presentation/agronomist_queue_screen.dart';
import '../../alerts/presentation/alerts_screen.dart';
import '../../authentication/domain/user_model.dart';
import '../../authentication/presentation/auth_controller.dart';
import '../../diagnosis/presentation/diagnosis_history_screen.dart';
import '../../notifications/presentation/notifications_screen.dart';
import '../../plant_images/presentation/capture_photo_screen.dart';

class HomeShellScreen extends ConsumerStatefulWidget {
  final UserProfile user;

  const HomeShellScreen({super.key, required this.user});

  @override
  ConsumerState<HomeShellScreen> createState() => _HomeShellScreenState();
}

class _HomeShellScreenState extends ConsumerState<HomeShellScreen> {
  int _selectedIndex = 0;

  @override
  Widget build(BuildContext context) {
    final user = widget.user;

    final List<_NavTab> tabs;
    if (user.isAdmin) {
      tabs = [
        const _NavTab(label: 'Utilisateurs', icon: Icons.admin_panel_settings, page: AdminUsersScreen()),
        const _NavTab(label: 'Validation', icon: Icons.fact_check_outlined, page: AgronomistQueueScreen()),
        const _NavTab(label: 'Alertes', icon: Icons.warning_amber_rounded, page: AlertsScreen()),
        const _NavTab(label: 'Notifs', icon: Icons.notifications_outlined, page: NotificationsScreen()),
      ];
    } else if (user.isAgronomist) {
      tabs = [
        const _NavTab(label: 'À valider', icon: Icons.fact_check_outlined, page: AgronomistQueueScreen()),
        const _NavTab(label: 'Diagnostics', icon: Icons.biotech_outlined, page: DiagnosisHistoryScreen()),
        const _NavTab(label: 'Alertes', icon: Icons.warning_amber_rounded, page: AlertsScreen()),
        const _NavTab(label: 'Notifs', icon: Icons.notifications_outlined, page: NotificationsScreen()),
      ];
    } else {
      tabs = [
        _NavTab(
          label: 'Capture',
          icon: Icons.camera_alt_outlined,
          page: CapturePhotoScreen(
            onDiagnosisCreated: () => setState(() => _selectedIndex = 1),
          ),
        ),
        const _NavTab(label: 'Diagnostics', icon: Icons.biotech_outlined, page: DiagnosisHistoryScreen()),
        const _NavTab(label: 'Alertes', icon: Icons.warning_amber_rounded, page: AlertsScreen()),
        const _NavTab(label: 'Notifs', icon: Icons.notifications_outlined, page: NotificationsScreen()),
      ];
    }

    final safeIndex = _selectedIndex.clamp(0, tabs.length - 1);

    return Scaffold(
      appBar: AppBar(
        title: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Text('Olive Diagnostic', style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold)),
            Text(
              '${user.fullName} • ${user.roleDisplayFr}',
              style: const TextStyle(fontSize: 12, color: Colors.white70),
            ),
          ],
        ),
        actions: [
          IconButton(
            tooltip: 'Déconnexion',
            icon: const Icon(Icons.logout),
            onPressed: () => ref.read(authControllerProvider.notifier).logout(),
          ),
        ],
      ),
      body: tabs[safeIndex].page,
      bottomNavigationBar: NavigationBar(
        selectedIndex: safeIndex,
        indicatorColor: OliveColors.primary.withValues(alpha: 0.18),
        onDestinationSelected: (idx) => setState(() => _selectedIndex = idx),
        destinations: tabs
            .map((t) => NavigationDestination(icon: Icon(t.icon), label: t.label))
            .toList(),
      ),
    );
  }
}

class _NavTab {
  final String label;
  final IconData icon;
  final Widget page;

  const _NavTab({required this.label, required this.icon, required this.page});
}
