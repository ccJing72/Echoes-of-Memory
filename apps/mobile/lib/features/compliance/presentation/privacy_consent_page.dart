import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../../app/app_routes.dart';
import '../../../core/router/privacy_guard.dart';

class PrivacyConsentPage extends StatefulWidget {
  const PrivacyConsentPage({super.key});

  @override
  State<PrivacyConsentPage> createState() => _PrivacyConsentPageState();
}

class _PrivacyConsentPageState extends State<PrivacyConsentPage> {
  bool checked = false;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text('随忆', style: TextStyle(fontSize: 28, fontWeight: FontWeight.w700)),
              const SizedBox(height: 16),
              const Text('开始前，请阅读并同意用户协议和隐私政策。未同意前，我们不会初始化非必要 SDK。'),
              const Spacer(),
              CheckboxListTile(
                contentPadding: EdgeInsets.zero,
                value: checked,
                onChanged: (value) => setState(() => checked = value ?? false),
                title: const Text('我已阅读并同意用户协议和隐私政策'),
              ),
              FilledButton(
                onPressed: checked
                    ? () {
                        hasAcceptedPrivacyPolicy = true;
                        context.go(AppRoutes.login);
                      }
                    : null,
                child: const Text('继续'),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
