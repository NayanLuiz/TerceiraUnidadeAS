import '../core/config.dart';
import '../domain/models.dart';
import 'api_client.dart';

/// alertas-service (porta 8082).
class AlertasApi {
  final _c = ApiClient(Config.alertasUrl, 'alertas');

  Future<List<Orcamento>> orcamentos(String mes) async =>
      (await _c.get('/orcamentos', {'mes': mes}) as List).map((j) => Orcamento.fromJson(j)).toList();

  Future<void> criarOrcamento(String categoria, int limiteCentavos) =>
      _c.post('/orcamentos', {'categoria': categoria, 'limiteCentavos': limiteCentavos});

  Future<void> alterarOrcamento(int id, int limiteCentavos) =>
      _c.put('/orcamentos/$id', {'limiteCentavos': limiteCentavos});

  Future<void> removerOrcamento(int id) => _c.delete('/orcamentos/$id');

  Future<List<Alerta>> alertas({bool naoLidos = false}) async =>
      (await _c.get('/alertas', {'naoLidos': '$naoLidos'}) as List).map((j) => Alerta.fromJson(j)).toList();

  Future<int> contarNaoLidos() async => (await alertas(naoLidos: true)).length;

  Future<void> marcarLido(int id) => _c.patch('/alertas/$id/lido');
}
