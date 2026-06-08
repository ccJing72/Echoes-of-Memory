import 'package:flutter/material.dart';

ThemeData buildSuiyiTheme() {
  const primary = Color(0xFF2F6F68);

  return ThemeData(
    colorScheme: ColorScheme.fromSeed(
      seedColor: primary,
      primary: primary,
      surface: Colors.white,
      background: const Color(0xFFF7F8F6),
    ),
    scaffoldBackgroundColor: const Color(0xFFF7F8F6),
    useMaterial3: true,
  );
}
