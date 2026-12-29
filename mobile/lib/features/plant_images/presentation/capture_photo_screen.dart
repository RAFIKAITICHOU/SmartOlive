import 'dart:typed_data';
import 'dart:ui' as ui;

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:image_picker/image_picker.dart';

import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/charts.dart';
import '../../../core/widgets/grove.dart';
import '../../../core/widgets/ui_kit.dart';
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

    final created = await showOliveSheet<bool>(
      context: context,
      title: 'Nouvelle parcelle',
      builder: (ctx) => Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          TextField(
            controller: nameCtrl,
            textCapitalization: TextCapitalization.sentences,
            textInputAction: TextInputAction.next,
            decoration: const InputDecoration(labelText: 'Nom de la parcelle *'),
          ),
          const SizedBox(height: 12),
          TextField(
            controller: regionCtrl,
            textInputAction: TextInputAction.next,
            decoration: const InputDecoration(labelText: 'Région'),
          ),
          const SizedBox(height: 12),
          TextField(
            controller: varietyCtrl,
            decoration: const InputDecoration(labelText: 'Variété d\'olivier'),
          ),
          const SizedBox(height: 24),
          PrimaryButton(
            label: 'Créer',
            onPressed: () async {
              if (nameCtrl.text.trim().length < 2) return;
              await ref.read(plantImageRepositoryProvider).createParcel(
                    name: nameCtrl.text,
                    region: regionCtrl.text,
                    oliveVariety: varietyCtrl.text,
                  );
              if (ctx.mounted) Navigator.pop(ctx, true);
            },
          ),
          const SizedBox(height: 4),
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Annuler')),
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

      // DiagnosisRepository retries briefly while RabbitMQ registers the uploaded image.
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

  Future<void> _chooseParcel() async {
    await showOliveSheet<void>(
      context: context,
      title: 'Choisir une parcelle',
      builder: (ctx) => Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          SheetGroup(
            children: [
              for (final p in _parcels)
                ChoiceRow(
                  label: p.name,
                  detail: _parcelDetail(p),
                  selected: p.id == _selectedParcelId,
                  onTap: () {
                    setState(() => _selectedParcelId = p.id);
                    Navigator.pop(ctx);
                  },
                ),
            ],
          ),
          const SizedBox(height: 20),
          PrimaryButton(
            label: 'Ajouter une parcelle',
            icon: Icons.add_rounded,
            quiet: true,
            onPressed: () {
              Navigator.pop(ctx);
              _showCreateParcelDialog();
            },
          ),
        ],
      ),
    );
  }

  String? _parcelDetail(ParcelModel p) {
    final parts = [p.region, p.oliveVariety].whereType<String>().where((s) => s.isNotEmpty);
    return parts.isEmpty ? null : parts.join(', ');
  }

  @override
  Widget build(BuildContext context) {
    final missing = _pickedFile == null
        ? 'Ajoutez une photo pour continuer.'
        : _selectedParcelId == null
            ? 'Ajoutez une parcelle pour continuer.'
            : null;

    return RefreshIndicator(
      onRefresh: _loadParcels,
      edgeOffset: MediaQuery.paddingOf(context).top,
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: pagePadding(context),
        children: [
          PhotoStage(
            bytes: _pickedBytes,
            organ: _organType,
            scanning: _uploading,
            accepted: _lastUpload?.isValid ?? false,
            onCamera: _uploading ? null : () => _pickImage(ImageSource.camera),
            onGallery: _uploading ? null : () => _pickImage(ImageSource.gallery),
          ),
          const SizedBox(height: 16),
          Glass(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Padding(
                  padding: const EdgeInsets.fromLTRB(12, 12, 12, 4),
                  child: Semantics(
                    label: 'Organe photographié',
                    child: Segmented<String>(
                      options: const [('LEAF', 'Feuille'), ('FRUIT', 'Fruit'), ('TREE', 'Arbre')],
                      selected: _organType,
                      onChanged: (value) => setState(() => _organType = value),
                    ),
                  ),
                ),
                _parcelRow(context),
              ],
            ),
          ),
          AnimatedSize(
            duration: OliveMotion.move,
            curve: OliveMotion.settle,
            alignment: Alignment.topCenter,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                if (_error != null)
                  Padding(
                    padding: const EdgeInsets.fromLTRB(4, 16, 4, 0),
                    child: Note(_error!, tone: NoteTone.danger),
                  ),
                if (_lastUpload != null && !_lastUpload!.isValid)
                  const Padding(
                    padding: EdgeInsets.fromLTRB(4, 12, 4, 0),
                    child: Note(
                      'Conseil : assurez-vous d\'avoir une bonne lumière naturelle, une mise au point nette et une résolution minimale de 224×224 px.',
                    ),
                  ),
                if (_statusMessage != null)
                  Padding(
                    padding: const EdgeInsets.fromLTRB(4, 16, 4, 0),
                    child: Note(_statusMessage!, tone: NoteTone.success),
                  ),
              ],
            ),
          ),
          const SizedBox(height: 16),
          PrimaryButton(
            label: _uploading ? 'Analyse en cours...' : 'Lancer le diagnostic',
            busy: _uploading,
            onPressed: (_uploading || _pickedFile == null || _selectedParcelId == null)
                ? null
                : _uploadAndDiagnose,
          ),
          if (!_uploading && !_loadingParcels && missing != null) ...[
            const SizedBox(height: 10),
            Text(missing, textAlign: TextAlign.center, style: context.type.bodySmall),
          ],
        ],
      ),
    );
  }

  Widget _parcelRow(BuildContext context) {
    final c = context.c;
    if (_loadingParcels) {
      return SizedBox(
        height: 76,
        child: Center(
          child: SizedBox.square(
            dimension: 22,
            child: CircularProgressIndicator(strokeWidth: 2.4, color: c.primary),
          ),
        ),
      );
    }
    if (_parcels.isEmpty) {
      return GlassRow(
        leading: Icon(Icons.add_rounded, color: c.primary),
        title: 'Créer ma première parcelle',
        detail: Text(
          'Elle est nécessaire pour envoyer une photo.',
          style: context.type.bodySmall,
        ),
        onTap: _showCreateParcelDialog,
      );
    }
    final selected = _parcels.where((p) => p.id == _selectedParcelId).toList();
    final p = selected.isEmpty ? null : selected.first;
    final detail = p == null ? null : _parcelDetail(p);
    return GlassRow(
      leading: Icon(Icons.landscape_outlined, color: c.ink2),
      title: p?.name ?? 'Choisir une parcelle',
      detail: detail == null
          ? null
          : Text(
              detail,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: context.type.bodySmall,
            ),
      trailing: Icon(Icons.unfold_more_rounded, color: c.ink2),
      onTap: _chooseParcel,
    );
  }
}

