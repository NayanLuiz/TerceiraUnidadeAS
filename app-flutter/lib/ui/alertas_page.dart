import 'package:flutter/material.dart';

import '../data/alertas_api.dart';
import '../domain/models.dart';
import 'comum.dart';

/// Alertas gerados pelo alertas-service (RF14, RF15).
class AlertasPage extends StatefulWidget {
  const AlertasPage({super.key, required this.api, required this.onAlterado});
  final AlertasApi api;

  /// Avisa a navegação para atualizar o contador de não lidos.
  final VoidCallback onAlterado;

  @override
  State<AlertasPage> createState() => _AlertasPageState();
}

class _AlertasPageState extends State<AlertasPage> {
  bool _somenteNaoLidos = false;
  Future<List<Alerta>>? _future;

  @override
  void initState() {
    super.initState();
    _carregar();
  }

  void _carregar() {
    setState(() { _future = widget.api.alertas(naoLidos: _somenteNaoLidos); });
    widget.onAlterado();
  }

  Future<void> _marcarLido(Alerta a) async {
    if (a.lido) return;
    final ok = await executar(context, () => widget.api.marcarLido(a.id));
    if (ok) _carregar();
  }

  static (IconData, Color) _visual(String tipo) => switch (tipo) {
        'TETO_ESTOURADO' => (Icons.error, Colors.red.shade700),
        'PROXIMO_DO_TETO' => (Icons.warning_amber, Colors.orange.shade700),
        _ => (Icons.trending_up, Colors.purple.shade400), // GASTO_ALTO
      };

  static String _titulo(String tipo) => switch (tipo) {
        'TETO_ESTOURADO' => 'Teto estourado',
        'PROXIMO_DO_TETO' => 'Próximo do teto',
        'GASTO_ALTO' => 'Gasto alto',
        _ => tipo,
      };

  static String _quando(DateTime d) {
    String dois(int n) => n.toString().padLeft(2, '0');
    return '${dois(d.day)}/${dois(d.month)}/${d.year} ${dois(d.hour)}:${dois(d.minute)}';
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Alertas'),
        actions: [IconButton(icon: const Icon(Icons.refresh), onPressed: _carregar)],
      ),
      body: Column(
        children: [
          SwitchListTile(
            title: const Text('Só não lidos'),
            value: _somenteNaoLidos,
            onChanged: (v) {
              _somenteNaoLidos = v;
              _carregar();
            },
          ),
          Expanded(
            child: Conteudo<List<Alerta>>(
              future: _future,
              onRetry: _carregar,
              builder: (context, alertas) {
                if (alertas.isEmpty) return const Vazio('Nenhum alerta.');
                return ListView(
                  children: [
                    for (final a in alertas)
                      Builder(builder: (context) {
                        final (icone, cor) = _visual(a.tipo);
                        return ListTile(
                          leading: Icon(icone, color: cor, size: 32),
                          title: Text(_titulo(a.tipo),
                              style: TextStyle(fontWeight: a.lido ? FontWeight.normal : FontWeight.bold)),
                          subtitle: Text('${a.mensagem}\n${rotuloCategoria(a.categoria)} · ${_quando(a.criadoEm)}'),
                          isThreeLine: true,
                          trailing: a.lido
                              ? const Icon(Icons.done_all, color: Colors.grey)
                              : IconButton(
                                  icon: const Icon(Icons.mark_email_read_outlined),
                                  tooltip: 'Marcar como lido',
                                  onPressed: () => _marcarLido(a),
                                ),
                          onTap: () => _marcarLido(a),
                        );
                      }),
                  ],
                );
              },
            ),
          ),
        ],
      ),
    );
  }
}
