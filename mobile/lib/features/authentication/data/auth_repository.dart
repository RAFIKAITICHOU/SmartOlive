import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/errors/api_exception.dart';
import '../../../core/network/dio_client.dart';
import '../../../core/security/token_storage.dart';
import '../domain/user_model.dart';

final authRepositoryProvider = Provider<AuthRepository>(
  (ref) => AuthRepository(ref.watch(dioProvider), ref.watch(tokenStorageProvider)),
);

class AuthRepository {
  final Dio _dio;
  final TokenStorage _tokenStorage;

  AuthRepository(this._dio, this._tokenStorage);

  Future<UserProfile> login({required String email, required String password}) async {
    try {
      final response = await _dio.post('/api/auth/login', data: {
        'email': email.trim(),
        'password': password,
      });
      await _persistTokens(response.data as Map<String, dynamic>);
      return UserProfile.fromJson(response.data['user'] as Map<String, dynamic>);
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }

  Future<UserProfile> registerFarmer({
    required String fullName,
    required String email,
    required String password,
  }) async {
    try {
      final response = await _dio.post('/api/auth/register', data: {
        'fullName': fullName.trim(),
        'email': email.trim(),
        'password': password,
      });
      await _persistTokens(response.data as Map<String, dynamic>);
      return UserProfile.fromJson(response.data['user'] as Map<String, dynamic>);
    } on DioException catch (e) {
      throw ApiException.fromDioError(e);
    }
  }

  Future<UserProfile?> restoreSession() async {
    String? token;
    try {
      token = await _tokenStorage
          .getAccessToken()
          .timeout(const Duration(seconds: 3), onTimeout: () => null);
    } catch (_) {
      return null;
    }
    if (token == null || token.isEmpty) {
      return null;
    }
    try {
      final response = await _dio.get('/api/auth/me');
      return UserProfile.fromJson(response.data as Map<String, dynamic>);
    } catch (_) {
      try {
        await _tokenStorage.clear();
      } catch (_) {}
      return null;
    }
  }

  Future<void> logout() async {
    try {
      await _dio.post('/api/auth/logout');
    } catch (_) {
      // Clear local session even if network fails
    } finally {
      await _tokenStorage.clear();
    }
  }

  Future<void> _persistTokens(Map<String, dynamic> data) async {
    await _tokenStorage.saveTokens(
      accessToken: data['accessToken'] as String,
      refreshToken: data['refreshToken'] as String,
    );
  }
}
