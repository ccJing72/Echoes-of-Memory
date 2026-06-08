import 'package:go_router/go_router.dart';

import '../../app/app_routes.dart';

bool hasAcceptedPrivacyPolicy = false;

String? privacyRedirect(GoRouterState state) {
  final isOnStartup = state.uri.path == AppRoutes.startup;

  if (!hasAcceptedPrivacyPolicy && !isOnStartup) {
    return AppRoutes.startup;
  }

  if (hasAcceptedPrivacyPolicy && isOnStartup) {
    return AppRoutes.login;
  }

  return null;
}
