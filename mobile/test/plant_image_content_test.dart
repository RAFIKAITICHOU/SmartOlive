import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:olive_disease_mobile/core/errors/api_exception.dart';
import 'package:olive_disease_mobile/features/plant_images/data/plant_image_repository.dart';

class _FakeServer implements HttpClientAdapter {
  final int status;
  RequestOptions? request;

  _FakeServer(this.status);

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    request = options;
    return status == 200
        ? ResponseBody.fromBytes([1, 2, 3], 200, headers: {
            Headers.contentTypeHeader: ['image/jpeg'],
          })
        : ResponseBody.fromString('{"message":"Access denied"}', status, headers: {
            Headers.contentTypeHeader: ['application/json'],
          });
  }

  @override
  void close({bool force = false}) {}
}

void main() {
  test('the photo of a diagnosis is read from its private address', () async {
    final server = _FakeServer(200);
    final dio = Dio(BaseOptions(baseUrl: 'http://localhost'))..httpClientAdapter = server;

    final bytes = await PlantImageRepository(dio).downloadImage('img-1');

    expect(bytes, [1, 2, 3]);
    expect(server.request!.method, 'GET');
    expect(server.request!.path, '/api/plant-images/img-1/content');
  });

  test('a refused photo becomes a readable error', () async {
    final dio = Dio(BaseOptions(baseUrl: 'http://localhost'))..httpClientAdapter = _FakeServer(403);

    expect(
      () => PlantImageRepository(dio).downloadImage('img-1'),
      throwsA(isA<ApiException>()),
    );
  });
}
