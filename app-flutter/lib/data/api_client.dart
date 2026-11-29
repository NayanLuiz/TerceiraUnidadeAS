import 'dart:async';
import 'dart:convert';

import 'package:http/http.dart' as http;

import '../core/config.dart';

/// Serviço fora do ar ou sem resposta (RF17). A tela mostra um aviso no lugar do conteúdo.
class ServicoIndisponivel implements Exception {
  ServicoIndisponivel(this.servico);
  final String servico;

  @override
  String toString() => 'Serviço de $servico indisponível.';
}

/// Resposta de erro da API (Problem Details, docs/05).
class ApiErro implements Exception {
  ApiErro(this.status, this.mensagem);
  final int status;
  final String mensagem;

  @override
  String toString() => mensagem;
}

/// Cliente HTTP base das duas APIs: header X-Usuario-Id, timeout e tradução de erros.
class ApiClient {
  ApiClient(this.baseUrl, this.servico);

  final String baseUrl;
  final String servico;
  final _http = http.Client();

  static const _timeout = Duration(seconds: 5);

  Map<String, String> get _headers => {
        'X-Usuario-Id': Config.usuarioId,
        'Content-Type': 'application/json',
      };

  Uri _uri(String path, Map<String, String>? query) {
    final uri = Uri.parse('$baseUrl$path');
    return query == null || query.isEmpty ? uri : uri.replace(queryParameters: query);
  }

  Future<dynamic> get(String path, [Map<String, String>? query]) =>
      _enviar(() => _http.get(_uri(path, query), headers: _headers));

  Future<dynamic> post(String path, Object corpo) =>
      _enviar(() => _http.post(_uri(path, null), headers: _headers, body: jsonEncode(corpo)));

  Future<dynamic> put(String path, Object corpo) =>
      _enviar(() => _http.put(_uri(path, null), headers: _headers, body: jsonEncode(corpo)));

  Future<dynamic> patch(String path) =>
      _enviar(() => _http.patch(_uri(path, null), headers: _headers));

  Future<dynamic> delete(String path) =>
      _enviar(() => _http.delete(_uri(path, null), headers: _headers));

  Future<dynamic> _enviar(Future<http.Response> Function() requisicao) async {
    final http.Response r;
    try {
      r = await requisicao().timeout(_timeout);
    } catch (_) {
      // Timeout, conexão recusada (SocketException/ClientException) ou erro de rede no Web.
      throw ServicoIndisponivel(servico);
    }
    dynamic corpo;
    try {
      corpo = r.bodyBytes.isEmpty ? null : jsonDecode(utf8.decode(r.bodyBytes));
    } on FormatException {
      corpo = null;
    }
    if (r.statusCode >= 200 && r.statusCode < 300) return corpo;
    if (r.statusCode == 502 || r.statusCode == 503 || r.statusCode == 504) {
      throw ServicoIndisponivel(servico);
    }
    throw ApiErro(r.statusCode, _mensagem(r.statusCode, corpo));
  }

  static String _mensagem(int status, dynamic corpo) {
    if (corpo is Map) {
      final erros = corpo['erros'];
      if (erros is List && erros.isNotEmpty) {
        return erros.map((e) => '${e['campo']}: ${e['mensagem']}').join('\n');
      }
      if (corpo['detail'] is String) return corpo['detail'] as String;
    }
    return 'Erro $status.';
  }
}
