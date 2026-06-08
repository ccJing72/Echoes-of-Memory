import 'package:dio/dio.dart';

import 'api_endpoints.dart';

class SuiyiApiClient {
  SuiyiApiClient({
    required String baseUrl,
    Dio? dio,
  }) : _dio = dio ?? Dio() {
    _dio.options.baseUrl = baseUrl;
    _dio.options.connectTimeout ??= const Duration(seconds: 10);
    _dio.options.receiveTimeout ??= const Duration(seconds: 15);
  }

  final Dio _dio;

  String get baseUrl => _dio.options.baseUrl;

  Future<Response<Map<String, dynamic>>> sendSmsCode({
    String phoneCountryCode = '+86',
    required String phone,
    String scene = 'login',
    required String deviceId,
  }) {
    return _dio.post<Map<String, dynamic>>(
      ApiEndpoints.sendSmsCode,
      data: {
        'phoneCountryCode': phoneCountryCode,
        'phone': phone,
        'scene': scene,
        'deviceId': deviceId,
      },
    );
  }

  Future<Response<Map<String, dynamic>>> loginWithSms({
    String phoneCountryCode = '+86',
    required String phone,
    required String smsCode,
    required String smsRequestId,
    required String deviceId,
    required String agreedPolicyVersion,
  }) {
    return _dio.post<Map<String, dynamic>>(
      ApiEndpoints.loginWithSms,
      data: {
        'phoneCountryCode': phoneCountryCode,
        'phone': phone,
        'smsCode': smsCode,
        'smsRequestId': smsRequestId,
        'deviceId': deviceId,
        'agreedPolicyVersion': agreedPolicyVersion,
      },
    );
  }

  Future<Response<Map<String, dynamic>>> createRecord({
    required String accessToken,
    required String idempotencyKey,
    required String text,
    required DateTime occurredAt,
  }) {
    return _dio.post<Map<String, dynamic>>(
      ApiEndpoints.records,
      options: Options(
        headers: {
          'Authorization': 'Bearer $accessToken',
          'Idempotency-Key': idempotencyKey,
        },
      ),
      data: {
        'type': 'text',
        'textContent': text,
        'occurredAt': occurredAt.toIso8601String(),
      },
    );
  }

  Future<Response<Map<String, dynamic>>> getPublicShare({
    required String shareToken,
  }) {
    return _dio.get<Map<String, dynamic>>(
      ApiEndpoints.publicShare(shareToken),
    );
  }
}
