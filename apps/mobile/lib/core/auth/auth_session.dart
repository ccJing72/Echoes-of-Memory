class AuthSession {
  const AuthSession({
    required this.isLoggedIn,
    this.accessToken,
  });

  final bool isLoggedIn;
  final String? accessToken;
}
