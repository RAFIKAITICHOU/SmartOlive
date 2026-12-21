import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/errors/api_exception.dart';
import '../../../core/network/dio_client.dart';

class ReviewQueueItemModel {
  final String diagnosisId;
  final String imageId;
  final String diagnosisStatus;
  final String? primaryDisease;
  final double? calibratedConfidence;
  final String? modelVersion;
  final bool uncertain;

  const ReviewQueueItemModel({
    required this.diagnosisId,
    required this.imageId,
    required this.diagnosisStatus,
    this.primaryDisease,
    this.calibratedConfidence,
    this.modelVersion,
    required this.uncertain,
  });

  factory ReviewQueueItemModel.fromJson(Map<String, dynamic> json) =>
      ReviewQueueItemModel(
        diagnosisId: json['diagnosisId'].toString(),
        imageId: json['imageId'].toString(),
        diagnosisStatus: (json['diagnosisStatus'] ?? '') as String,
        primaryDisease: json['primaryDisease']?.toString(),
        calibratedConfidence: (json['calibratedConfidence'] as num?)?.toDouble(),
        modelVersion: json['modelVersion']?.toString(),
        uncertain: (json['uncertain'] ?? false) as bool,
      );
}

final agronomistReviewRepositoryProvider = Provider<AgronomistReviewRepository>(
  (ref) => AgronomistReviewRepository(ref.watch(dioProvider)),
);

class AgronomistReviewRepository {
  final Dio _dio;

  AgronomistReviewRepository(this._dio);

  Future<List<ReviewQueueItemModel>> listPendingQueue() async {
    try {
      final resp = await _dio.get('/api/agronomist-reviews/queue');
      return (resp.data as List)
          .map((e) => ReviewQueueItemModel.fromJson(e as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }

  Future<void> submitDecision({
    required String diagnosisId,
    required String decision,
    String? correctedDisease,
    String? severityLevel,
    double? affectedAreaPct,
    String? comment,
  }) async {
    try {
      await _dio.post('/api/agronomist-reviews/$diagnosisId/decision', data: {
        'decision': decision,
        if (correctedDisease != null && correctedDisease.isNotEmpty)
          'correctedDisease': correctedDisease,
        if (severityLevel != null && severityLevel.isNotEmpty)
          'severityLevel': severityLevel,
        if (affectedAreaPct != null) 'affectedAreaPct': affectedAreaPct,
        if (comment != null && comment.trim().isNotEmpty) 'comment': comment.trim(),
      });
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }
}
