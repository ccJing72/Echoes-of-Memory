import 'package:flutter/material.dart';

class ShareSettingsPage extends StatelessWidget {
  const ShareSettingsPage({super.key});

  @override
  Widget build(BuildContext context) {
    return const Scaffold(
      body: SafeArea(
        child: Padding(
          padding: EdgeInsets.all(24),
          child: Text('分享设置：默认不公开，用户主动开启后生成分享链接。'),
        ),
      ),
    );
  }
}
