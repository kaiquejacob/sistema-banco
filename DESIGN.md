# Design system

## Direção visual

- A abertura pública usa uma coluna de texto e ações à esquerda e um notebook à direita. O fundo grafite recebe iluminação radial neutra. A imagem na tela do notebook é uma captura estática da Visão Geral com dados fictícios.
- A tela de acesso usa uma faixa grafite com cerca de um terço da largura em desktop, com a marca em cima e o link Voltar ao início embaixo. O painel branco contém abas, rótulos visíveis e botões grafite. O cadastro emparelha CPF e tipo de conta, e-mail e CEP, saldo inicial e senha. Em telas estreitas, empilhe as colunas e permita que os campos ocupem toda a largura.
- O símbolo de banco em traço fino tem telhado, três colunas e base. O mesmo SVG é usado na abertura, no acesso e no cabeçalho dos painéis autenticados.
- A área autenticada tem barra superior e menu grafite, fundo claro e cartões brancos. A Visão Geral mantém as movimentações à esquerda e as ações rápidas e os detalhes à direita. O esquema claro é fixo e independe da preferência do navegador.
- Reserve verde e vermelho para feedback e valores, acompanhados de texto ou sinal.

## Tokens

| Tokens | Valores | Uso |
|---|---|---|
| `--background`, `--surface`, `--sidebar`, `--surface-hover` | #F3F3F3, #FFFFFF, #242424, #EFEFEF | Fundo, painéis, navegação e realce |
| `--text`, `--text-secondary`, `--sidebar-text` | #242424, #505050, #F5F5F5 | Texto e navegação |
| `--border`, `--border-input` | #DEDEDE, #A0A0A0 | Divisórias e campos |
| `--primary`, `--primary-hover`, `--primary-text`, `--focus-ring` | #303030, #181818, #FFFFFF, #555555 | Ações e foco |
| `--positive`, `--negative`, `--warning` | #176747, #A23138, #805300 | Valores e mensagens |

A fonte é Instrument Sans quando disponível, com fallback de sistema. Os controles compartilham estados de foco visível e transições curtas.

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
