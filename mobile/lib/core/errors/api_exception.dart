import 'package:dio/dio.dart';

class ApiException implements Exception {
  final String message;
  final int? statusCode;

  const ApiException(this.message, {this.statusCode});

  factory ApiException.fromDioError(DioException error) {
    final status = error.response?.statusCode;
    final data = error.response?.data;
    if (data is Map<String, dynamic> && data['message'] is String) {
      return ApiException(data['message'] as String, statusCode: status);
    }
    if (error.type == DioExceptionType.connectionTimeout ||
        error.type == DioExceptionType.connectionError ||
        error.type == DioExceptionType.receiveTimeout) {
      return const ApiException(
        'Impossible de contacter le serveur. Vérifiez votre connexion et l\'API Gateway.',
      );
    }
    return ApiException(
      'Erreur serveur (${status ?? 'réseau'}). Veuillez réessayer.',
      statusCode: status,
    );
  }

  @override
  String toString() => message;
}
