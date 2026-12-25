import 'dart:typed_data';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:image_picker/image_picker.dart';

import '../../../core/theme/app_theme.dart';
import '../../diagnosis/data/diagnosis_repository.dart';
import '../data/plant_image_repository.dart';
import '../domain/plant_image_models.dart';

class CapturePhotoScreen extends ConsumerStatefulWidget {
  final VoidCallback? onDiagnosisCreated;

  const CapturePhotoScreen({super.key, this.onDiagnosisCreated});

  @override
  ConsumerState<CapturePhotoScreen> createState() => _CapturePhotoScreenState();
}

class _CapturePhotoScreenState extends ConsumerState<CapturePhotoScreen> {
  final _picker = ImagePicker();
  List<ParcelModel> _parcels = [];
  String? _selectedParcelId;
  String _organType = 'LEAF';
  XFile? _pickedFile;
  Uint8List? _pickedBytes;
  bool _loadingParcels = true;
  bool _uploading = false;
  PlantImageModel? _lastUpload;
  String? _statusMessage;
  String? _error;

  @override
  void initState() {
    super.initState();
    _loadParcels();
  }

  Future<void> _loadParcels() async {
    setState(() {
      _loadingParcels = true;
      _error = null;
    });
    try {
      final list = await ref.read(plantImageRepositoryProvider).listParcels();
      setState(() {
        _parcels = list;
        if (_parcels.isNotEmpty && _selectedParcelId == null) {
          _selectedParcelId = _parcels.first.id;
        }
      });
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loadingParcels = false);
    }
  }

  Future<void> _showCreateParcelDialog() async {
    final nameCtrl = TextEditingController();
    final regionCtrl = TextEditingController(text: 'Marrakech-Safi');
    final varietyCtrl = TextEditingController(text: 'Picholine Marocaine');

    final created = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Nouvelle parcelle'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            TextField(
              controller: nameCtrl,
              decoration: const InputDecoration(labelText: 'Nom de la parcelle *'),
            ),
            const SizedBox(height: 10),
            TextField(
              controller: regionCtrl,
              decoration: const InputDecoration(labelText: 'Région'),
            ),
            const SizedBox(height: 10),
            TextField(
              controller: varietyCtrl,
              decoration: const InputDecoration(labelText: 'Variété d\'olivier'),
            ),
          ],
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Annuler')),
          ElevatedButton(
            onPressed: () async {
              if (nameCtrl.text.trim().length < 2) return;
              await ref.read(plantImageRepositoryProvider).createParcel(
                    name: nameCtrl.text,
                    region: regionCtrl.text,
                    oliveVariety: varietyCtrl.text,
                  );
              if (ctx.mounted) Navigator.pop(ctx, true);
            },
            child: const Text('Créer'),
          ),
        ],
      ),
    );
    if (created == true) {
      await _loadParcels();
    }
  }

  Future<void> _pickImage(ImageSource source) async {
    final picked = await _picker.pickImage(source: source, imageQuality: 92);
    if (picked != null) {
      final bytes = await picked.readAsBytes();
      setState(() {
        _pickedFile = picked;
        _pickedBytes = bytes;
        _lastUpload = null;
        _statusMessage = null;
        _error = null;
      });
    }
  }

  Future<void> _uploadAndDiagnose() async {
    if (_selectedParcelId == null || _pickedFile == null) return;
    setState(() {
      _uploading = true;
      _error = null;
      _statusMessage = null;
    });

    try {
      final uploaded = await ref.read(plantImageRepositoryProvider).uploadImage(
            file: _pickedFile!,
            parcelId: _selectedParcelId!,
            organType: _organType,
          );
      setState(() => _lastUpload = uploaded);

      if (!uploaded.isValid) {
        setState(() {
          _error =
              'Image refusée (${uploaded.qualityStatus}) : ${uploaded.rejectionReason ?? 'Qualité insuffisante'}. Reprenez une photo nette et bien éclairée.';
        });
        return;
      }

      // Brief wait for RabbitMQ image.uploaded read-model propagation then request diagnosis
      await Future.delayed(const Duration(milliseconds: 600));
      final diag = await ref.read(diagnosisRepositoryProvider).requestDiagnosis(uploaded.id);
      setState(() {
        _statusMessage =
            'Photo validée (score ${(uploaded.qualityScore ?? 0).toStringAsFixed(2)}) et analyse IA lancée (statut : ${diag.status}). Consultez l\'onglet Diagnostics.';
      });
      widget.onDiagnosisCreated?.call();
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _uploading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return RefreshIndicator(
      onRefresh: _loadParcels,
      child: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      const Text(
                        '1. Sélectionner une parcelle',
                        style: TextStyle(fontWeight: FontWeight.bold, fontSize: 16),
                      ),
                      TextButton.icon(
                        onPressed: _showCreateParcelDialog,
                        icon: const Icon(Icons.add),
                        label: const Text('Ajouter'),
                      ),
                    ],
                  ),
                  const SizedBox(height: 8),
                  if (_loadingParcels)
                    const LinearProgressIndicator()
                  else if (_parcels.isEmpty)
                    const Text(
                      'Aucune parcelle enregistrée. Créez votre première parcelle pour envoyer une photo.',
                      style: TextStyle(color: OliveColors.textSecondary),
                    )
                  else
                    DropdownButtonFormField<String>(
                      initialValue: _selectedParcelId,
                      isExpanded: true,
                      decoration: const InputDecoration(labelText: 'Parcelle'),
                      items: _parcels
                          .map((p) => DropdownMenuItem(
                                value: p.id,
                                child: Text('${p.name}${p.region != null ? ' (${p.region})' : ''}'),
                              ))
                          .toList(),
                      onChanged: (v) => setState(() => _selectedParcelId = v),
                    ),
                  const SizedBox(height: 14),
                  const Text('Organe photographié', style: TextStyle(fontWeight: FontWeight.w600)),
                  const SizedBox(height: 8),
                  SegmentedButton<String>(
                    segments: const [
                      ButtonSegment(value: 'LEAF', label: Text('Feuille'), icon: Icon(Icons.eco)),
                      ButtonSegment(value: 'FRUIT', label: Text('Fruit'), icon: Icon(Icons.circle)),
                      ButtonSegment(value: 'TREE', label: Text('Arbre'), icon: Icon(Icons.park)),
                    ],
                    selected: {_organType},
                    onSelectionChanged: (s) => setState(() => _organType = s.first),
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 12),
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const Text(
                    '2. Capturer ou importer une photo',
                    style: TextStyle(fontWeight: FontWeight.bold, fontSize: 16),
                  ),
                  const SizedBox(height: 12),
                  Row(
                    children: [
                      Expanded(
                        child: OutlinedButton.icon(
                          onPressed: _uploading ? null : () => _pickImage(ImageSource.camera),
                          icon: const Icon(Icons.camera_alt_outlined),
                          label: const Text('Caméra'),
                        ),
                      ),
                      const SizedBox(width: 10),
                      Expanded(
                        child: OutlinedButton.icon(
                          onPressed: _uploading ? null : () => _pickImage(ImageSource.gallery),
                          icon: const Icon(Icons.photo_library_outlined),
                          label: const Text('Galerie'),
                        ),
                      ),
                    ],
                  ),
                  if (_pickedBytes != null) ...[
                    const SizedBox(height: 14),
                    ClipRRect(
                      borderRadius: BorderRadius.circular(12),
                      child: Image.memory(
                        _pickedBytes!,
                        height: 220,
                        fit: BoxFit.cover,
                      ),
                    ),
                  ],
                  const SizedBox(height: 16),
                  ElevatedButton.icon(
                    onPressed: (_uploading || _pickedFile == null || _selectedParcelId == null)
                        ? null
                        : _uploadAndDiagnose,
                    icon: _uploading
                        ? const SizedBox(
                            height: 18,
                            width: 18,
                            child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white),
                          )
                        : const Icon(Icons.biotech_outlined),
                    label: Text(_uploading ? 'Analyse en cours...' : 'Contrôler & Lancer le diagnostic IA'),
                  ),
                  if (_error != null) ...[
                    const SizedBox(height: 12),
                    Container(
                      padding: const EdgeInsets.all(12),
                      decoration: BoxDecoration(
                        color: OliveColors.danger.withValues(alpha: 0.1),
                        borderRadius: BorderRadius.circular(10),
                      ),
                      child: Text(_error!, style: const TextStyle(color: OliveColors.danger)),
                    ),
                  ],
                  if (_statusMessage != null) ...[
                    const SizedBox(height: 12),
                    Container(
                      padding: const EdgeInsets.all(12),
                      decoration: BoxDecoration(
                        color: OliveColors.primary.withValues(alpha: 0.1),
                        borderRadius: BorderRadius.circular(10),
                      ),
                      child: Text(_statusMessage!, style: const TextStyle(color: OliveColors.primaryDark)),
                    ),
                  ],
                  if (_lastUpload != null && !_lastUpload!.isValid) ...[
                    const SizedBox(height: 8),
                    const Text(
                      'Conseil : assurez-vous d\'avoir une bonne lumière naturelle, une mise au point nette et une résolution minimale de 224×224 px.',
                      style: TextStyle(fontSize: 12, color: OliveColors.textSecondary),
                    ),
                  ],
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}
