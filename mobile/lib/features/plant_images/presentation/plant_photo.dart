import 'dart:typed_data';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/smart_olive_logo.dart';
import '../../../core/widgets/ui_kit.dart';
import '../data/plant_image_repository.dart';

/// The photo sent by the farmer, for the farmer and for the agronomist who has
/// to judge it. A touch opens it full screen, where it can be enlarged to look
/// at a lesion.
class PlantPhoto extends ConsumerWidget {
  final String imageId;

  const PlantPhoto({super.key, required this.imageId});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final photo = ref.watch(plantImageContentProvider(imageId));
    return ClipRRect(
      borderRadius: BorderRadius.circular(OliveRadius.control),
      child: SizedBox(
        height: 260,
        child: ColoredBox(
          color: context.c.field,
          child: photo.when(
            skipLoadingOnRefresh: false,
            loading: () => const Center(child: SmartOliveLogo(size: 56, breathing: true)),
            error: (_, __) => _Unavailable(
              onRetry: () => ref.invalidate(plantImageContentProvider(imageId)),
            ),
            data: (bytes) => _Preview(
              bytes: bytes,
              onRetry: () => ref.invalidate(plantImageContentProvider(imageId)),
            ),
          ),
        ),
      ),
    );
  }
}

class _Preview extends StatelessWidget {
  final Uint8List bytes;
  final VoidCallback onRetry;

  const _Preview({required this.bytes, required this.onRetry});

  @override
  Widget build(BuildContext context) {
    return Pressable(
      label: 'Agrandir la photo',
      onTap: () => Navigator.of(context, rootNavigator: true).push(
        PageRouteBuilder<void>(
          opaque: false,
          barrierColor: Colors.black,
          pageBuilder: (_, __, ___) => _FullPhoto(bytes: bytes),
          transitionsBuilder: (_, animation, __, child) =>
              FadeTransition(opacity: animation, child: child),
        ),
      ),
      child: Stack(
        fit: StackFit.expand,
        children: [
          Image.memory(
            bytes,
            fit: BoxFit.cover,
            semanticLabel: 'Photo envoyée par l\'agriculteur',
            errorBuilder: (_, __, ___) => _Unavailable(onRetry: onRetry),
          ),
          Positioned(
            right: 12,
            bottom: 12,
            child: Container(
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
              decoration: BoxDecoration(
                color: const Color(0xA6101A14),
                borderRadius: BorderRadius.circular(20),
              ),
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  const Icon(Icons.zoom_in_rounded, size: 18, color: Colors.white),
                  const SizedBox(width: 6),
                  Text('Agrandir', style: context.type.bodySmall?.copyWith(color: Colors.white)),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// The page stays usable: the photo helps, it does not block.
class _Unavailable extends StatelessWidget {
  final VoidCallback onRetry;

  const _Unavailable({required this.onRetry});

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(Icons.image_not_supported_outlined, size: 32, color: context.c.ink2),
            const SizedBox(height: 10),
            Text(
              'La photo n\'a pas pu être chargée.',
              textAlign: TextAlign.center,
              style: context.type.bodySmall,
            ),
            TextButton(onPressed: onRetry, child: const Text('Réessayer')),
          ],
        ),
      ),
    );
  }
}

class _FullPhoto extends StatelessWidget {
  final Uint8List bytes;

  const _FullPhoto({required this.bytes});

  @override
  Widget build(BuildContext context) {
    return Material(
      color: Colors.black,
      child: Stack(
        fit: StackFit.expand,
        children: [
          InteractiveViewer(
            maxScale: 6,
            child: Image.memory(bytes, fit: BoxFit.contain, semanticLabel: 'Photo agrandie'),
          ),
          SafeArea(
            child: Align(
              alignment: Alignment.topRight,
              child: Padding(
                padding: const EdgeInsets.all(12),
                child: IconButton.filled(
                  tooltip: 'Fermer la photo',
                  style: IconButton.styleFrom(
                    backgroundColor: const Color(0xA6202A24),
                    foregroundColor: Colors.white,
                    minimumSize: const Size(48, 48),
                  ),
                  icon: const Icon(Icons.close_rounded),
                  onPressed: () => Navigator.of(context).pop(),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}
