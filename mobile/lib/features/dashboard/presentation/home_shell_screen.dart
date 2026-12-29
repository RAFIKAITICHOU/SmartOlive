import 'dart:ui';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/grove.dart';
import '../../../core/widgets/smart_olive_logo.dart';
import '../../../core/widgets/ui_kit.dart';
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
  double _direction = 0;
  bool _scrolled = false;

  void _go(int index) {
    final forward = index > _selectedIndex;
    setState(() {
      _direction = forward ? 1 : -1;
      _scrolled = false;
      _selectedIndex = index;
    });
    groveShift.value = -1 + 2 * index / 3;
  }

  bool _onScroll(ScrollNotification n) {
    if (n.depth != 0 || n.metrics.axis != Axis.vertical) return false;
    final scrolled = n.metrics.pixels > 6;
    if (scrolled != _scrolled) setState(() => _scrolled = scrolled);
    return false;
  }

  static const _diagnoses = _NavTab(
    label: 'Diagnostics',
    title: 'Diagnostics',
    icon: Icons.biotech_outlined,
    activeIcon: Icons.biotech_rounded,
    page: DiagnosisHistoryScreen(),
  );
  static const _alerts = _NavTab(
    label: 'Alertes',
    title: 'Alertes',
    icon: Icons.shield_outlined,
    activeIcon: Icons.shield_rounded,
    page: AlertsScreen(),
  );
  static const _notifications = _NavTab(
    label: 'Notifs',
    title: 'Notifications',
    icon: Icons.notifications_outlined,
    activeIcon: Icons.notifications_rounded,
    page: NotificationsScreen(),
  );

  void _showAccount(UserProfile user) {
    showOliveSheet<void>(
      context: context,
      builder: (ctx) => Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Center(child: InitialsAvatar(name: user.fullName, size: 76)),
          const SizedBox(height: 14),
          Text(user.fullName, textAlign: TextAlign.center, style: ctx.type.titleLarge),
          const SizedBox(height: 4),
          Text(
            '${user.roleDisplayFr}\n${user.email}',
            textAlign: TextAlign.center,
            style: ctx.type.bodySmall,
          ),
          const SectionTitle('Apparence', top: 28, inset: 0),
          const ThemeChoice(),
          const SizedBox(height: 28),
          PrimaryButton(
            label: 'Se déconnecter',
            quiet: true,
            onPressed: () {
              Navigator.pop(ctx);
              ref.read(authControllerProvider.notifier).logout();
            },
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final user = widget.user;

    final List<_NavTab> tabs;
    if (user.isAdmin) {
      tabs = [
        const _NavTab(
          label: 'Utilisateurs',
          title: 'Utilisateurs',
          icon: Icons.group_outlined,
          activeIcon: Icons.group_rounded,
          page: AdminUsersScreen(),
        ),
        const _NavTab(
          label: 'Validation',
          title: 'À valider',
          icon: Icons.fact_check_outlined,
          activeIcon: Icons.fact_check_rounded,
          page: AgronomistQueueScreen(),
        ),
        _alerts,
        _notifications,
      ];
    } else if (user.isAgronomist) {
      tabs = [
        const _NavTab(
          label: 'À valider',
          title: 'À valider',
          icon: Icons.fact_check_outlined,
          activeIcon: Icons.fact_check_rounded,
          page: AgronomistQueueScreen(),
        ),
        _diagnoses,
        _alerts,
        _notifications,
      ];
    } else {
      tabs = [
        _NavTab(
          label: 'Capture',
          title: 'Nouvelle photo',
          icon: Icons.photo_camera_outlined,
          activeIcon: Icons.photo_camera_rounded,
          page: CapturePhotoScreen(
            onDiagnosisCreated: () => _go(1),
          ),
        ),
        _diagnoses,
        _alerts,
        _notifications,
      ];
    }

    final safeIndex = _selectedIndex.clamp(0, tabs.length - 1);

    return Scaffold(
      extendBody: true,
      extendBodyBehindAppBar: true,
      appBar: _Header(
        title: tabs[safeIndex].title,
        scrolled: _scrolled,
        name: user.fullName,
        onAccount: () => _showAccount(user),
      ),
      body: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 640),
          child: NotificationListener<ScrollNotification>(
            onNotification: _onScroll,
            child: Arrive(
              key: ValueKey(safeIndex),
              from: _direction == 0 ? const Offset(0, 20) : Offset(32 * _direction, 0),
              child: tabs[safeIndex].page,
            ),
          ),
        ),
      ),
      bottomNavigationBar: _GlassNavBar(tabs: tabs, selectedIndex: safeIndex, onSelected: _go),
    );
  }
}

/// Title of the page. It has no background until the page scrolls under it.
class _Header extends StatelessWidget implements PreferredSizeWidget {
  final String title;
  final bool scrolled;
  final String name;
  final VoidCallback onAccount;

  const _Header({
    required this.title,
    required this.scrolled,
    required this.name,
    required this.onAccount,
  });

