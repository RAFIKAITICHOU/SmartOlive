import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/errors/api_exception.dart';
import '../../../core/network/dio_client.dart';

class AlertModel {
  final String id;
  final String diagnosisId;
  final String disease;
  final double? priorityScore;
  final String priorityLevel;
  final String status;
  final String? agronomistComment;
  final String? createdAt;

  const AlertModel({
    required this.id,
    required this.diagnosisId,
    required this.disease,
    this.priorityScore,
    required this.priorityLevel,
    required this.status,
    this.agronomistComment,
    this.createdAt,
  });

  factory AlertModel.fromJson(Map<String, dynamic> json) => AlertModel(
        id: json['id'].toString(),
        diagnosisId: json['diagnosisId'].toString(),
        disease: (json['disease'] ?? '') as String,
        priorityScore: (json['priorityScore'] as num?)?.toDouble(),
        priorityLevel: (json['priorityLevel'] ?? 'MEDIUM') as String,
        status: (json['status'] ?? 'ACTIVE') as String,
        agronomistComment: json['agronomistComment']?.toString(),
        createdAt: json['createdAt']?.toString(),
      );
}

final alertRepositoryProvider = Provider<AlertRepository>(
  (ref) => AlertRepository(ref.watch(dioProvider)),
);

class AlertRepository {
  final Dio _dio;

  AlertRepository(this._dio);

  Future<List<AlertModel>> listAlerts() async {
    try {
      final resp = await _dio.get('/api/alerts');
      return (resp.data as List)
          .map((e) => AlertModel.fromJson(e as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }

  Future<AlertModel> acknowledge(String alertId) async {
    try {
      final resp = await _dio.patch('/api/alerts/$alertId/acknowledge');
      return AlertModel.fromJson(resp.data as Map<String, dynamic>);
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }
}
