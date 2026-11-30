import 'package:flutter/material.dart';

import '../core/formato.dart';
import '../data/transacoes_api.dart';
import '../domain/models.dart';
import 'comum.dart';

/// Contas com saldo atual (RF01, RF02).
class ContasPage extends StatefulWidget {
  const ContasPage({super.key, required this.api});
  final TransacoesApi api;

  @override
  State<ContasPage> createState() => _ContasPageState();
}

class _ContasPageState extends State<ContasPage> {
  Future<List<Conta>>? _future;

  @override
  void initState() {
    super.initState();
    _carregar();
  }

  void _carregar() => setState(() { _future = widget.api.contas(); });

  Future<void> _nova() async {
    final form = GlobalKey<FormState>();
    final nome = TextEditingController();
    final saldo = TextEditingController(text: '0,00');
    var tipo = 'CORRENTE';

    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Nova conta'),
        content: Form(
          key: form,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextFormField(
                controller: nome,
                decoration: const InputDecoration(labelText: 'Nome'),
                maxLength: 60,
                validator: (v) => (v ?? '').trim().isEmpty ? 'Obrigatório' : null,
              ),
              DropdownButtonFormField<String>(
                value: tipo,
                decoration: const InputDecoration(labelText: 'Tipo'),
                items: [
                  for (final e in tiposConta.entries) DropdownMenuItem(value: e.key, child: Text(e.value)),
                ],
                onChanged: (v) => tipo = v ?? tipo,
              ),
              CampoMoeda(controller: saldo, rotulo: 'Saldo inicial', permiteNegativo: true),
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
    final salvou = await executar(
      context,
      () => widget.api.criarConta(nome.text.trim(), tipo, CampoMoeda.centavos(saldo)),
      sucesso: 'Conta criada.',
    );
    if (salvou) _carregar();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Contas'),
        actions: [IconButton(icon: const Icon(Icons.refresh), onPressed: _carregar)],
      ),
      floatingActionButton: FloatingActionButton(onPressed: _nova, child: const Icon(Icons.add)),
      body: Conteudo<List<Conta>>(
        future: _future,
        onRetry: _carregar,
        builder: (context, contas) {
          if (contas.isEmpty) return const Vazio('Nenhuma conta. Toque em + para cadastrar.');
          final total = contas.fold<int>(0, (s, c) => s + c.saldoAtualCentavos);
          return ListView(
            padding: const EdgeInsets.only(bottom: 80),
            children: [
              ListTile(
                title: const Text('Saldo total'),
                trailing: Text(moeda(total), style: Theme.of(context).textTheme.titleLarge),
              ),
              const Divider(),
              for (final c in contas)
                ListTile(
                  leading: const CircleAvatar(child: Icon(Icons.account_balance_wallet)),
                  title: Text(c.nome),
                  subtitle: Text('${tiposConta[c.tipo] ?? c.tipo} · inicial ${moeda(c.saldoInicialCentavos)}'),
                  trailing: Text(
                    moeda(c.saldoAtualCentavos),
                    style: TextStyle(
                      fontWeight: FontWeight.bold,
                      color: c.saldoAtualCentavos < 0 ? Colors.red.shade700 : null,
                    ),
                  ),
                ),
            ],
          );
        },
      ),
    );
  }
}
