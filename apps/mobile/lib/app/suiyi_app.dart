import 'package:flutter/material.dart';

import 'app_router.dart';
import 'app_theme.dart';

class SuiyiApp extends StatelessWidget {
  const SuiyiApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp.router(
      title: '随忆',
      theme: buildSuiyiTheme(),
      routerConfig: appRouter,
      debugShowCheckedModeBanner: false,
    );
  }
}