  @override
  Size get preferredSize => const Size.fromHeight(68);

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    return AppBar(
      toolbarHeight: 68,
      titleSpacing: 20,
      automaticallyImplyLeading: false,
      flexibleSpace: TweenAnimationBuilder<double>(
        tween: Tween(end: scrolled ? 1 : 0),
        duration: OliveMotion.quick,
        builder: (context, t, _) => t == 0
            ? const SizedBox.expand()
            : ClipRect(
                child: BackdropFilter(
                  filter: ImageFilter.blur(sigmaX: 20 * t, sigmaY: 20 * t),
                  child: DecoratedBox(
                    decoration: BoxDecoration(
                      color: c.sheet.withValues(alpha: 0.55 * t),
                      border: Border(bottom: BorderSide(color: c.line.withValues(alpha: c.line.a * t))),
                    ),
                    child: const SizedBox.expand(),
                  ),
                ),
              ),
      ),
      title: Row(
        children: [
          SmartOliveLogo(size: 38, flutterKey: title),
          const SizedBox(width: 12),
          Expanded(
            child: AnimatedSwitcher(
              duration: OliveMotion.quick,
              layoutBuilder: (current, previous) => Stack(
                alignment: Alignment.centerLeft,
                children: [if (current != null) current],
              ),
              child: FittedBox(
                key: ValueKey(title),
                fit: BoxFit.scaleDown,
                alignment: Alignment.centerLeft,
                child: Text(title, maxLines: 1, style: context.type.headlineMedium),
              ),
            ),
          ),
        ],
      ),
      actions: [
        IconButton(
          tooltip: 'Mon compte',
          padding: const EdgeInsets.all(4),
          icon: InitialsAvatar(name: name, size: 40),
          onPressed: onAccount,
        ),
        const SizedBox(width: 12),
      ],
    );
  }
}

class _NavTab {
  final String label;
  final String title;
  final IconData icon;
  final IconData activeIcon;
  final Widget page;

  const _NavTab({
    required this.label,
    required this.title,
    required this.icon,
    required this.activeIcon,
    required this.page,
  });
}

/// Floating glass bar. The highlight slides to the chosen tab and can change
/// direction at any moment.
class _GlassNavBar extends StatelessWidget {
  final List<_NavTab> tabs;
  final int selectedIndex;
  final ValueChanged<int> onSelected;

  const _GlassNavBar({
    required this.tabs,
    required this.selectedIndex,
    required this.onSelected,
  });

  @override
  Widget build(BuildContext context) {
    final c = context.c;
    final ground = Color.lerp(c.bgBottom, c.leafFar, 0.15)!;
    return DecoratedBox(
      // The page fades out under the bar instead of being cut by it.
      decoration: BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [ground.withValues(alpha: 0), ground.withValues(alpha: 0.94)],
          stops: const [0.1, 0.75],
        ),
      ),
      child: SafeArea(
        top: false,
        minimum: const EdgeInsets.fromLTRB(16, 0, 16, 12),
        child: Center(
          heightFactor: 1,
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 480),
            child: Glass(
              radius: 34,
              blur: 24,
              child: ColoredBox(
                color: c.sheet.withValues(alpha: 0.35),
                child: Container(
                  height: 68,
                  padding: const EdgeInsets.all(6),
                  child: Stack(
                    children: [
                      AnimatedAlign(
                        duration: context.still ? Duration.zero : OliveMotion.move,
                        curve: OliveMotion.settle,
                        alignment: Alignment(-1 + 2 * selectedIndex / (tabs.length - 1), 0),
                        child: FractionallySizedBox(
                          widthFactor: 1 / tabs.length,
                          heightFactor: 1,
                          child: DecoratedBox(
                            decoration: BoxDecoration(
                              color: c.primary.withValues(alpha: 0.16),
                              borderRadius: BorderRadius.circular(28),
                            ),
                          ),
                        ),
                      ),
                      Row(
                        children: [
                          for (var i = 0; i < tabs.length; i++)
                            Expanded(
                              child: _NavItem(
                                tab: tabs[i],
                                selected: i == selectedIndex,
                                onTap: () {
                                  if (i == selectedIndex) return;
                                  HapticFeedback.selectionClick();
                                  onSelected(i);
                                },
                              ),
                            ),
                        ],
                      ),
                    ],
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

class _NavItem extends StatelessWidget {
  final _NavTab tab;
  final bool selected;
  final VoidCallback onTap;

  const _NavItem({required this.tab, required this.selected, required this.onTap});

  @override
  Widget build(BuildContext context) {
    final color = selected ? context.c.primary : context.c.ink2;
    return Semantics(
      button: true,
      selected: selected,
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTap: onTap,
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            AnimatedScale(
              scale: selected ? 1.12 : 1,
              duration: OliveMotion.move,
              curve: OliveMotion.settle,
              child: Icon(selected ? tab.activeIcon : tab.icon, size: 24, color: color),
            ),
            const SizedBox(height: 3),
            Text(
              tab.label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              textScaler: MediaQuery.textScalerOf(context).clamp(maxScaleFactor: 1.15),
              style: context.type.bodySmall?.copyWith(
                fontSize: 12,
                fontWeight: selected ? FontWeight.w700 : FontWeight.w500,
                color: color,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
