# Design system

## Direção visual

- No desktop, integrar barra superior e menu lateral em grafite. Na barra ficam a identificação da sessão e o controle de tema. O título abre a área de trabalho, com fundo neutro e painéis brancos no tema claro, ou fundo grafite e painéis um pouco mais claros no escuro.
- Na Visão Geral, abrir com três cartões baixos de saldo disponível, tipo de conta e chave Pix. Abaixo, reservar cerca de dois terços da largura para movimentações recentes. Na coluna auxiliar, listar ações rápidas em linhas com ícones e colocar detalhes da conta logo abaixo.
- Usar azul-petróleo para ações principais, com variação mais clara no tema escuro. Reservar verde e vermelho para feedback e valores, acompanhados de texto ou sinal.
- Aplicar a mesma tipografia e os mesmos estados de formulário ao login, cadastro, operações e área administrativa.
- [Referência visual aprovada do C6 Web Banking](https://cms-assets-p.c6bank.com.br/uploads/frame-1000004689-1.png)

## Tokens

| Tokens | Claro | Escuro | Uso |
|---|---|---|---|
| `--background`, `--surface`, `--sidebar`, `--surface-hover` | #F4F5F5, #FFFFFF, #25282B, #EFF2F2 | #181B1D, #23272A, #1B1E21, #26363D | Fundo, painéis, navegação e realce |
| `--text`, `--text-secondary`, `--sidebar-text` | #25282B, #475B63, #E0EBEE | #EDF5F6, #BACBD0, #E0EBEE | Títulos, texto secundário e navegação |
| `--border`, `--border-input` | #DADFE1, #798E96 | #3A4E56, #77919B | Divisórias e limites dos campos |
| `--primary`, `--primary-hover`, `--primary-text`, `--focus-ring` | #00656B, #004D52, #FFFFFF, #007880 | #83DAD4, #ABEAE5, #10292B, #8FE7DF | Ação, texto sobre a ação e foco |
| `--positive`, `--negative`, `--warning` | #176747, #A23138, #805300 | #8CDEB3, #FFABB0, #F4CE86 | Entradas, saídas, erros e avisos |

Os temas compartilham `--radius-control` de 6 px, `--radius-panel` de 7 px, `--font-sans` com Instrument Sans e fallback de sistema, `--duration-fast` de 150 ms e `--ease-out`. Qualquer componente com fundo `--primary` usa texto `--primary-text`. O login, o cadastro, os formulários e a administração reutilizam as mesmas cores de superfície, texto, campo e foco.

A página aplica o tema antes de carregar o CSS. Sem escolha salva, usa o tema claro, inclusive se o sistema estiver em modo escuro. O botão sol/lua no login e na barra superior altera o mesmo tema e grava apenas `claro` ou `escuro` em `sistema-banco.tema`. Se o armazenamento falhar, a escolha manual dura enquanto a página estiver aberta, inclusive ao entrar e sair da conta. Os temas compartilham a estrutura, a tipografia e os espaçamentos.

## Medidas e regras

- Desktop com navegação lateral de 204 px, barra superior de 52 px e margem interna de 20 px na área de trabalho. Usar 16 px de margem interna no celular.
- Usar 12 px entre cartões de resumo e 14 px entre os painéis. As linhas de navegação têm altura mínima de 36 px no desktop e 44 px no celular.
- O título de 23 px fica na área de trabalho. Usar saldo de 27 px no resumo e no Extrato. Usar algarismos tabulares e formatação monetária em reais. Alinhar valores à direita nas tabelas.
- Identificar a seção ativa com um traço na borda esquerda e peso de texto maior.
- No Extrato, usar a mesma largura da Visão Geral e manter a atualização junto do saldo. Na tabela, dar prioridade à descrição e ao valor, com data em segundo plano. Diferenciar entradas e saídas por rótulo e sinal. Na área administrativa, dar prioridade à tabela de contas e à ordenação por saldo.
- Manter campos com rótulos visíveis e agrupar dados e ação de confirmação no mesmo painel. Usar os mesmos tokens para mensagens, estados vazios, erros e carregamento.
- Em telas estreitas, recolher a navegação, empilhar ações quando necessário e colocar a data abaixo da descrição nas linhas de movimentação. Manter visíveis os valores e as ações essenciais.
- Usar foco visível, navegação por teclado e contraste suficiente. Centralizar os tokens no CSS em vez de repetir valores nos componentes.

## Movimento

- Usar transições de 150 ms para foco, hover e seleção. A abertura da navegação compacta pode usar opacidade e deslocamento curto em até 200 ms.
- Durante operações, indicar o envio no botão e bloquear novo envio enquanto a requisição estiver pendente. Exibir mensagens de sucesso e erro em uma região anunciada ao leitor de tela.
- Com `prefers-reduced-motion: reduce`, aplicar os estados finais imediatamente.

## Ordem de aplicação

1. Visão Geral e Extrato.
2. Transferência, Depósito e Saque.
3. Login e Cadastro.
4. Área Administrativa.
