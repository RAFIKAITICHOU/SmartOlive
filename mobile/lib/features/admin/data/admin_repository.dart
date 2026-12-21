import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/errors/api_exception.dart';
import '../../../core/network/dio_client.dart';
import '../../authentication/domain/user_model.dart';

final adminRepositoryProvider = Provider<AdminRepository>(
  (ref) => AdminRepository(ref.watch(dioProvider)),
);

class AdminRepository {
  final Dio _dio;

  AdminRepository(this._dio);

  Future<List<UserProfile>> listUsers() async {
    try {
      final resp = await _dio.get('/api/auth/admin/users');
      return (resp.data as List)
          .map((e) => UserProfile.fromJson(e as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }

  Future<UserProfile> createUser({
    required String fullName,
    required String email,
    required String password,
    required String role,
  }) async {
    try {
      final resp = await _dio.post('/api/auth/admin/users', data: {
        'fullName': fullName.trim(),
        'email': email.trim(),
        'password': password,
        'role': role,
      });
      return UserProfile.fromJson(resp.data as Map<String, dynamic>);
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }

  Future<UserProfile> setUserEnabled(String userId, bool enabled) async {
    try {
      final resp = await _dio.patch('/api/auth/admin/users/$userId/status', data: {
        'enabled': enabled,
      });
      return UserProfile.fromJson(resp.data as Map<String, dynamic>);
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }
}
