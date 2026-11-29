import 'dart:async';

import 'package:flutter/material.dart';

import '../data/alertas_api.dart';
import '../data/transacoes_api.dart';
import 'alertas_page.dart';
import 'contas_page.dart';
import 'orcamentos_page.dart';
import 'transacoes_page.dart';

/// Navegação inferior com as 4 telas (RF16) e o contador de alertas não lidos.
class HomePage extends StatefulWidget {
  const HomePage({super.key});

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  final _transacoesApi = TransacoesApi();
  final _alertasApi = AlertasApi();

  int _aba = 0;
  int _naoLidos = 0;
  Timer? _timer;

  @override
  void initState() {
    super.initState();
    _atualizarContador();
    // Alertas chegam de forma assíncrona: confere o contador a cada 5 s.
    _timer = Timer.periodic(const Duration(seconds: 5), (_) => _atualizarContador());
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  Future<void> _atualizarContador() async {
    try {
      final n = await _alertasApi.contarNaoLidos();
      if (mounted && n != _naoLidos) setState(() => _naoLidos = n);
    } catch (_) {
      // alertas-service fora: o contador só some, a tela Alertas mostra o aviso (RF17).
      if (mounted && _naoLidos != 0) setState(() => _naoLidos = 0);
    }
  }

  @override
  Widget build(BuildContext context) {
    // Cada troca de aba recria a tela, que busca os dados de novo.
    final pagina = switch (_aba) {
      0 => ContasPage(api: _transacoesApi),
      1 => TransacoesPage(api: _transacoesApi),
      2 => OrcamentosPage(api: _alertasApi),
      _ => AlertasPage(api: _alertasApi, onAlterado: _atualizarContador),
    };
    return Scaffold(
      body: pagina,
      bottomNavigationBar: NavigationBar(
        selectedIndex: _aba,
        onDestinationSelected: (i) => setState(() => _aba = i),
        destinations: [
          const NavigationDestination(icon: Icon(Icons.account_balance_wallet_outlined), label: 'Contas'),
          const NavigationDestination(icon: Icon(Icons.swap_vert), label: 'Transações'),
          const NavigationDestination(icon: Icon(Icons.pie_chart_outline), label: 'Orçamentos'),
          NavigationDestination(
            icon: Badge(
              isLabelVisible: _naoLidos > 0,
              label: Text('$_naoLidos'),
              child: const Icon(Icons.notifications_outlined),
            ),
            label: 'Alertas',
          ),
        ],
      ),
    );
  }
}
