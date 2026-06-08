import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'app/suiyi_app.dart';

Future<void> bootstrap() async {
  WidgetsFlutterBinding.ensureInitialized();

  // 隐私同意前只初始化 Flutter、本地配置等必要能力。
  // 微信、QQ、统计、崩溃监控、推送等 SDK 必须在用户同意后再初始化。
  runApp(const ProviderScope(child: SuiyiApp()));
}
