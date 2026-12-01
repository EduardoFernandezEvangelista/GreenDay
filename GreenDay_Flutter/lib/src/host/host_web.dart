import 'dart:html' as html;
import 'dart:ui_web' as ui_web;

import 'package:flutter/material.dart';

/// Flutter Web usa o site oficial dentro de um iframe.
/// Isso garante igualdade de menus, formulários, estilos e permissões.
class GreenDayWebHost extends StatefulWidget {
  const GreenDayWebHost({required this.serverUrl, super.key});

  final String serverUrl;

  @override
  State<GreenDayWebHost> createState() => _GreenDayWebHostState();
}

class _GreenDayWebHostState extends State<GreenDayWebHost> {
  static const String _viewType = 'greenday-site-frame';
  static bool _factoryRegistered = false;

  @override
  void initState() {
    super.initState();
    if (!_factoryRegistered) {
      final siteUrl = '${widget.serverUrl.replaceFirst(RegExp(r'/$'), '')}/login';
      ui_web.platformViewRegistry.registerViewFactory(_viewType, (int viewId) {
        return html.IFrameElement()
          ..src = siteUrl
          ..title = 'GreenDay'
          ..allow = 'geolocation; camera; clipboard-read; clipboard-write'
          ..style.border = '0'
          ..style.width = '100%'
          ..style.height = '100%';
      });
      _factoryRegistered = true;
    }
  }

  @override
  Widget build(BuildContext context) => const Scaffold(
        backgroundColor: Color(0xFFF4F8F3),
        body: SizedBox.expand(child: HtmlElementView(viewType: _viewType)),
      );
}

Widget createGreenDayHost(String serverUrl) => GreenDayWebHost(serverUrl: serverUrl);
