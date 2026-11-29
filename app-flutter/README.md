# App Flutter — Finanças + Alertas

Quatro telas (Contas, Transações, Orçamentos, Alertas) consumindo os dois serviços.
Quando um serviço cai, só as telas dele mostram "serviço indisponível" (RF17).

## Rodar

Este diretório tem só `lib/` e `pubspec.yaml`. Na primeira vez, gere as pastas de plataforma
(o `flutter create` não sobrescreve os arquivos que já existem):

```bash
cd app-flutter
flutter create . --project-name financas_app --platforms=web,android
flutter pub get
```

Com o backend de pé (`docker compose up -d --build` na raiz):

```bash
# Flutter Web / desktop
flutter run -d chrome

# Emulador Android
flutter run --dart-define=TRANSACOES_URL=http://10.0.2.2:8081 \
            --dart-define=ALERTAS_URL=http://10.0.2.2:8082
```

`--dart-define=USUARIO_ID=2` troca o usuário (header `X-Usuario-Id`, padrão 1).

No Android, o backend é HTTP sem TLS: se der erro de "cleartext", adicione
`android:usesCleartextTraffic="true"` na tag `<application>` de `android/app/src/main/AndroidManifest.xml`.

## Estrutura

```
lib/
├── main.dart
├── core/      config (URLs via --dart-define), formatação de moeda e datas
├── data/      ApiClient (timeout, X-Usuario-Id, erros), TransacoesApi, AlertasApi
├── domain/    Conta, Transacao, Orcamento, Alerta
└── ui/        uma tela por aba + home_page (navegação e contador de não lidos)
```
