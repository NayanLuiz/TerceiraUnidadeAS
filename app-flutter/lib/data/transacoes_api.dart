import '../core/config.dart';
import '../domain/models.dart';
import 'api_client.dart';

/// transacoes-service (porta 8081).
class TransacoesApi {
  final _c = ApiClient(Config.transacoesUrl, 'transações');

  Future<List<Conta>> contas() async =>
      (await _c.get('/contas') as List).map((j) => Conta.fromJson(j)).toList();

  Future<void> criarConta(String nome, String tipo, int saldoInicialCentavos) =>
      _c.post('/contas', {'nome': nome, 'tipo': tipo, 'saldoInicialCentavos': saldoInicialCentavos});

  Future<List<Transacao>> transacoes(String mes) async =>
      (await _c.get('/transacoes', {'mes': mes}) as List).map((j) => Transacao.fromJson(j)).toList();

  Future<void> criarTransacao({
    required int contaId,
    required String descricao,
    required int valorCentavos,
    required String natureza,
    required String categoria,
    required String data,
  }) =>
      _c.post('/transacoes', {
        'contaId': contaId,
        'descricao': descricao,
        'valorCentavos': valorCentavos,
        'natureza': natureza,
        'categoria': categoria,
        'data': data,
      });

  Future<void> removerTransacao(int id) => _c.delete('/transacoes/$id');
}
