# Catálogos e modelos de ficha

Em **Exercícios**, o Personal pode pesquisar o catálogo geral e incluir, editar ou inativar seus próprios exercícios. A Administração continua gerenciando o catálogo geral e pode consultar registros particulares para supervisão. A criação e a atualização do catálogo particular exigem o perfil PERSONAL e a propriedade do registro. Adicionar um exercício particular a uma prescrição também exige que o exercício pertença ao Personal responsável pela ficha.

Em **Modelos**, o ADMIN cria modelos gerais e cada Personal cria modelos próprios. Cada modelo contém dias, descrição, exercícios ordenados, séries e orientações. Abra **Criar ficha de treino** para um aluno vinculado e selecione **Usar modelo** para copiar seu conteúdo ao formulário. Ajustar a ficha ou o modelo depois da cópia é independente. Inativar um exercício preserva prescrições anteriores e impede novas inclusões. Se um modelo contiver um exercício inativo, remova o item indisponível da cópia ou atualize o modelo.

## Banco e reversão

A V7 adiciona uma coluna opcional de proprietário ao catálogo e cria a tabela de modelos. Todos os exercícios existentes permanecem no catálogo geral. A migração deixa prescrições, execuções e resultados intactos. Os itens de um modelo guardam IDs de catálogo e valores prescritos servindo de rascunho. A aplicação salva uma nova ficha pelo fluxo já existente, com suas próprias linhas de prescrição e séries.

Antes da publicação futura, confira o ponto de recuperação do banco de teste, o SHA autorizado e as migrations aplicadas. Atualize primeiro o backend de teste e depois o frontend. Para reverter a aplicação, use o frontend e o backend anteriores na ordem inversa. Preserve a estrutura aditiva e os dados gravados para uma eventual reaplicação. Uma recuperação de banco deve ser validada separadamente em cópia descartável.
