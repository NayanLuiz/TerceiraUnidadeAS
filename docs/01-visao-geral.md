# 01 — Visão geral

## Problema

Quem controla as próprias finanças costuma registrar os gastos, mas só percebe que passou do orçamento no fim do mês, quando já não dá para reagir. Faltam um teto de gasto por categoria e um aviso no momento em que o limite está perto de ser atingido.

## Solução

Uma aplicação com duas responsabilidades independentes, cada uma em um microsserviço:

1. **Registro financeiro** (`transacoes-service`): o usuário cadastra contas (corrente, poupança, carteira) e lança receitas e despesas. É a fonte da verdade sobre o dinheiro.
2. **Acompanhamento de orçamento** (`alertas-service`): o usuário define um teto mensal por categoria (por exemplo, Alimentação: R$ 1.000,00). A cada despesa registrada, o serviço recalcula quanto já foi gasto no mês e gera alertas quando o gasto se aproxima do teto, ultrapassa o teto ou quando uma única despesa é grande demais.

O registro de transações **não depende** do serviço de alertas. Se os alertas estiverem fora do ar, o usuário continua lançando transações, e os alertas são gerados assim que o serviço voltar.

Um **app Flutter** (disciplina de PDM) é o cliente das duas APIs.

## Ator

| Ator | Descrição |
|---|---|
| Usuário | Pessoa que usa o app para registrar finanças e acompanhar orçamentos. |

Não há autenticação real (ver [ADR-007](12-decisoes.md#adr-007--sem-autenticação-usuário-identificado-por-header)). O usuário é identificado pelo header `X-Usuario-Id`.

## Escopo

**Dentro do escopo**

- Cadastro e listagem de contas, com saldo atual calculado.
- Registro, listagem por mês e remoção de transações.
- Cadastro, alteração, remoção e listagem de orçamentos mensais por categoria.
- Geração automática de alertas por regras (perto do teto, teto estourado, gasto alto).
- Listagem de alertas e marcação como lido.
- Comunicação assíncrona entre os serviços via RabbitMQ.
- App Flutter com quatro telas: Contas, Transações, Orçamentos, Alertas.
- Ambiente completo subindo com `docker compose up`.

**Fora do escopo**

- Autenticação e cadastro de usuários.
- Edição de transação. Para corrigir, o usuário remove e lança de novo.
- Transferência entre contas, cartão de crédito, parcelamento, multimoeda.
- Notificação push real. O app consulta os alertas pela API.
- Deploy em nuvem.
- Remoção de contas.

## Glossário

| Termo | Significado |
|---|---|
| **Conta** | Lugar onde o dinheiro está: conta corrente, poupança ou carteira. |
| **Transação** | Movimento de dinheiro em uma conta. Tem valor, natureza, categoria e data. |
| **Natureza** | `RECEITA` (entrada) ou `DESPESA` (saída). |
| **Categoria** | Classificação da transação: `ALIMENTACAO`, `MORADIA`, `TRANSPORTE`, `SAUDE`, `EDUCACAO`, `LAZER`, `SALARIO`, `OUTROS`. |
| **Orçamento** | Teto de gasto mensal de um usuário para uma categoria. Vale para todos os meses. |
| **Gasto mensal** | Soma das despesas de um usuário em uma categoria dentro de um mês. Mantido pelo `alertas-service` a partir dos eventos. |
| **Alerta** | Aviso gerado por uma regra quando o gasto mensal ou uma despesa atinge certa condição. |
| **Evento** | Mensagem publicada no RabbitMQ informando que algo aconteceu (`TRANSACAO_CRIADA`, `TRANSACAO_REMOVIDA`). |
| **AnoMes** | Mês de referência no formato `AAAA-MM`, por exemplo `2026-11`. |
| **Centavos** | Todo valor monetário é um inteiro em centavos. R$ 159,90 = `15990`. |
