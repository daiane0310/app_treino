# Fichas completas e programação semanal

O Personal abre o aluno vinculado e seleciona **Criar treino**. No formulário, informa o nome, os dias e a descrição opcional, adiciona exercícios do catálogo, preenche séries e orientações e ajusta a ordem. **Salvar treino completo** grava a ficha em uma transação. A opção **Editar ficha** fica no detalhe do treino. Remover um exercício da ficha inativa a prescrição, preservando a referência dos snapshots anteriores.

Em **Meus treinos**, o Aluno vê a semana de segunda a domingo. O dia atual usa a data local do dispositivo. Dias vazios mostram **Descanso**, e fichas antigas sem dias ficam em **Treinos sem programação**. A seleção abre o treino com todos os exercícios na ordem prescrita. O dia da semana orienta a escolha, e a disponibilidade para iniciar o treino continua sendo determinada pelas regras existentes.

O backend usa os relacionamentos e o calendário da V5. A edição exige a versão retornada pela consulta da ficha. Em caso de conflito HTTP 409, os campos digitados permanecem na tela. Para carregar a ficha atualizada, copie as alterações que deseja preservar antes de reabrir o editor.

## Publicação em teste após autorização

1. Confirme o SHA aprovado e o ambiente de teste no Northflank, na Vercel e no Neon. Confira o ponto de recuperação da branch de teste e a versão do Flyway. Esta alteração não adiciona migration.
2. Atualize o backend no Northflank primeiro. Confirme a saúde da API e as permissões do novo endpoint e verifique a origem CORS da Vercel.
3. Atualize o frontend de teste na Vercel com a URL da API de teste. Valide o editor, a programação semanal, a execução e a PWA em HTTPS com contas fictícias. Preserve o Render de fallback.
4. Caso seja preciso reverter, restaure o frontend anterior antes do backend. Os endpoints anteriores e a V5 continuam compatíveis.

## Frentes registradas

- Ciclo de contas, incluindo CPF, nascimento, status e revogação de sessões.
- Convites e recuperação de senha com e-mail transacional.
- Vínculos temporais e política de acesso ao histórico após transferência. A proposta continua em [histórico de vínculos](historico-vinculos-proposta.md).
- Armazenamento privado e autorizado de imagens e vídeos.
