import 'package:flutter/material.dart';
import 'package:webview_flutter/webview_flutter.dart';

/// Android/iOS exibem as páginas oficiais do GreenDay em uma WebView.
/// O login JWT, os cookies e as regras permanecem centralizados no backend.
class GreenDayMobileHost extends StatefulWidget {
  const GreenDayMobileHost({required this.serverUrl, super.key});

  final String serverUrl;

  @override
  State<GreenDayMobileHost> createState() => _GreenDayMobileHostState();
}

class _GreenDayMobileHostState extends State<GreenDayMobileHost> {
  late final WebViewController _controller;
  bool _carregando = true;
  String? _erro;

  @override
  void initState() {
    super.initState();
    final baseUrl = widget.serverUrl.replaceFirst(RegExp(r'/$'), '');
    _controller = WebViewController()
      ..setJavaScriptMode(JavaScriptMode.unrestricted)
      ..setBackgroundColor(const Color(0xFFF4F8F3))
      ..setNavigationDelegate(
        NavigationDelegate(
          onPageStarted: (_) => setState(() {
            _carregando = true;
            _erro = null;
          }),
          onPageFinished: (_) => setState(() => _carregando = false),
          onWebResourceError: (error) {
            if (error.isForMainFrame == true) {
              setState(() {
                _carregando = false;
                _erro = error.description;
              });
            }
          },
        ),
      )
      ..loadRequest(Uri.parse('$baseUrl/login'));
  }

  @override
  Widget build(BuildContext context) => Scaffold(
        backgroundColor: const Color(0xFFF4F8F3),
        body: SafeArea(
          child: Stack(
            children: [
              WebViewWidget(controller: _controller),
              if (_carregando)
                const Align(
                  alignment: Alignment.topCenter,
                  child: LinearProgressIndicator(
                    minHeight: 2,
                    color: Color(0xFF247A49),
                  ),
                ),
              if (_erro != null)
                ColoredBox(
                  color: const Color(0xFFF4F8F3),
                  child: Center(
                    child: Padding(
                      padding: const EdgeInsets.all(28),
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          const Icon(Icons.cloud_off, size: 52, color: Color(0xFF247A49)),
                          const SizedBox(height: 16),
                          const Text(
                            'Não foi possível conectar ao GreenDay',
                            textAlign: TextAlign.center,
                            style: TextStyle(fontSize: 18, fontWeight: FontWeight.w700),
                          ),
                          const SizedBox(height: 8),
                          Text(_erro!, textAlign: TextAlign.center),
                          const SizedBox(height: 18),
                          FilledButton.icon(
                            onPressed: _controller.reload,
                            icon: const Icon(Icons.refresh),
                            label: const Text('Tentar novamente'),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
            ],
          ),
        ),
      );
}

Widget createGreenDayHost(String serverUrl) => GreenDayMobileHost(serverUrl: serverUrl);
