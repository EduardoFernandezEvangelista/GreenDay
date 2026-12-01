import 'package:flutter/material.dart';

import 'src/host/host_stub.dart'
    if (dart.library.html) 'src/host/host_web.dart'
    if (dart.library.io) 'src/host/host_mobile.dart' as host;

/// Chrome/Web: http://localhost:8080
/// Emulador Android: http://10.0.2.2:8080
/// Celular físico: http://IP_DO_COMPUTADOR_NA_REDE:8080
/// O valor pode ser alterado por --dart-define=GREENDAY_SERVER_URL=...
const String greenDayServerUrl = String.fromEnvironment(
  'GREENDAY_SERVER_URL',
  defaultValue: 'http://localhost:8080',
);

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(const GreenDayApp());
}

class GreenDayApp extends StatelessWidget {
  const GreenDayApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'GreenDay',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF247A49)),
        useMaterial3: true,
      ),
      home: host.createGreenDayHost(greenDayServerUrl),
    );
  }
}
