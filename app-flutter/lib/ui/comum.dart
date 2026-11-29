import 'package:flutter/material.dart';

import '../core/formato.dart';
import '../data/api_client.dart';

/// Mostra carregando, erro (com aviso de serviço indisponível, RF17) ou o conteúdo.
class Conteudo<T> extends StatelessWidget {
  const Conteudo({super.key, required this.future, required this.onRetry, required this.builder});

  final Future<T>? future;
  final VoidCallback onRetry;
  final Widget Function(BuildContext context, T dados) builder;

  @override
  Widget build(BuildContext context) {
    return FutureBuilder<T>(
      future: future,
      builder: (context, snap) {
        if (snap.connectionState != ConnectionState.done) {
          return const Center(child: CircularProgressIndicator());
        }
        if (snap.hasError) return Falha(erro: snap.error!, onRetry: onRetry);
        return builder(context, snap.data as T);
      },
    );
  }
}

class Falha extends StatelessWidget {
  const Falha({super.key, required this.erro, required this.onRetry});

  final Object erro;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    final indisponivel = erro is ServicoIndisponivel;
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(indisponivel ? Icons.cloud_off : Icons.error_outline,
                size: 56, color: Theme.of(context).colorScheme.error),
            const SizedBox(height: 12),
            Text(
              indisponivel ? '$erro\nAs outras telas continuam funcionando.' : '$erro',
              textAlign: TextAlign.center,
            ),
            const SizedBox(height: 12),
            FilledButton.tonal(onPressed: onRetry, child: const Text('Tentar novamente')),
          ],
        ),
      ),
    );
  }
}

class Vazio extends StatelessWidget {
  const Vazio(this.texto, {super.key});
  final String texto;

  @override
  Widget build(BuildContext context) =>
      Center(child: Text(texto, style: TextStyle(color: Theme.of(context).hintColor)));
}

/// Barra "< novembro de 2026 >" para trocar de mês.
class SeletorMes extends StatelessWidget {
  const SeletorMes({super.key, required this.mes, required this.onChanged});

  final DateTime mes;
  final ValueChanged<DateTime> onChanged;

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        IconButton(
          icon: const Icon(Icons.chevron_left),
          onPressed: () => onChanged(DateTime(mes.year, mes.month - 1)),
        ),
        Text(nomeMes(mes), style: Theme.of(context).textTheme.titleMedium),
        IconButton(
          icon: const Icon(Icons.chevron_right),
          onPressed: () => onChanged(DateTime(mes.year, mes.month + 1)),
        ),
      ],
    );
  }
}

/// Executa uma ação da API e mostra o erro num SnackBar. Devolve true se deu certo.
Future<bool> executar(BuildContext context, Future<void> Function() acao, {String? sucesso}) async {
  final messenger = ScaffoldMessenger.of(context);
  try {
    await acao();
    if (sucesso != null) messenger.showSnackBar(SnackBar(content: Text(sucesso)));
    return true;
  } catch (e) {
    messenger.showSnackBar(SnackBar(content: Text('$e'), backgroundColor: Colors.red.shade700));
    return false;
  }
}

Future<bool> confirmar(BuildContext context, String pergunta) async {
  final ok = await showDialog<bool>(
    context: context,
    builder: (ctx) => AlertDialog(
      content: Text(pergunta),
      actions: [
        TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Cancelar')),
        FilledButton(onPressed: () => Navigator.pop(ctx, true), child: const Text('Confirmar')),
      ],
    ),
  );
  return ok ?? false;
}

/// Campo de valor em reais, ex.: "250,00".
class CampoMoeda extends StatelessWidget {
  const CampoMoeda({super.key, required this.controller, required this.rotulo, this.permiteNegativo = false});

  final TextEditingController controller;
  final String rotulo;
  final bool permiteNegativo;

  @override
  Widget build(BuildContext context) {
    return TextFormField(
      controller: controller,
      decoration: InputDecoration(labelText: rotulo, prefixText: 'R\$ '),
      keyboardType: const TextInputType.numberWithOptions(decimal: true, signed: true),
      validator: (v) {
        final texto = (v ?? '').trim();
        final negativo = permiteNegativo && texto.startsWith('-');
        final c = lerMoeda(negativo ? texto.substring(1) : texto);
        if (c == null) return 'Valor inválido';
        if (!permiteNegativo && c <= 0) return 'Deve ser maior que zero';
        return null;
      },
    );
  }

  /// Centavos do texto do controller (chamar só depois de validar).
  static int centavos(TextEditingController c) {
    final texto = c.text.trim();
    if (texto.startsWith('-')) return -(lerMoeda(texto.substring(1)) ?? 0);
    return lerMoeda(texto) ?? 0;
  }
}
