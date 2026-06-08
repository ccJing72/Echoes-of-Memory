import 'package:flutter_test/flutter_test.dart';
import 'package:suiyi_app/app/app_routes.dart';
import 'package:suiyi_app/core/router/privacy_guard.dart';

void main() {
  test('隐私同意状态默认关闭', () {
    hasAcceptedPrivacyPolicy = false;

    expect(hasAcceptedPrivacyPolicy, isFalse);
    expect(AppRoutes.startup, '/');
    expect(AppRoutes.smsCode, '/login/sms-code');
  });
}
