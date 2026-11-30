import 'package:flutter/material.dart';

import '../core/formato.dart';
import '../data/alertas_api.dart';
import '../domain/models.dart';
import 'comum.dart';

/// Orçamentos com gasto do mês e barra de progresso (RF09–RF11).
class OrcamentosPage extends StatefulWidget {
  const OrcamentosPage({super.key, required this.api});
  final AlertasApi api;

  @override
  State<OrcamentosPage> createState() => _OrcamentosPageState();
}

class _OrcamentosPageState extends State<OrcamentosPage> {
  DateTime _mes = mesDe(DateTime.now());
  Future<List<Orcamento>>? _future;

  @override
  void initState() {
    super.initState();
    _carregar();
  }

  void _carregar() => setState(() { _future = widget.api.orcamentos(anoMes(_mes)); });

  /// Cadastro (orcamento == null) ou alteração do limite.
  Future<void> _editar([Orcamento? orcamento]) async {
    final form = GlobalKey<FormState>();
    final limite = TextEditingController(
        text: orcamento == null ? '' : moeda(orcamento.limiteCentavos).replaceFirst('R\$ ', ''));
    // RN08: não existe orçamento para SALARIO.
    final opcoes = categorias.entries.where((e) => e.key != 'SALARIO').toList();
    var categoria = orcamento?.categoria ?? opcoes.first.key;

    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(orcamento == null ? 'Novo orçamento' : 'Orçamento de ${rotuloCategoria(categoria)}'),
        content: Form(
          key: form,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              if (orcamento == null)
                DropdownButtonFormField<String>(
                  value: categoria,
                  decoration: const InputDecoration(labelText: 'Categoria'),
                  items: [for (final e in opcoes) DropdownMenuItem(value: e.key, child: Text(e.value))],
                  onChanged: (v) => categoria = v ?? categoria,
                ),
              CampoMoeda(controller: limite, rotulo: 'Limite mensal'),
            ],
          ),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Cancelar')),
          FilledButton(
            onPressed: () {
              if (form.currentState!.validate()) Navigator.pop(ctx, true);
            },
            child: const Text('Salvar'),
          ),
        ],
      ),
    );
    if (ok != true || !mounted) return;
    final centavos = CampoMoeda.centavos(limite);
    final salvou = await executar(
      context,
      () => orcamento == null
          ? widget.api.criarOrcamento(categoria, centavos)
          : widget.api.alterarOrcamento(orcamento.id, centavos),
      sucesso: orcamento == null ? 'Orçamento criado.' : 'Limite alterado.',
    );
    if (salvou) _carregar();
  }

  Future<void> _remover(Orcamento o) async {
    if (!await confirmar(context, 'Remover o orçamento de ${rotuloCategoria(o.categoria)}?')) return;
    if (!mounted) return;
    final ok = await executar(context, () => widget.api.removerOrcamento(o.id), sucesso: 'Orçamento removido.');
    if (ok) _carregar();
  }

  Color _cor(int percentual) {
    if (percentual > 100) return Colors.red.shade700;
    if (percentual >= 80) return Colors.orange.shade700;
    return Colors.green.shade600;
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Orçamentos'),
        actions: [IconButton(icon: const Icon(Icons.refresh), onPressed: _carregar)],
      ),
      floatingActionButton: FloatingActionButton(onPressed: () => _editar(), child: const Icon(Icons.add)),
      body: Column(
        children: [
          SeletorMes(
            mes: _mes,
            onChanged: (m) {
              _mes = m;
              _carregar();
            },
          ),
          Expanded(
            child: Conteudo<List<Orcamento>>(
              future: _future,
              onRetry: _carregar,
              builder: (context, orcamentos) {
                if (orcamentos.isEmpty) return const Vazio('Nenhum orçamento. Toque em + para criar.');
                return ListView(
                  padding: const EdgeInsets.only(bottom: 80),
                  children: [
                    for (final o in orcamentos)
                      Card(
                        margin: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
                        child: InkWell(
                          onTap: () => _editar(o),
                          child: Padding(
                            padding: const EdgeInsets.fromLTRB(16, 12, 4, 12),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Row(
                                  children: [
                                    Expanded(
                                      child: Text(rotuloCategoria(o.categoria),
                                          style: Theme.of(context).textTheme.titleMedium),
                                    ),
                                    Text('${o.percentual}%',
                                        style: TextStyle(fontWeight: FontWeight.bold, color: _cor(o.percentual))),
                                    IconButton(
                                      icon: const Icon(Icons.delete_outline),
                                      tooltip: 'Remover',
                                      onPressed: () => _remover(o),
                                    ),
                                  ],
                                ),
                                Padding(
                                  padding: const EdgeInsets.only(right: 12),
                                  child: LinearProgressIndicator(
                                    value: (o.percentual / 100).clamp(0.0, 1.0),
                                    minHeight: 10,
                                    borderRadius: BorderRadius.circular(5),
                                    color: _cor(o.percentual),
                                  ),
                                ),
                                const SizedBox(height: 6),
                                Text('${moeda(o.gastoCentavos)} de ${moeda(o.limiteCentavos)}'),
                              ],
                            ),
                          ),
                        ),
                      ),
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
