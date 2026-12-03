# Permissões e decisões para o Kady

> Registro da revisão P0. As regras vigentes de criação de vínculos e alteração do catálogo estão no [guia da área administrativa](area-administrativa.md).

| Recurso | ADMIN | PERSONAL | ALUNO |
| --- | --- | --- | --- |
| Cadastro de contas | Cria os perfis existentes | Acesso negado | Acesso negado |
| Vínculo | Define o Personal e o Aluno | Cria vínculo para si com um aluno elegível sem vínculo | Acesso negado |
| Catálogo compartilhado | Consulta, cria e atualiza | Consulta, cria e atualiza | Consulta a prescrição do próprio treino |
| Prescrição | Opera conforme as regras administrativas da API | Opera os treinos de sua responsabilidade | Consulta os próprios treinos |
| Histórico de sessões | Consulta | Consulta conforme o vínculo | Consulta o próprio histórico |
| Resultados realizados | Consulta | Consulta conforme o vínculo | Grava e finaliza a própria execução aberta |

O P0 mantém os papéis. Em vínculo e histórico, um Personal fora da relação recebe `403` antes que a API revele se o ID existe. Os testes verificam as fronteiras entre contas distintas e a autorização no cadastro.

## Opções para revisão

- **Vínculo e desvinculação.** Atualmente um Personal pode criar para si um vínculo com um Aluno elegível. A tabela impõe um vínculo por aluno. A API não oferece desvinculação. Para o piloto privado, reservar criação e remoção ao ADMIN oferece controle simples. Convites aceitos pelo Aluno podem ser avaliados se houver autoatendimento. Antes de expor remoção, definir o acesso do Personal aos históricos e prescrições anteriores.
- **Catálogo.** As entradas são compartilhadas. A opção de menor risco operacional é reservar a alteração de itens compartilhados ao ADMIN e manter a seleção pelo Personal. Se o Personal precisar contribuir, considerar aprovação administrativa ou itens privados por proprietário. Esse modelo precisa de regra de visibilidade e não faz parte do P0.
- **Login.** O P0 uniformiza a resposta de credenciais inválidas, compara BCrypt mesmo quando o e-mail não existe e desativa o usuário padrão do Spring. A aplicação ainda não limita tentativas. Para o piloto, preferir uma política no ponto de entrada confiável, com limite por origem e proteção adicional por conta, sem depender de cabeçalhos de origem enviados diretamente pelo cliente. Definir limites e recuperação para usuários em redes compartilhadas.
- **Sessão.** O JWT permanece válido até a expiração configurada. Logout remove o token no navegador. Rotacionar a chave encerra todas as sessões. Revogação por usuário exigiria um contrato de sessão e uma estratégia de armazenamento ou versão de autenticação. Avaliar essa entrega junto com desativação de conta e recuperação de acesso.
