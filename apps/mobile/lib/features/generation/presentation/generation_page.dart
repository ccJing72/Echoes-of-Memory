import 'package:flutter/material.dart';

class GenerationPage extends StatelessWidget {
  const GenerationPage({super.key});

  @override
  Widget build(BuildContext context) {
    return const Scaffold(
      body: SafeArea(
        child: Padding(
          padding: EdgeInsets.all(24),
          child: Text('生成：选择时间范围、素材来源和风格后创建 AI 图文回忆任务。'),
        ),
      ),
    );
  }
}