/// The viewfinder: a drawing shows what to frame, then the photo takes its
/// place. While the photo is processed, the progress is told on the photo.
class PhotoStage extends StatefulWidget {
  final Uint8List? bytes;
  final String organ;
  final bool scanning;

  /// The server has accepted the photo; the diagnosis is being requested.
  final bool accepted;
  final VoidCallback? onCamera;
  final VoidCallback? onGallery;

  const PhotoStage({
    super.key,
    required this.bytes,
    this.organ = 'LEAF',
    required this.scanning,
    this.accepted = false,
    required this.onCamera,
    required this.onGallery,
  });

  @override
  State<PhotoStage> createState() => _PhotoStageState();
}

class _PhotoStageState extends State<PhotoStage> {
  PhotoTones? _tones;

  @override
  void initState() {
    super.initState();
    _measure();
  }

  @override
  void didUpdateWidget(PhotoStage old) {
    super.didUpdateWidget(old);
    if (!identical(old.bytes, widget.bytes)) _measure();
    if (widget.scanning && !old.scanning) {
      // The button is at the bottom of the page: bring the photo back in view.
      WidgetsBinding.instance.addPostFrameCallback((_) {
        if (!mounted) return;
        final still = MediaQuery.maybeDisableAnimationsOf(context) ?? false;
        Scrollable.maybeOf(context)?.position.animateTo(
              0,
              duration: still ? const Duration(milliseconds: 1) : OliveMotion.enter,
              curve: OliveMotion.settle,
            );
      });
    }
  }

