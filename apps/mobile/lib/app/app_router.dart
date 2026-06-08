import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../core/router/privacy_guard.dart';
import '../features/auth/presentation/login_page.dart';
import '../features/auth/presentation/sms_code_page.dart';
import '../features/compliance/presentation/privacy_consent_page.dart';
import '../features/home/presentation/home_page.dart';
import '../features/memories/presentation/memories_page.dart';
import '../features/records/presentation/records_page.dart';
import '../features/settings/presentation/settings_page.dart';
import '../shared/bottom_nav/suiyi_shell.dart';
import 'app_routes.dart';

final appRouter = GoRouter(
  initialLocation: AppRoutes.startup,
  redirect: (context, state) => privacyRedirect(state),
  routes: [
    GoRoute(
      path: AppRoutes.startup,
      builder: (context, state) => const PrivacyConsentPage(),
    ),
    GoRoute(
      path: AppRoutes.login,
      builder: (context, state) => const LoginPage(),
    ),
    GoRoute(
      path: AppRoutes.smsCode,
      builder: (context, state) => SmsCodePage(phone: state.uri.queryParameters['phone'] ?? ''),
    ),
    ShellRoute(
      builder: (context, state, child) => SuiyiShell(child: child),
      routes: [
        GoRoute(
          path: AppRoutes.home,
          builder: (context, state) => const HomePage(),
        ),
        GoRoute(
          path: AppRoutes.records,
          builder: (context, state) => const RecordsPage(),
        ),
        GoRoute(
          path: AppRoutes.memories,
          builder: (context, state) => const MemoriesPage(),
        ),
        GoRoute(
          path: AppRoutes.settings,
          builder: (context, state) => const SettingsPage(),
        ),
      ],
    ),
  ],
);
