import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/errors/api_exception.dart';
import '../../../core/network/dio_client.dart';

class NotificationModel {
  final String id;
  final String type;
  final String title;
  final String message;
  final bool read;
  final String? createdAt;

  const NotificationModel({
    required this.id,
    required this.type,
    required this.title,
    required this.message,
    required this.read,
    this.createdAt,
  });

  factory NotificationModel.fromJson(Map<String, dynamic> json) => NotificationModel(
        id: json['id'].toString(),
        type: (json['type'] ?? '') as String,
        title: (json['title'] ?? '') as String,
        message: (json['message'] ?? '') as String,
        read: (json['read'] ?? false) as bool,
        createdAt: json['createdAt']?.toString(),
      );
}

final notificationRepositoryProvider = Provider<NotificationRepository>(
  (ref) => NotificationRepository(ref.watch(dioProvider)),
);

class NotificationRepository {
  final Dio _dio;

  NotificationRepository(this._dio);

  Future<List<NotificationModel>> listNotifications() async {
    try {
      final resp = await _dio.get('/api/notifications');
      return (resp.data as List)
          .map((e) => NotificationModel.fromJson(e as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }

  Future<void> markRead(String notificationId) async {
    try {
      await _dio.patch('/api/notifications/$notificationId/read');
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }
}
