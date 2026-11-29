/// Modelos do domínio, lidos do JSON das APIs (docs/05-apis.md). Dinheiro sempre em centavos.

const categorias = {
  'ALIMENTACAO': 'Alimentação',
  'MORADIA': 'Moradia',
  'TRANSPORTE': 'Transporte',
  'SAUDE': 'Saúde',
  'EDUCACAO': 'Educação',
  'LAZER': 'Lazer',
  'SALARIO': 'Salário',
  'OUTROS': 'Outros',
};

const tiposConta = {'CORRENTE': 'Conta corrente', 'POUPANCA': 'Poupança', 'CARTEIRA': 'Carteira'};

String rotuloCategoria(String c) => categorias[c] ?? c;

class Conta {
  Conta.fromJson(Map<String, dynamic> j)
      : id = j['id'] as int,
        nome = j['nome'] as String,
        tipo = j['tipo'] as String,
        saldoInicialCentavos = j['saldoInicialCentavos'] as int,
        saldoAtualCentavos = j['saldoAtualCentavos'] as int;

  final int id;
  final String nome;
  final String tipo;
  final int saldoInicialCentavos;
  final int saldoAtualCentavos;
}

class Transacao {
  Transacao.fromJson(Map<String, dynamic> j)
      : id = j['id'] as int,
        contaId = j['contaId'] as int,
        descricao = j['descricao'] as String,
        valorCentavos = j['valorCentavos'] as int,
        natureza = j['natureza'] as String,
        categoria = j['categoria'] as String,
        data = j['data'] as String;

  final int id;
  final int contaId;
  final String descricao;
  final int valorCentavos;
  final String natureza;
  final String categoria;
  final String data;

  bool get despesa => natureza == 'DESPESA';
}

class Orcamento {
  Orcamento.fromJson(Map<String, dynamic> j)
      : id = j['id'] as int,
        categoria = j['categoria'] as String,
        limiteCentavos = j['limiteCentavos'] as int,
        gastoCentavos = j['gastoCentavos'] as int,
        percentual = j['percentual'] as int;

  final int id;
  final String categoria;
  final int limiteCentavos;
  final int gastoCentavos;
  final int percentual;
}

class Alerta {
  Alerta.fromJson(Map<String, dynamic> j)
      : id = j['id'] as int,
        tipo = j['tipo'] as String,
        categoria = j['categoria'] as String,
        anoMes = j['anoMes'] as String,
        mensagem = j['mensagem'] as String,
        lido = j['lido'] as bool,
        criadoEm = DateTime.parse(j['criadoEm'] as String).toLocal();

  final int id;
  final String tipo;
  final String categoria;
  final String anoMes;
  final String mensagem;
  final bool lido;
  final DateTime criadoEm;
}
