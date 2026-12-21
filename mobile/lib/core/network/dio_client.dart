import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../config/api_config.dart';
import '../security/token_storage.dart';

final tokenStorageProvider = Provider<TokenStorage>((ref) => SecureTokenStorage());

final dioProvider = Provider<Dio>((ref) {
  final storage = ref.watch(tokenStorageProvider);
  final dio = Dio(
    BaseOptions(
      baseUrl: ApiConfig.baseUrl,
      connectTimeout: const Duration(seconds: 12),
      receiveTimeout: const Duration(seconds: 25),
      headers: {'Accept': 'application/json'},
    ),
  );

  dio.interceptors.add(
    InterceptorsWrapper(
      onRequest: (options, handler) async {
        final isPublicAuth = options.path.startsWith('/api/auth/login') ||
            options.path.startsWith('/api/auth/register') ||
            options.path.startsWith('/api/auth/refresh');
        if (!isPublicAuth) {
          final token = await storage.getAccessToken();
          if (token != null && token.isNotEmpty) {
            options.headers['Authorization'] = 'Bearer $token';
          }
        }
        handler.next(options);
      },
      onError: (error, handler) async {
        final status = error.response?.statusCode;
        final isRetry = error.requestOptions.extra['retried'] == true;
        final isAuthPath = error.requestOptions.path.startsWith('/api/auth/login') ||
            error.requestOptions.path.startsWith('/api/auth/refresh');

        if (status == 401 && !isRetry && !isAuthPath) {
          final refreshToken = await storage.getRefreshToken();
          if (refreshToken != null && refreshToken.isNotEmpty) {
            try {
              final refreshDio = Dio(BaseOptions(baseUrl: ApiConfig.baseUrl));
              final resp = await refreshDio.post(
                '/api/auth/refresh',
                data: {'refreshToken': refreshToken},
              );
              final newAccess = resp.data['accessToken'] as String;
              final newRefresh = resp.data['refreshToken'] as String;
              await storage.saveTokens(accessToken: newAccess, refreshToken: newRefresh);

              final retryOpts = error.requestOptions;
              retryOpts.extra['retried'] = true;
              retryOpts.headers['Authorization'] = 'Bearer $newAccess';
              final retryResponse = await dio.fetch(retryOpts);
              return handler.resolve(retryResponse);
            } catch (_) {
              await storage.clear();
            }
          }
        }
        handler.next(error);
      },
    ),
  );

  return dio;
});
