import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:image_picker/image_picker.dart';

import '../../../core/errors/api_exception.dart';
import '../../../core/network/dio_client.dart';
import '../domain/plant_image_models.dart';

final plantImageRepositoryProvider = Provider<PlantImageRepository>(
  (ref) => PlantImageRepository(ref.watch(dioProvider)),
);

/// The photo of a diagnosis, kept while it is on screen.
final plantImageContentProvider = FutureProvider.autoDispose.family<Uint8List, String>(
  (ref, imageId) => ref.watch(plantImageRepositoryProvider).downloadImage(imageId),
);

class PlantImageRepository {
  final Dio _dio;

  PlantImageRepository(this._dio);

  Future<List<ParcelModel>> listParcels() async {
    try {
      final resp = await _dio.get('/api/parcels');
      return (resp.data as List)
          .map((e) => ParcelModel.fromJson(e as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }

  Future<ParcelModel> createParcel({
    required String name,
    String? region,
    String? oliveVariety,
    double? areaHectares,
  }) async {
    try {
      final resp = await _dio.post('/api/parcels', data: {
        'name': name.trim(),
        if (region != null && region.trim().isNotEmpty) 'region': region.trim(),
        if (oliveVariety != null && oliveVariety.trim().isNotEmpty)
          'oliveVariety': oliveVariety.trim(),
        if (areaHectares != null) 'areaHectares': areaHectares,
      });
      return ParcelModel.fromJson(resp.data as Map<String, dynamic>);
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }

  Future<PlantImageModel> uploadImage({
    required XFile file,
    required String parcelId,
    required String organType,
  }) async {
    try {
      final bytes = await file.readAsBytes();
      final filename = file.name.isNotEmpty ? file.name : 'olive_photo.jpg';
      final formData = FormData.fromMap({
        'file': MultipartFile.fromBytes(bytes, filename: filename),
        'parcelId': parcelId,
        'organType': organType,
      });
      final resp = await _dio.post('/api/plant-images', data: formData);
      return PlantImageModel.fromJson(resp.data as Map<String, dynamic>);
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }

  /// Private photo: the server only gives it to its owner, an agronomist or an
  /// administrator.
  Future<Uint8List> downloadImage(String imageId) async {
    try {
      final resp = await _dio.get<List<int>>(
        '/api/plant-images/$imageId/content',
        options: Options(
          responseType: ResponseType.bytes,
          headers: {'Accept': 'image/*, application/json'},
        ),
      );
      return Uint8List.fromList(resp.data ?? const []);
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }
}
