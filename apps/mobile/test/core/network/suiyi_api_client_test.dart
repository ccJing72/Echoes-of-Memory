import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:suiyi_app/core/network/api_endpoints.dart';
import 'package:suiyi_app/core/network/suiyi_api_client.dart';

void main() {
  group('SuiyiApiClient', () {
    test('使用可配置 baseUrl 构建 Dio 实例', () {
      final client = SuiyiApiClient(baseUrl: 'https://api.example.test');

      expect(client.baseUrl, 'https://api.example.test');
    });

    test('发送短信验证码使用后端第一阶段契约', () async {
      final adapter = RecordingHttpClientAdapter(responseData: {'requestId': 'sms-1'});
      final client = SuiyiApiClient(
        baseUrl: 'https://api.example.test',
        dio: Dio()..httpClientAdapter = adapter,
      );

      final result = await client.sendSmsCode(
        phone: '13800138000',
        deviceId: 'device-1',
      );

      expect(result.data?['requestId'], 'sms-1');
      expect(adapter.lastMethod, 'POST');
      expect(adapter.lastPath, ApiEndpoints.sendSmsCode);
      expect(adapter.lastPayload, {
        'phoneCountryCode': '+86',
        'phone': '13800138000',
        'scene': 'login',
        'deviceId': 'device-1',
      });
    });

    test('短信登录使用后端第一阶段契约', () async {
      final adapter = RecordingHttpClientAdapter(responseData: {'accessToken': 'token'});
      final client = SuiyiApiClient(
        baseUrl: 'https://api.example.test',
        dio: Dio()..httpClientAdapter = adapter,
      );

      final result = await client.loginWithSms(
        phone: '13800138000',
        smsCode: '123456',
        smsRequestId: 'sms_req_test',
        deviceId: 'device-1',
        agreedPolicyVersion: '2026-06-04',
      );

      expect(result.data?['accessToken'], 'token');
      expect(adapter.lastMethod, 'POST');
      expect(adapter.lastPath, ApiEndpoints.loginWithSms);
      expect(adapter.lastPayload, {
        'phoneCountryCode': '+86',
        'phone': '13800138000',
        'smsCode': '123456',
        'smsRequestId': 'sms_req_test',
        'deviceId': 'device-1',
        'agreedPolicyVersion': '2026-06-04',
      });
    });

    test('创建文字记录携带鉴权和幂等头', () async {
      final adapter = RecordingHttpClientAdapter(responseData: {'recordId': 'record-1'});
      final client = SuiyiApiClient(
        baseUrl: 'https://api.example.test',
        dio: Dio()..httpClientAdapter = adapter,
      );

      final result = await client.createRecord(
        accessToken: 'access_test-token',
        idempotencyKey: 'record-create-1',
        text: '今天去了公园',
        occurredAt: DateTime.parse('2026-06-04T18:30:00+08:00'),
      );

      expect(result.data?['recordId'], 'record-1');
      expect(adapter.lastMethod, 'POST');
      expect(adapter.lastPath, ApiEndpoints.records);
      expect(adapter.lastHeaders?['Authorization'], 'Bearer access_test-token');
      expect(adapter.lastHeaders?['Idempotency-Key'], 'record-create-1');
      expect(adapter.lastPayload, {
        'type': 'text',
        'textContent': '今天去了公园',
        'occurredAt': '2026-06-04T10:30:00.000Z',
      });
    });

    test('读取公开分享使用分享 token 路径', () async {
      final adapter = RecordingHttpClientAdapter(responseData: {'shareToken': 'share-1'});
      final client = SuiyiApiClient(
        baseUrl: 'https://api.example.test',
        dio: Dio()..httpClientAdapter = adapter,
      );

      final result = await client.getPublicShare(shareToken: 'share-1');

      expect(result.data?['shareToken'], 'share-1');
      expect(adapter.lastMethod, 'GET');
      expect(adapter.lastPath, ApiEndpoints.publicShare('share-1'));
      expect(adapter.lastPayload, isNull);
    });
  });
}

class RecordingHttpClientAdapter implements HttpClientAdapter {
  RecordingHttpClientAdapter({required this.responseData});

  final Map<String, dynamic> responseData;

  String? lastMethod;
  String? lastPath;
  Map<String, dynamic>? lastHeaders;
  Object? lastPayload;

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    lastMethod = options.method;
    lastPath = options.path;
    lastHeaders = options.headers;
    lastPayload = options.data;

    final encodedResponse = utf8.encode(jsonEncode(responseData));
    return ResponseBody.fromBytes(
      encodedResponse,
      200,
      headers: {
        Headers.contentTypeHeader: [Headers.jsonContentType],
      },
    );
  }

  @override
  void close({bool force = false}) {}
}