  Future<void> _measure() async {
    final bytes = widget.bytes;
    _tones = null;
    if (bytes == null) return;
    final tones = await PhotoTones.measure(bytes);
    if (mounted && identical(bytes, widget.bytes)) setState(() => _tones = tones);
  }

  @override
  Widget build(BuildContext context) {
    final photo = widget.bytes;
    final c = context.c;
    return Glass(
      child: AnimatedContainer(
        duration: OliveMotion.move,
        curve: OliveMotion.settle,
        height: widget.scanning ? 440 : 340,
        child: Stack(
          fit: StackFit.expand,
          children: [
            if (photo == null)
              Padding(
                padding: const EdgeInsets.only(bottom: 92),
                child: _Guide(organ: widget.organ),
              )
            else ...[
              Image.memory(
                photo,
                fit: BoxFit.cover,
                gaplessPlayback: true,
                semanticLabel: 'Photo choisie',
              ),
              const DecoratedBox(
                decoration: BoxDecoration(
                  gradient: LinearGradient(
                    begin: Alignment.topCenter,
                    end: Alignment.bottomCenter,
                    colors: [Color(0x00000000), Color(0x00000000), Color(0x8C0A1410)],
                    stops: [0, 0.6, 1],
                  ),
                ),
              ),
            ],
            // The marks stop above the controls.
            AnimatedPositioned(
              duration: OliveMotion.move,
              curve: OliveMotion.settle,
              left: 0,
              top: 0,
              right: 0,
              bottom: widget.scanning ? 162 : 84,
              child: IgnorePointer(
                child: CustomPaint(
                  painter: _FramePainter(photo == null ? c.ink2 : Colors.white),
                ),
              ),
            ),
            if (widget.scanning)
              const Positioned.fill(bottom: 170, child: IgnorePointer(child: _ScanLine())),
            Positioned(
              left: 12,
              right: 12,
              bottom: 12,
              child: widget.scanning
                  ? Arrive(
                      from: const Offset(0, 80),
                      child: _Progress(accepted: widget.accepted, tones: _tones),
                    )
                  : _controls(context, photo != null),
            ),
          ],
        ),
      ),
    );
  }

