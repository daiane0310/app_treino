# Proposta de histórico de vínculos

A V1 impõe uma linha única por aluno e registra apenas `criado_em`, sem fuso horário. Treinos registram aluno e Personal responsável, mas não identificam o período nem distinguem o responsável do autor efetivo de uma alteração administrativa. Execuções guardam os snapshots prescritos e horários de início e fim. As séries realizadas não guardam o horário de cada gravação nem versões anteriores. Com os dados atuais, não é possível reconstruir encerramentos, retornos ao mesmo Personal ou a autoria de todas as mudanças.

## Estrutura proposta, sujeita à aprovação

- Criar uma tabela de períodos com identificador próprio, aluno, Personal, `iniciado_em timestamptz` e `encerrado_em timestamptz` opcional. Usar intervalo semiaberto `[início, fim)`, validação de fim posterior ao início e unicidade parcial por aluno para vínculos ativos. Serializar alterações pela linha do aluno e impedir sobreposições. O retorno ao mesmo Personal abre outro período.
- Vincular novas prescrições ao período e guardar o identificador do autor efetivo da criação e das alterações quando a autoria for necessária. Preservar a referência do Personal responsável. A execução guarda o período autorizado e usa os snapshots originais.
- Proposta conservadora para sessões que atravessam o encerramento: o Aluno pode concluir e ver toda a sessão. Sem histórico de resultados por gravação, o Personal antigo fica sem acesso à execução inteira. Para conceder acesso parcial, seria necessário registrar versões imutáveis dos resultados com horário e escopo verificáveis.
- A migração futura deve importar o vínculo confirmado como ativo, com início verificado ou sinalizado como desconhecido. Registros legados sem comprovação ficam acessíveis ao Aluno e ao ADMIN pelo fluxo existente. Não retrodatamos vínculos nem inferimos períodos anteriores a partir de resultados.
- Aplicar o mesmo escopo no SQL da listagem, nos totais, nos gráficos e no detalhe direto. Verificar identidade autenticada e titularidade do aluno, vínculo e período, autoria da prescrição e janela de execução. IDs e filtros do cliente só restringem o conjunto autorizado. Escritas exigem vínculo ativo e autoria autorizada, com a verificação repetida na transação.

## Limite desta etapa

O acompanhamento do Personal usa o vínculo atual e as prescrições desse Personal criadas a partir da data registrada do vínculo, comparando as duas datas locais já armazenadas. Ele não habilita acesso a antigos alunos. Essa regra provisória não reconstrói períodos nem normaliza horários antigos. A área do Aluno mantém seu histórico integral.

Uma nova migration aditiva é necessária para a regra completa. Sua implementação, a política para sessões atravessadas e a interface de desvinculação e transferência dependem de aprovação. V1–V4 permanecem intactas.

## Implementação V10 em revisão

A V10 conserva os IDs e valores antigos. Acrescenta ao vínculo início e encerramento com fuso, operador, operação e motivo. Substitui a unicidade global por um índice de vínculo ativo por aluno. A nova referência da prescrição ao período usa chave estrangeira composta para garantir aluno e Personal compatíveis. A criação e a mudança de vínculo são serializadas por aluno, e a referência nova da prescrição é gravada com o período ativo bloqueado.

Os vínculos legados continuam ativos e sem início absoluto imputado. Atribuímos a referência de período somente às novas prescrições. Antes do encerramento de um vínculo legado, mantemos o acesso já disponível. Depois, prescrições legadas sem período comprovado ficam restritas ao Aluno e ao ADMIN. O aluno mantém a possibilidade de executar os seus treinos já prescritos. Uma nova execução após o encerramento fica fora do intervalo autorizado para o antigo Personal. Prescrições vinculadas a períodos encerrados ficam somente para consulta, inclusive nas rotas usadas pelo editor de ficha.

O corte é semiaberto. O Personal anterior consulta somente sessões comprovadamente concluídas antes do encerramento, iniciadas no período e ligadas a uma prescrição do próprio período. A mesma regra se aplica à listagem, aos gráficos, à frequência e à consulta direta. Para aprovação posterior, é preciso decidir se sessões iniciadas antes e concluídas depois do encerramento devem continuar ocultas ou ter visibilidade parcial com versionamento auditável dos resultados. Até essa decisão, somente Aluno e ADMIN consultam essas sessões.

Correções ficam disponíveis para vínculos sem treinos ou histórico. A operação preserva o registro corrigido como evento administrativo e abre outro vínculo. Para vínculos com atividade, falta definir quando corrigir autoria/responsabilidade seria legítimo e quais consentimentos e evidências são necessários. A API retorna conflito até que exista política aprovada. A transferência registra motivo, operador e corte comum entre os períodos sem reatribuir os treinos.

## Publicação e recuperação

Exercitar a evolução V5 → V10 em uma cópia descartável representativa, conferindo contagens, relações, vínculos ativos, autoria e snapshots. Antes da publicação autorizada, registrar o ponto de recuperação da branch de teste, conferir o destino, suspender escritas durante a troca e guardar os SHAs das imagens. A checagem de Flyway ocorre na inicialização. Os ajustes V1–V5 permanecem intactos.

Depois de registrar períodos encerrados ou múltiplos vínculos para um aluno, o backend antigo não é compatível com o comportamento novo, mesmo que consiga iniciar. Se houver falha, desabilitar ações administrativas e priorizar correção progressiva. Para validar uma recuperação anterior, criar uma branch isolada do backup e reconciliar quaisquer alterações posteriores antes de substituir um destino remoto.
