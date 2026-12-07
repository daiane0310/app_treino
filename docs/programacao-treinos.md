# Programação semanal e exclusão de treinos

O Personal pode selecionar vários dias no cadastro ou na edição. O Aluno pode filtrar por dia, reconhecer o treino previsto para hoje no horário do navegador e executar treinos de qualquer dia. A execução não altera a programação.

A migration aditiva V5 acrescenta o campo de dias da semana. Zero representa treino sem programação. A edição por clientes antigos preserva os dias quando o campo não é enviado. A programação não modifica snapshots nem sessões anteriores.

A exclusão definitiva exige confirmação, Personal responsável e vínculo atual. O backend serializa a exclusão com o início de uma sessão e devolve HTTP 409 quando existe qualquer execução. Nesse caso, o Personal pode inativar o treino. A exclusão de um treino sem sessões remove, em uma transação, suas séries e itens de prescrição. O catálogo compartilhado é preservado.
