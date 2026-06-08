import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../app/app_routes.dart';

class SuiyiShell extends StatelessWidget {
  const SuiyiShell({required this.child, super.key});

  final Widget child;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: child,
      bottomNavigationBar: NavigationBar(
        selectedIndex: _selectedIndex(context),
        onDestinationSelected: (index) {
          switch (index) {
            case 0:
              context.go(AppRoutes.home);
              return;
            case 1:
              context.go(AppRoutes.records);
              return;
            case 2:
              context.go(AppRoutes.memories);
              return;
            case 3:
              context.go(AppRoutes.settings);
              return;
          }
        },
        destinations: const [
          NavigationDestination(icon: Icon(Icons.home_outlined), label: '首页'),
          NavigationDestination(icon: Icon(Icons.edit_note_outlined), label: '记录'),
          NavigationDestination(icon: Icon(Icons.auto_stories_outlined), label: '回忆'),
          NavigationDestination(icon: Icon(Icons.person_outline), label: '我的'),
        ],
      ),
    );
  }

  int _selectedIndex(BuildContext context) {
    final path = GoRouterState.of(context).uri.path;
    if (path.startsWith(AppRoutes.records)) return 1;
    if (path.startsWith(AppRoutes.memories)) return 2;
    if (path.startsWith(AppRoutes.settings)) return 3;
    return 0;
  }
}
