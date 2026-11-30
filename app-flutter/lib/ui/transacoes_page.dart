import 'package:flutter/material.dart';

import '../core/formato.dart';
import '../data/transacoes_api.dart';
import '../domain/models.dart';
import 'comum.dart';

/// Transações do mês, cadastro e remoção (RF03, RF04, RF06).
class TransacoesPage extends StatefulWidget {
  const TransacoesPage({super.key, required this.api});
  final TransacoesApi api;

  @override
  State<TransacoesPage> createState() => _TransacoesPageState();
}

typedef _Dados = ({List<Transacao> transacoes, Map<int, String> contas});

class _TransacoesPageState extends State<TransacoesPage> {
  DateTime _mes = mesDe(DateTime.now());
  Future<_Dados>? _future;

  @override
  void initState() {
    super.initState();
    _carregar();
  }

  void _carregar() => setState(() { _future = _buscar(); });

  Future<_Dados> _buscar() async {
    final resultados = await Future.wait([widget.api.transacoes(anoMes(_mes)), widget.api.contas()]);
    final transacoes = resultados[0] as List<Transacao>;
    final contas = resultados[1] as List<Conta>;
    return (transacoes: transacoes, contas: {for (final c in contas) c.id: c.nome});
  }

  Future<void> _nova() async {
    List<Conta> contas;
    try {
      contas = await widget.api.contas();
    } catch (e) {
      if (mounted) await executar(context, () => Future.error(e));
      return;
    }
    if (!mounted) return;
    if (contas.isEmpty) {
      ScaffoldMessenger.of(context)
          .showSnackBar(const SnackBar(content: Text('Cadastre uma conta antes.')));
      return;
    }

    final form = GlobalKey<FormState>();
    final descricao = TextEditingController();
    final valor = TextEditingController();
    var contaId = contas.first.id;
    var natureza = 'DESPESA';
    var categoria = 'ALIMENTACAO';
    var data = DateTime.now();

    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setLocal) => AlertDialog(
          title: const Text('Nova transação'),
          content: Form(
            key: form,
            child: SingleChildScrollView(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  SegmentedButton<String>(
                    segments: const [
                      ButtonSegment(value: 'DESPESA', label: Text('Despesa'), icon: Icon(Icons.arrow_downward)),
                      ButtonSegment(value: 'RECEITA', label: Text('Receita'), icon: Icon(Icons.arrow_upward)),
                    ],
                    selected: {natureza},
                    onSelectionChanged: (s) => setLocal(() => natureza = s.first),
                  ),
                  TextFormField(
                    controller: descricao,
                    decoration: const InputDecoration(labelText: 'Descrição'),
                    maxLength: 120,
                    validator: (v) => (v ?? '').trim().isEmpty ? 'Obrigatória' : null,
                  ),
                  CampoMoeda(controller: valor, rotulo: 'Valor'),
                  DropdownButtonFormField<int>(
                    value: contaId,
                    decoration: const InputDecoration(labelText: 'Conta'),
                    items: [for (final c in contas) DropdownMenuItem(value: c.id, child: Text(c.nome))],
                    onChanged: (v) => contaId = v ?? contaId,
                  ),
                  DropdownButtonFormField<String>(
                    value: categoria,
                    decoration: const InputDecoration(labelText: 'Categoria'),
                    items: [
                      for (final e in categorias.entries) DropdownMenuItem(value: e.key, child: Text(e.value)),
                    ],
                    onChanged: (v) => categoria = v ?? categoria,
                  ),
                  ListTile(
                    contentPadding: EdgeInsets.zero,
                    leading: const Icon(Icons.event),
                    title: Text(dataBr(dataIso(data))),
                    onTap: () async {
                      final escolhida = await showDatePicker(
                        context: ctx,
                        initialDate: data,
                        firstDate: DateTime(2020),
                        lastDate: DateTime.now(),   // RN03: sem data futura
                      );
                      if (escolhida != null) setLocal(() => data = escolhida);
                    },
                  ),
                ],
              ),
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
      ),
    );
    if (ok != true || !mounted) return;
    final salvou = await executar(
      context,
      () => widget.api.criarTransacao(
        contaId: contaId,
        descricao: descricao.text.trim(),
        valorCentavos: CampoMoeda.centavos(valor),
        natureza: natureza,
        categoria: categoria,
        data: dataIso(data),
      ),
      sucesso: 'Transação registrada.',
    );
    if (salvou) {
      _mes = mesDe(data);
      _carregar();
    }
  }

  Future<void> _remover(Transacao t) async {
    if (!await confirmar(context, 'Remover "${t.descricao}" (${moeda(t.valorCentavos)})?')) return;
    if (!mounted) return;
    final ok = await executar(context, () => widget.api.removerTransacao(t.id), sucesso: 'Transação removida.');
    if (ok) _carregar();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Transações'),
        actions: [IconButton(icon: const Icon(Icons.refresh), onPressed: _carregar)],
      ),
      floatingActionButton: FloatingActionButton(onPressed: _nova, child: const Icon(Icons.add)),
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
            child: Conteudo<_Dados>(
              future: _future,
              onRetry: _carregar,
              builder: (context, dados) {
                if (dados.transacoes.isEmpty) return const Vazio('Nenhuma transação neste mês.');
                return ListView(
                  padding: const EdgeInsets.only(bottom: 80),
                  children: [
                    for (final t in dados.transacoes)
                      ListTile(
                        leading: CircleAvatar(
                          backgroundColor: t.despesa ? Colors.red.shade50 : Colors.green.shade50,
                          child: Icon(t.despesa ? Icons.arrow_downward : Icons.arrow_upward,
                              color: t.despesa ? Colors.red.shade700 : Colors.green.shade700),
                        ),
                        title: Text(t.descricao),
                        subtitle: Text('${rotuloCategoria(t.categoria)} · ${dataBr(t.data)}'
                            ' · ${dados.contas[t.contaId] ?? 'conta ${t.contaId}'}'),
                        trailing: Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            Text(
                              '${t.despesa ? '- ' : '+ '}${moeda(t.valorCentavos)}',
                              style: TextStyle(
                                fontWeight: FontWeight.bold,
                                color: t.despesa ? Colors.red.shade700 : Colors.green.shade700,
                              ),
                            ),
                            IconButton(
                              icon: const Icon(Icons.delete_outline),
                              tooltip: 'Remover',
                              onPressed: () => _remover(t),
                            ),
                          ],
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
