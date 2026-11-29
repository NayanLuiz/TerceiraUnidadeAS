/// Formatação em português: moeda, datas e meses.

const _meses = [
  'janeiro', 'fevereiro', 'março', 'abril', 'maio', 'junho',
  'julho', 'agosto', 'setembro', 'outubro', 'novembro', 'dezembro',
];

/// 100000 → "R$ 1.000,00"
String moeda(int centavos) {
  final sinal = centavos < 0 ? '-' : '';
  final abs = centavos.abs();
  final reais = (abs ~/ 100).toString().replaceAllMapped(
        RegExp(r'\B(?=(\d{3})+(?!\d))'),
        (_) => '.',
      );
  final cents = (abs % 100).toString().padLeft(2, '0');
  return '${sinal}R\$ $reais,$cents';
}

/// "1.000,50", "250" ou "R$ 12,3" → centavos. Null se não for um valor válido.
int? lerMoeda(String texto) {
  final t = texto.replaceAll('R\$', '').replaceAll(' ', '').replaceAll('.', '');
  if (t.isEmpty) return null;
  final partes = t.split(',');
  if (partes.length > 2) return null;
  final reais = int.tryParse(partes[0].isEmpty ? '0' : partes[0]);
  if (reais == null) return null;
  var cents = 0;
  if (partes.length == 2) {
    final c = partes[1];
    if (c.isEmpty || c.length > 2 || int.tryParse(c) == null) return null;
    cents = int.parse(c.padRight(2, '0'));
  }
  return reais * 100 + cents;
}

/// Primeiro dia do mês, usado como "mês" nas telas.
DateTime mesDe(DateTime d) => DateTime(d.year, d.month);

/// DateTime(2026, 11) → "2026-11", formato das APIs.
String anoMes(DateTime mes) => '${mes.year}-${mes.month.toString().padLeft(2, '0')}';

/// DateTime(2026, 11) → "novembro de 2026"
String nomeMes(DateTime mes) => '${_meses[mes.month - 1]} de ${mes.year}';

/// DateTime → "2026-11-28", formato das APIs.
String dataIso(DateTime d) =>
    '${d.year}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

/// "2026-11-28" → "28/11/2026"
String dataBr(String iso) {
  final p = iso.split('-');
  return p.length == 3 ? '${p[2]}/${p[1]}/${p[0]}' : iso;
}
