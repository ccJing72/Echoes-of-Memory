class ApiEndpoints {
  const ApiEndpoints._();

  static const sendSmsCode = '/api/v1/app/auth/sms/send';
  static const loginWithSms = '/api/v1/app/auth/sms/login';
  static const records = '/api/v1/app/records';

  static String publicShare(String shareToken) {
    return '/api/v1/web/shares/${Uri.encodeComponent(shareToken)}';
  }
}
