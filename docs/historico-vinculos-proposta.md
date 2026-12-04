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
