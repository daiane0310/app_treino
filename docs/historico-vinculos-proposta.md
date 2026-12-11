# Histórico de vínculos

## Implementação V10 e regras aprovadas

A V10 conserva os IDs e valores antigos. Acrescenta ao vínculo início e encerramento com fuso, operador, operação e motivo. Substitui a unicidade global por um índice de vínculo ativo por aluno. A nova referência da prescrição ao período usa chave estrangeira composta para garantir aluno e Personal compatíveis. A criação e a mudança de vínculo são serializadas por aluno, e a referência nova da prescrição é gravada com o período ativo bloqueado.

Os vínculos legados continuam ativos e sem início absoluto imputado. A referência de período é atribuída às novas prescrições. Antes do encerramento de um vínculo legado, mantemos o acesso já disponível. Depois, prescrições legadas sem período comprovado ficam restritas ao Aluno e ao ADMIN. O aluno mantém a possibilidade de executar os seus treinos já prescritos. Uma nova execução após o encerramento fica fora do intervalo autorizado para o antigo Personal. Prescrições vinculadas a períodos encerrados ficam somente para consulta, inclusive nas rotas usadas pelo editor de ficha.

O corte é semiaberto. O Personal anterior consulta somente sessões comprovadamente concluídas antes do encerramento, iniciadas no período e ligadas a uma prescrição do próprio período. A mesma regra se aplica à listagem, aos gráficos, à frequência e à consulta direta. Sessões iniciadas antes e concluídas após o encerramento permanecem integralmente acessíveis ao Aluno e ficam fora do acesso do antigo Personal. O acesso administrativo segue as permissões existentes.

Correções ficam disponíveis para vínculos sem treinos ou histórico. A operação preserva o registro corrigido como evento administrativo e abre outro vínculo. Vínculos com atividade exigem análise individual, preservando autoria, registros e datas originais. O fluxo automático retorna conflito para encaminhar esses casos à análise. A transferência registra motivo, operador e corte comum, preserva os históricos e restringe cada Personal ao período correspondente. Treinos, execuções e snapshots mantêm suas associações originais.

## Publicação e recuperação

Exercitar a evolução V5 → V10 em uma cópia descartável representativa, conferindo contagens, relações, vínculos ativos, autoria e snapshots. Antes da publicação autorizada, registrar o ponto de recuperação da branch de teste, conferir o destino, suspender escritas durante a troca e guardar os SHAs das imagens. A checagem de Flyway ocorre na inicialização. Os ajustes V1–V5 permanecem intactos.

Depois de registrar períodos encerrados ou múltiplos vínculos para um aluno, o backend antigo não é compatível com o comportamento novo, mesmo que consiga iniciar. Se houver falha, desabilitar ações administrativas e priorizar correção progressiva. Para validar uma recuperação anterior, criar uma branch isolada do backup e reconciliar quaisquer alterações posteriores antes de substituir um destino remoto.
