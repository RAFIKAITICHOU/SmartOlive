import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/ui_kit.dart';
import '../../authentication/domain/user_model.dart';
import '../data/admin_repository.dart';

class AdminUsersScreen extends ConsumerStatefulWidget {
  const AdminUsersScreen({super.key});

  @override
  ConsumerState<AdminUsersScreen> createState() => _AdminUsersScreenState();
}

class _AdminUsersScreenState extends ConsumerState<AdminUsersScreen> {
  List<UserProfile> _users = [];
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
      final list = await ref.read(adminRepositoryProvider).listUsers();
      setState(() => _users = list);
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _showCreateAgronomistDialog() async {
    final nameCtrl = TextEditingController();
    final emailCtrl = TextEditingController();
    final passCtrl = TextEditingController();
    String role = 'ROLE_AGRONOMIST';

    final created = await showOliveSheet<bool>(
      context: context,
      title: 'Nouveau compte',
      subtitle: 'Le compte est utilisable tout de suite.',
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setLocal) => Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            TextField(
              controller: nameCtrl,
              textCapitalization: TextCapitalization.words,
              textInputAction: TextInputAction.next,
              decoration: const InputDecoration(labelText: 'Nom complet'),
            ),
            const SizedBox(height: 12),
            TextField(
              controller: emailCtrl,
              keyboardType: TextInputType.emailAddress,
              textInputAction: TextInputAction.next,
              decoration: const InputDecoration(labelText: 'Email'),
            ),
            const SizedBox(height: 12),
            TextField(
              controller: passCtrl,
              obscureText: true,
              decoration: const InputDecoration(labelText: 'Mot de passe (min. 8 car.)'),
            ),
            const SectionTitle('Rôle', inset: 0),
            Segmented<String>(
              options: const [
                ('ROLE_AGRONOMIST', 'Agronome'),
                ('ROLE_FARMER', 'Agriculteur'),
                ('ROLE_ADMIN', 'Administrateur'),
              ],
              selected: role,
              onChanged: (value) => setLocal(() => role = value),
            ),
            const SizedBox(height: 28),
            PrimaryButton(
              label: 'Créer',
              onPressed: () async {
                if (nameCtrl.text.trim().length < 2 || passCtrl.text.length < 8) return;
                await ref.read(adminRepositoryProvider).createUser(
                      fullName: nameCtrl.text,
                      email: emailCtrl.text,
                      password: passCtrl.text,
                      role: role,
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
    if (created == true) {
      await _refresh();
    }
  }

  @override
  Widget build(BuildContext context) {
    return Stack(
      fit: StackFit.expand,
      children: [
        RefreshIndicator(
          onRefresh: _refresh,
          edgeOffset: MediaQuery.paddingOf(context).top,
          child: _loading
              ? const LoadingState()
              : _error != null
                  ? ErrorState(message: _error!, onRetry: _refresh)
                  : ListView(
                      physics: const AlwaysScrollableScrollPhysics(),
                      padding: pagePadding(context, extraBottom: 72),
                      children: [
                        GlassGroup(
                          children: [
                            for (final u in _users)
                              GlassRow(
                                key: ValueKey(u.id),
                                leading: InitialsAvatar(name: u.fullName, muted: !u.enabled),
                                title: u.fullName,
                                detail: Text(
                                  u.enabled
                                      ? '${u.roleDisplayFr}\n${u.email}'
                                      : '${u.roleDisplayFr}, désactivé\n${u.email}',
                                  style: context.type.bodySmall,
                                ),
                                trailing: Semantics(
                                  label: 'Compte de ${u.fullName}',
                                  child: Switch(
                                    value: u.enabled,
                                    onChanged: (val) async {
                                      await ref
                                          .read(adminRepositoryProvider)
                                          .setUserEnabled(u.id, val);
                                      await _refresh();
                                    },
                                  ),
                                ),
                              ),
                          ],
                        ),
                      ],
                    ),
        ),
        Positioned(
          left: 20,
          right: 20,
          bottom: MediaQuery.paddingOf(context).bottom + 16,
          child: PrimaryButton(
            label: 'Nouvel expert',
            icon: Icons.add_rounded,
            onPressed: _showCreateAgronomistDialog,
          ),
        ),
      ],
    );
  }
}
