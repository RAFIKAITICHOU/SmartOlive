import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/errors/api_exception.dart';
import '../../../core/network/dio_client.dart';
import '../domain/diagnosis_model.dart';

final diagnosisRepositoryProvider = Provider<DiagnosisRepository>(
  (ref) => DiagnosisRepository(ref.watch(dioProvider)),
);

class DiagnosisRepository {
  final Dio _dio;

  DiagnosisRepository(this._dio);

  Future<DiagnosisModel> requestDiagnosis(String imageId) async {
    const retryDelays = [
      Duration(milliseconds: 300),
      Duration(milliseconds: 600),
      Duration(milliseconds: 1000),
      Duration(milliseconds: 1500),
      Duration(milliseconds: 2200),
    ];

    for (var attempt = 0; attempt <= retryDelays.length; attempt++) {
      try {
        final resp = await _dio.post(
          '/api/disease-diagnoses',
          data: {'imageId': imageId},
          options: Options(headers: {'Idempotency-Key': 'diag-$imageId'}),
        );
        return DiagnosisModel.fromJson(resp.data as Map<String, dynamic>);
      } on DioException catch (e) {
        final canRetry = e.response?.statusCode == 404 && attempt < retryDelays.length;
        if (!canRetry) throw ApiException.fromDioError(e);
        await Future.delayed(retryDelays[attempt]);
      }
    }

    throw const ApiException('Impossible de lancer le diagnostic. Veuillez réessayer.');
  }

  Future<List<DiagnosisModel>> listDiagnoses() async {
    try {
      final resp = await _dio.get('/api/disease-diagnoses');
      return (resp.data as List)
          .map((e) => DiagnosisModel.fromJson(e as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }

  Future<DiagnosisModel> getDiagnosis(String id) async {
    try {
      final resp = await _dio.get('/api/disease-diagnoses/$id');
      return DiagnosisModel.fromJson(resp.data as Map<String, dynamic>);
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }
}
