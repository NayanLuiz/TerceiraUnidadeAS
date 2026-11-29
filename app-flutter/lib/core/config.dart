/// URLs dos serviços e usuário, via --dart-define (docs/09-infra-e-execucao.md).
class Config {
  static const transacoesUrl =
      String.fromEnvironment('TRANSACOES_URL', defaultValue: 'http://localhost:8081');
  static const alertasUrl =
      String.fromEnvironment('ALERTAS_URL', defaultValue: 'http://localhost:8082');
  static const usuarioId = String.fromEnvironment('USUARIO_ID', defaultValue: '1');
}
