import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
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

    final created = await showDialog<bool>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setLocal) => AlertDialog(
          title: const Text('Habiliter un compte expert'),
          content: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                TextField(controller: nameCtrl, decoration: const InputDecoration(labelText: 'Nom complet')),
                const SizedBox(height: 10),
                TextField(controller: emailCtrl, decoration: const InputDecoration(labelText: 'Email')),
                const SizedBox(height: 10),
                TextField(
                  controller: passCtrl,
                  obscureText: true,
                  decoration: const InputDecoration(labelText: 'Mot de passe (min. 8 car.)'),
                ),
                const SizedBox(height: 10),
                DropdownButtonFormField<String>(
                  initialValue: role,
                  isExpanded: true,
                  decoration: const InputDecoration(labelText: 'Rôle'),
                  items: const [
                    DropdownMenuItem(value: 'ROLE_AGRONOMIST', child: Text('Agronome (ROLE_AGRONOMIST)', overflow: TextOverflow.ellipsis)),
                    DropdownMenuItem(value: 'ROLE_FARMER', child: Text('Agriculteur (ROLE_FARMER)', overflow: TextOverflow.ellipsis)),
                    DropdownMenuItem(value: 'ROLE_ADMIN', child: Text('Administrateur (ROLE_ADMIN)', overflow: TextOverflow.ellipsis)),
                  ],
                  onChanged: (v) => setLocal(() => role = v!),
                ),
              ],
            ),
          ),
          actions: [
            TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Annuler')),
            ElevatedButton(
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
              child: const Text('Créer'),
            ),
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
    return Scaffold(
      body: RefreshIndicator(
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
                : ListView.builder(
                    padding: const EdgeInsets.all(12),
                    itemCount: _users.length,
                    itemBuilder: (ctx, i) {
                      final u = _users[i];
                      return Card(
                        margin: const EdgeInsets.only(bottom: 8),
                        child: ListTile(
                          leading: const CircleAvatar(
                            backgroundColor: OliveColors.primary,
                            child: Icon(Icons.person, color: Colors.white),
                          ),
                          title: Text(u.fullName, style: const TextStyle(fontWeight: FontWeight.w600)),
                          subtitle: Text('${u.email}\n${u.roleDisplayFr}'),
                          isThreeLine: true,
                          trailing: Switch(
                            value: u.enabled,
                            onChanged: (val) async {
                              await ref.read(adminRepositoryProvider).setUserEnabled(u.id, val);
                              await _refresh();
                            },
                          ),
                        ),
                      );
                    },
                  ),
      ),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _showCreateAgronomistDialog,
        backgroundColor: OliveColors.primary,
        foregroundColor: Colors.white,
        icon: const Icon(Icons.person_add_alt_1),
        label: const Text('Nouvel expert'),
      ),
    );
  }
}