  Widget _controls(BuildContext context, bool onPhoto) {
    final c = context.c;
    final ink = onPhoto ? Colors.white : c.ink;
    return SizedBox(
      height: 80,
      child: Stack(
        alignment: Alignment.center,
        children: [
          Align(
            alignment: Alignment.centerLeft,
            child: Padding(
              padding: const EdgeInsets.only(left: 8),
              child: Pressable(
                onTap: widget.onGallery,
                child: Container(
                  height: 48,
                  padding: const EdgeInsets.symmetric(horizontal: 16),
                  decoration: BoxDecoration(
                    color: onPhoto ? const Color(0x66101A14) : c.field,
                    borderRadius: BorderRadius.circular(24),
                    border: Border.all(color: onPhoto ? const Color(0x4DFFFFFF) : c.line),
                  ),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Icon(Icons.photo_library_outlined, size: 19, color: ink),
                      const SizedBox(width: 8),
                      Text(
                        'Galerie',
                        textScaler: MediaQuery.textScalerOf(context).clamp(maxScaleFactor: 1.1),
                        style: context.type.bodySmall?.copyWith(
                          color: ink,
                          fontWeight: FontWeight.w600,
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
          Pressable(
            label: onPhoto ? 'Reprendre la photo' : 'Prendre une photo',
            onTap: widget.onCamera,
            child: Container(
              width: 76,
              height: 76,
              padding: const EdgeInsets.all(5),
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                border: Border.all(width: 3, color: onPhoto ? Colors.white : c.primary),
              ),
              child: DecoratedBox(
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  color: onPhoto ? Colors.white : c.primary,
                ),
                child: Icon(
                  onPhoto ? Icons.refresh_rounded : Icons.photo_camera_rounded,
                  size: 28,
                  color: onPhoto ? const Color(0xFF17251A) : c.onPrimary,
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// What to frame, drawn in one line, and how close to stand.
class _Guide extends StatelessWidget {
  final String organ;

  const _Guide({required this.organ});

  @override
  Widget build(BuildContext context) {
    final advice = switch (organ) {
      'FRUIT' => 'Approchez-vous d\'une seule olive',
      'TREE' => 'Prenez l\'arbre en entier',
      _ => 'Approchez-vous d\'une seule feuille',
    };
    return Column(
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        const SizedBox(height: 12),
        TweenAnimationBuilder<double>(
          key: ValueKey(organ),
          tween: Tween(begin: 0, end: 1),
          duration: context.still ? Duration.zero : const Duration(milliseconds: 900),
          curve: Curves.easeInOutCubic,
          builder: (context, t, _) => CustomPaint(
            size: const Size(190, 120),
            painter: _GuidePainter(organ, t, context.c.primary),
          ),
        ),
        const SizedBox(height: 16),
        Text(advice, style: context.type.bodySmall),
      ],
    );
  }
}

/// The line draws itself, like a pencil sketch.
class _GuidePainter extends CustomPainter {
  final String organ;
  final double t;
  final Color color;

  const _GuidePainter(this.organ, this.t, this.color);

  static Path _shape(String organ) {
    switch (organ) {
      case 'FRUIT':
        return Path()
          ..addOval(const Rect.fromLTWH(62, 28, 66, 88))
          ..moveTo(95, 28)
          ..quadraticBezierTo(96, 16, 104, 6)
          ..moveTo(100, 14)
          ..cubicTo(116, 0, 140, 0, 156, 10)
          ..cubicTo(138, 22, 116, 24, 100, 14);
      case 'TREE':
        return Path()
          ..moveTo(88, 116)
          ..cubicTo(92, 98, 90, 88, 84, 78)
          ..cubicTo(50, 84, 34, 58, 52, 42)
          ..cubicTo(50, 18, 82, 6, 98, 18)
          ..cubicTo(120, 4, 148, 22, 142, 44)
          ..cubicTo(160, 62, 136, 86, 106, 78)
          ..cubicTo(102, 90, 100, 100, 106, 116)
          ..moveTo(66, 116)
          ..lineTo(128, 116);
      default:
        return Path()
          ..moveTo(4, 72)
          ..lineTo(22, 67)
          ..cubicTo(58, 22, 132, 14, 184, 44)
          ..cubicTo(140, 92, 62, 98, 22, 67)
          ..cubicTo(70, 58, 128, 48, 184, 44);
    }
  }

  @override
  void paint(Canvas canvas, Size size) {
    final path = _shape(organ);
    canvas.drawPath(path, Paint()..color = color.withValues(alpha: 0.10 * t));
    final pen = Paint()
      ..color = color
      ..style = PaintingStyle.stroke
      ..strokeWidth = 2.4
      ..strokeCap = StrokeCap.round
      ..strokeJoin = StrokeJoin.round;
    for (final m in path.computeMetrics()) {
      canvas.drawPath(m.extractPath(0, m.length * t), pen);
    }
  }

  @override
  bool shouldRepaint(_GuidePainter old) =>
      old.t != t || old.organ != organ || old.color != color;
}

/// What is happening to the photo: the step the application really is at, and
/// the light of the photo, measured on its pixels.
class _Progress extends StatelessWidget {
  final bool accepted;
  final PhotoTones? tones;

  const _Progress({required this.accepted, required this.tones});

  static const _lime = Color(0xFFC9E56A);

  @override
  Widget build(BuildContext context) {
    final small = context.type.bodySmall?.copyWith(color: const Color(0xFFD3DECF));
    return ClipRRect(
      borderRadius: BorderRadius.circular(20),
      child: BackdropFilter(
        filter: ui.ImageFilter.blur(sigmaX: 18, sigmaY: 18),
        child: Container(
          padding: const EdgeInsets.fromLTRB(16, 14, 16, 12),
          decoration: BoxDecoration(
            color: const Color(0x8C0E1A13),
            borderRadius: BorderRadius.circular(20),
            border: Border.all(color: const Color(0x40FFFFFF)),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Row(
                children: [
                  Expanded(
                    child: Text(
                      accepted ? 'Demande d\'analyse à l\'IA' : 'Envoi et contrôle de la photo',
                      style: context.type.titleMedium?.copyWith(color: Colors.white),
                    ),
                  ),
                  Text(accepted ? '2 sur 2' : '1 sur 2', style: small),
                ],
              ),
              const SizedBox(height: 10),
              Row(
                children: [
                  Expanded(child: _StepBar(done: accepted, active: !accepted, color: _lime)),
                  const SizedBox(width: 4),
                  Expanded(child: _StepBar(done: false, active: accepted, color: _lime)),
                ],
              ),
              if (tones != null) ...[
                const SizedBox(height: 14),
                PhotoTonesChart(tones: tones!, color: _lime, height: 62, labelStyle: small),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

/// A step: empty, crossed by a light while it runs, then full.
class _StepBar extends StatefulWidget {
  final bool done;
  final bool active;
  final Color color;

  const _StepBar({required this.done, required this.active, required this.color});

  @override
  State<_StepBar> createState() => _StepBarState();
}

class _StepBarState extends State<_StepBar> with SingleTickerProviderStateMixin {
  late final AnimationController _run = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 1300),
  );

  void _sync() {
    if (widget.active && !context.still) {
      if (!_run.isAnimating) _run.repeat();
    } else {
      _run.stop();
    }
  }

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _sync();
  }

  @override
  void didUpdateWidget(_StepBar old) {
    super.didUpdateWidget(old);
    _sync();
  }

  @override
  void dispose() {
    _run.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return ClipRRect(
      borderRadius: BorderRadius.circular(2),
      child: Container(
        height: 4,
        color: Colors.white.withValues(alpha: 0.2),
        child: widget.done
            ? ColoredBox(color: widget.color)
            : widget.active
                ? AnimatedBuilder(
                    animation: _run,
                    builder: (context, child) => Align(
                      alignment: Alignment(-1.8 + 3.6 * Curves.easeInOut.transform(_run.value), 0),
                      child: child,
                    ),
                    child: FractionallySizedBox(
                      widthFactor: 0.45,
                      heightFactor: 1,
                      child: ColoredBox(color: widget.color),
                    ),
                  )
                : null,
      ),
    );
  }
}

class _FramePainter extends CustomPainter {
  final Color color;

  const _FramePainter(this.color);

  @override
  void paint(Canvas canvas, Size size) {
    const inset = 20.0;
    const arm = 20.0;
    const r = 8.0;
    final paint = Paint()
      ..color = color
      ..style = PaintingStyle.stroke
      ..strokeWidth = 2.4
      ..strokeCap = StrokeCap.round;
    for (final right in [false, true]) {
      for (final bottom in [false, true]) {
        canvas
          ..save()
          ..translate(right ? size.width - inset : inset, bottom ? size.height - inset : inset)
          ..scale(right ? -1 : 1, bottom ? -1 : 1)
          ..drawPath(
            Path()
              ..moveTo(0, arm)
              ..lineTo(0, r)
              ..quadraticBezierTo(0, 0, r, 0)
              ..lineTo(arm, 0),
            paint,
          )
          ..restore();
      }
    }
  }

  @override
  bool shouldRepaint(_FramePainter old) => old.color != color;
}

class _ScanLine extends StatefulWidget {
  const _ScanLine();

  @override
  State<_ScanLine> createState() => _ScanLineState();
}

class _ScanLineState extends State<_ScanLine> with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 1500),
  );

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (MediaQuery.maybeDisableAnimationsOf(context) ?? false) {
      _controller
        ..stop()
        ..value = 0.5;
    } else if (!_controller.isAnimating) {
      _controller.repeat(reverse: true);
    }
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    const lime = Color(0xFFC9E56A);
    return AnimatedBuilder(
      animation: _controller,
      builder: (context, child) => Align(
        alignment: Alignment(0, -0.88 + 1.8 * Curves.easeInOut.transform(_controller.value)),
        child: child,
      ),
      child: Container(
        height: 3,
        margin: const EdgeInsets.symmetric(horizontal: 20),
        decoration: BoxDecoration(
          color: lime,
          borderRadius: BorderRadius.circular(2),
          boxShadow: [BoxShadow(color: lime.withValues(alpha: 0.6), blurRadius: 20, spreadRadius: 4)],
        ),
      ),
    );
  }
}
